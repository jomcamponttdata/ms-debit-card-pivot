package com.pivot.banking.debitcard.application.service;

import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.ApplyAccountSnapshot;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.ApplyPrimaryAccountChange;
import com.pivot.banking.debitcard.application.port.out.AccountSnapshotPort;
import com.pivot.banking.debitcard.domain.AccountOpenedEvent;
import com.pivot.banking.debitcard.domain.AccountPrimaryChangedEvent;
import com.pivot.banking.debitcard.domain.AccountSnapshot;
import io.reactivex.rxjava3.core.Completable;
import org.springframework.stereotype.Service;

/** Applies consumed account events to the local primary-account read model. */
@Service
public class AccountSnapshotApplicationService
    implements ApplyAccountSnapshot, ApplyPrimaryAccountChange {

  private final AccountSnapshotPort snapshots;

  /** Creates the service with the account snapshot store. */
  public AccountSnapshotApplicationService(AccountSnapshotPort snapshots) {
    this.snapshots = snapshots;
  }

  /** Stores a valid primary-account snapshot and ignores non-primary accounts. */
  @Override
  public Completable apply(AccountOpenedEvent event) {
    if (event == null) {
      return Completable.error(new IllegalArgumentException("Account opened event is required"));
    }
    try {
      AccountSnapshot snapshot = event.toSnapshot();
      if (!snapshot.primaryAccount()) {
        return Completable.complete();
      }
      return snapshots.save(snapshot);
    } catch (RuntimeException failure) {
      return Completable.error(failure);
    }
  }

  /** Replaces the previous primary snapshot with the one carried by the lifecycle event. */
  @Override
  public Completable apply(AccountPrimaryChangedEvent event) {
    if (event == null) {
      return Completable.error(
          new IllegalArgumentException("Account primary-changed event is required"));
    }
    try {
      Completable invalidate =
          event.previousPrimaryAccountId() == null
              ? Completable.complete()
              : snapshots.deleteByAccountId(event.previousPrimaryAccountId());
      Completable clearOrStore =
          event.primary()
              ? snapshots.save(event.toSnapshot())
              : snapshots.deleteByAccountId(event.accountId());
      return invalidate.andThen(clearOrStore);
    } catch (RuntimeException failure) {
      return Completable.error(failure);
    }
  }
}
