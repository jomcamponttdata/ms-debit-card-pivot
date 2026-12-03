package com.pivot.banking.debitcard.infrastructure.adapter.out.redis;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pivot.banking.debitcard.application.port.out.AccountSnapshotStore;
import com.pivot.banking.debitcard.domain.AccountSnapshot;
import com.pivot.banking.debitcard.domain.Money;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;

@ExtendWith(MockitoExtension.class)
class RedisAccountSnapshotAdapterTest {

  private static final UUID ACCOUNT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final UUID CUSTOMER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final String KEY = "debit-card:account:" + ACCOUNT_ID;
  private static final String ENCODED = ACCOUNT_ID + "|" + CUSTOMER_ID + "|PEN|true|500.00";
  private static final Duration TTL = Duration.ofHours(24);

  @Mock private ReactiveStringRedisTemplate redisTemplate;
  @Mock private ReactiveValueOperations<String, String> valueOperations;
  @Mock private AccountSnapshotStore store;

  private RedisAccountSnapshotAdapter adapter;

  @BeforeEach
  void setUp() {
    adapter = new RedisAccountSnapshotAdapter(redisTemplate, store, TTL);
  }

  @Test
  void cachesAndReadsPrimaryAccountSnapshot() {
    // Arrange
    when(store.save(any(AccountSnapshot.class))).thenReturn(Completable.complete());
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.set(anyString(), anyString(), eq(TTL))).thenReturn(Mono.just(true));
    when(valueOperations.get(KEY)).thenReturn(Mono.just(ENCODED));

    // Act
    var saved = adapter.save(snapshot());
    var found = adapter.findByAccountId(ACCOUNT_ID);

    // Assert
    saved.test().assertComplete();
    found.test().assertValue(snapshot()).assertComplete();
    verify(valueOperations).set(eq(KEY), eq(ENCODED), eq(TTL));
    verify(valueOperations).get(KEY);
  }

  @Test
  void fallsBackToStoreWhenRedisReadFails() {
    // Arrange
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(KEY)).thenReturn(Mono.error(new RuntimeException("redis down")));
    when(store.findById(ACCOUNT_ID)).thenReturn(Maybe.just(snapshot()));
    when(valueOperations.set(anyString(), anyString(), eq(TTL))).thenReturn(Mono.just(true));

    // Act
    var result = adapter.findByAccountId(ACCOUNT_ID);

    // Assert
    result.test().assertValue(snapshot()).assertComplete();
    verify(valueOperations).set(eq(KEY), eq(ENCODED), eq(TTL));
  }

  @Test
  void fallsBackToStoreForMalformedCachedValue() {
    // Arrange
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(KEY)).thenReturn(Mono.just("garbage"));
    when(store.findById(ACCOUNT_ID)).thenReturn(Maybe.just(snapshot()));
    when(valueOperations.set(anyString(), anyString(), eq(TTL))).thenReturn(Mono.just(true));

    // Act
    var result = adapter.findByAccountId(ACCOUNT_ID);

    // Assert
    result.test().assertValue(snapshot()).assertComplete();
  }

  @Test
  void keepsDurableStoreWhenRedisWriteFails() {
    // Arrange
    when(store.save(any(AccountSnapshot.class))).thenReturn(Completable.complete());
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.set(anyString(), anyString(), eq(TTL)))
        .thenReturn(Mono.error(new RuntimeException("redis down")));

    // Act
    var saved = adapter.save(snapshot());

    // Assert
    saved.test().assertComplete();
    verify(store).save(snapshot());
  }

  @Test
  void returnsEmptyWhenSnapshotIsUnknown() {
    // Arrange
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(KEY)).thenReturn(Mono.empty());
    when(store.findById(ACCOUNT_ID)).thenReturn(Maybe.empty());

    // Act
    var result = adapter.findByAccountId(ACCOUNT_ID);

    // Assert
    result.test().assertNoValues().assertComplete();
  }

  @Test
  void deletesFromStoreAndCache() {
    // Arrange
    when(store.deleteById(ACCOUNT_ID)).thenReturn(Completable.complete());
    when(redisTemplate.delete(KEY)).thenReturn(Mono.just(1L));

    // Act
    var result = adapter.deleteByAccountId(ACCOUNT_ID);

    // Assert
    result.test().assertComplete();
    verify(store).deleteById(ACCOUNT_ID);
    verify(redisTemplate).delete(KEY);
  }

  private AccountSnapshot snapshot() {
    return new AccountSnapshot(
        ACCOUNT_ID, CUSTOMER_ID, new Money(new BigDecimal("500.00"), "PEN"), true);
  }
}
