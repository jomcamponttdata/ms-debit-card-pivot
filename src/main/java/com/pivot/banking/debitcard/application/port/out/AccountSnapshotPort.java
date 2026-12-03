package com.pivot.banking.debitcard.application.port.out;

import com.pivot.banking.debitcard.domain.AccountSnapshot;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import java.util.UUID;

/** Read model store for primary accounts consumed from Kafka. */
public interface AccountSnapshotPort {

  /** Caches a primary-account snapshot locally and in Redis when available. */
  Completable save(AccountSnapshot snapshot);

  /** Looks up a primary-account snapshot by account identifier. */
  Maybe<AccountSnapshot> findByAccountId(UUID accountId);

  /** Removes the snapshot of an account that stopped being primary. */
  Completable deleteByAccountId(UUID accountId);
}
