package com.pivot.banking.debitcard.infrastructure.adapter.out.redis;

import com.pivot.banking.debitcard.application.port.out.AccountSnapshotPort;
import com.pivot.banking.debitcard.application.port.out.AccountSnapshotStore;
import com.pivot.banking.debitcard.domain.AccountSnapshot;
import com.pivot.banking.debitcard.domain.Money;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Repository;
import reactor.adapter.rxjava.RxJava3Adapter;
import reactor.core.publisher.Mono;

/** Cache-aside adapter over the durable account read model, backed by Redis. */
@Repository
public class RedisAccountSnapshotAdapter implements AccountSnapshotPort {

  private static final Logger LOGGER = LoggerFactory.getLogger(RedisAccountSnapshotAdapter.class);
  private static final String KEY_PREFIX = "debit-card:account:";
  private static final String SEPARATOR = "\\|";

  private final ReactiveStringRedisTemplate redisTemplate;
  private final AccountSnapshotStore store;
  private final Duration ttl;

  /** Creates the cache-aside adapter with its store, Redis template and configured TTL. */
  public RedisAccountSnapshotAdapter(
      ReactiveStringRedisTemplate redisTemplate,
      AccountSnapshotStore store,
      @Value("${banking.cache.account-snapshot-ttl:24h}") Duration ttl) {
    this.redisTemplate = redisTemplate;
    this.store = store;
    this.ttl = ttl;
  }

  /** Persists the snapshot and refreshes the cache entry. */
  @Override
  public Completable save(AccountSnapshot snapshot) {
    return RxJava3Adapter.monoToCompletable(
        storeSave(snapshot).then(cache(snapshot).then()));
  }

  /** Reads from Redis and falls back to the durable store, repopulating the cache on a hit. */
  @Override
  public Maybe<AccountSnapshot> findByAccountId(UUID accountId) {
    Mono<AccountSnapshot> cached =
        redisTemplate
            .opsForValue()
            .get(key(accountId))
            .flatMap(
                value -> {
                  try {
                    return Mono.just(decode(value));
                  } catch (IllegalArgumentException failure) {
                    LOGGER.warn("Invalid cached account snapshot; using durable store", failure);
                    return Mono.empty();
                  }
                })
            .onErrorResume(
                failure -> {
                  LOGGER.warn("Redis unavailable; using durable store", failure);
                  return Mono.empty();
                });
    Mono<AccountSnapshot> fromStore =
        Mono.defer(() -> Mono.from(store.findById(accountId).toFlowable()))
            .flatMap(snapshot -> cache(snapshot).thenReturn(snapshot));
    return RxJava3Adapter.monoToMaybe(cached.switchIfEmpty(fromStore));
  }

  /** Removes the snapshot from both the durable store and the cache. */
  @Override
  public Completable deleteByAccountId(UUID accountId) {
    Mono<Void> eviction =
        redisTemplate
            .delete(key(accountId))
            .onErrorResume(
                failure -> {
                  LOGGER.warn("Redis unavailable; account snapshot not evicted", failure);
                  return Mono.just(0L);
                })
            .then();
    return RxJava3Adapter.monoToCompletable(
        RxJava3Adapter.completableToMono(store.deleteById(accountId)).then(eviction));
  }

  private Mono<Void> storeSave(AccountSnapshot snapshot) {
    return RxJava3Adapter.completableToMono(store.save(snapshot));
  }

  private Mono<Boolean> cache(AccountSnapshot snapshot) {
    return redisTemplate
        .opsForValue()
        .set(key(snapshot.accountId()), encode(snapshot), ttl)
        .onErrorResume(
            failure -> {
              LOGGER.warn("Redis unavailable; account snapshot kept in durable store", failure);
              return Mono.just(false);
            });
  }

  private String key(UUID accountId) {
    return KEY_PREFIX + accountId;
  }

  private String encode(AccountSnapshot snapshot) {
    return String.join(
        "|",
        snapshot.accountId().toString(),
        snapshot.customerId().toString(),
        snapshot.availableBalance().currency(),
        Boolean.toString(snapshot.primaryAccount()),
        snapshot.availableBalance().amount().toPlainString());
  }

  private AccountSnapshot decode(String value) {
    String[] parts = value.split(SEPARATOR, -1);
    if (parts.length != 5) {
      throw new IllegalArgumentException("Invalid cached account snapshot");
    }
    UUID accountId = UUID.fromString(parts[0]);
    UUID customerId = UUID.fromString(parts[1]);
    Money balance = new Money(new BigDecimal(parts[4]), parts[2]);
    return new AccountSnapshot(accountId, customerId, balance, Boolean.parseBoolean(parts[3]));
  }
}
