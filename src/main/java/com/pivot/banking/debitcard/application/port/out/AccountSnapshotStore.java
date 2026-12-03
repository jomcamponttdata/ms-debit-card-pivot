package com.pivot.banking.debitcard.application.port.out;

import com.pivot.banking.debitcard.domain.AccountSnapshot;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import java.util.UUID;

/** Durable read model of primary accounts consumed from Kafka. */
public interface AccountSnapshotStore {

  /** Inserts or replaces the local snapshot of an account. */
  Completable save(AccountSnapshot snapshot);

  /** Finds the persisted snapshot of an account. */
  Maybe<AccountSnapshot> findById(UUID accountId);

  /** Removes the persisted snapshot of an account. */
  Completable deleteById(UUID accountId);
}
