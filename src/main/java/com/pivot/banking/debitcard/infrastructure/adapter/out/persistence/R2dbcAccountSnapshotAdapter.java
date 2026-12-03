package com.pivot.banking.debitcard.infrastructure.adapter.out.persistence;

import com.pivot.banking.debitcard.application.port.out.AccountSnapshotStore;
import com.pivot.banking.debitcard.domain.AccountSnapshot;
import com.pivot.banking.debitcard.domain.Money;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import reactor.adapter.rxjava.RxJava3Adapter;
import reactor.core.publisher.Mono;

/** Persists the local account read model in PostgreSQL with idempotent upserts. */
@Repository
public class R2dbcAccountSnapshotAdapter implements AccountSnapshotStore {

  private static final String UPSERT_SQL =
      "INSERT INTO account_snapshots "
          + "(account_id, customer_id, currency, primary_account, available_amount) "
          + "VALUES (:accountId, :customerId, :currency, :primaryAccount, :availableAmount) "
          + "ON CONFLICT (account_id) DO UPDATE SET "
          + "customer_id = EXCLUDED.customer_id, currency = EXCLUDED.currency, "
          + "primary_account = EXCLUDED.primary_account, "
          + "available_amount = EXCLUDED.available_amount";
  private static final String FIND_SQL =
      "SELECT account_id, customer_id, currency, primary_account, available_amount "
          + "FROM account_snapshots WHERE account_id = :accountId";
  private static final String DELETE_SQL =
      "DELETE FROM account_snapshots WHERE account_id = :accountId";

  private final R2dbcEntityTemplate template;

  /** Creates the adapter with the reactive database template. */
  public R2dbcAccountSnapshotAdapter(R2dbcEntityTemplate template) {
    this.template = template;
  }

  /** Stores a snapshot so it can be rebuilt after a cache loss. */
  @Override
  public Completable save(AccountSnapshot snapshot) {
    Mono<Void> result =
        template
            .getDatabaseClient()
            .sql(UPSERT_SQL)
            .bind("accountId", snapshot.accountId())
            .bind("customerId", snapshot.customerId())
            .bind("currency", snapshot.availableBalance().currency())
            .bind("primaryAccount", snapshot.primaryAccount())
            .bind("availableAmount", snapshot.availableBalance().amount())
            .fetch()
            .rowsUpdated()
            .then();
    return RxJava3Adapter.monoToCompletable(result);
  }

  /** Reads the durable snapshot for cache repopulation. */
  @Override
  public Maybe<AccountSnapshot> findById(UUID accountId) {
    Mono<AccountSnapshot> result =
        template
            .getDatabaseClient()
            .sql(FIND_SQL)
            .bind("accountId", accountId)
            .fetch()
            .one()
            .map(
                row ->
                    new AccountSnapshot(
                        (UUID) row.get("account_id"),
                        (UUID) row.get("customer_id"),
                        new Money(
                            (BigDecimal) row.get("available_amount"),
                            (String) row.get("currency")),
                        (Boolean) row.get("primary_account")));
    return RxJava3Adapter.monoToMaybe(result);
  }

  /** Removes a snapshot that is no longer primary. */
  @Override
  public Completable deleteById(UUID accountId) {
    Mono<Void> result =
        template
            .getDatabaseClient()
            .sql(DELETE_SQL)
            .bind("accountId", accountId)
            .fetch()
            .rowsUpdated()
            .then();
    return RxJava3Adapter.monoToCompletable(result);
  }
}
