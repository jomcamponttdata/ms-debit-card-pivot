package com.pivot.banking.debitcard.domain;

import java.util.UUID;

/** Local read model of a primary bank account consumed from Kafka. */
public record AccountSnapshot(
    UUID accountId, UUID customerId, Money availableBalance, boolean primaryAccount) {

  /** Creates a snapshot after enforcing its identity and balance invariants. */
  public AccountSnapshot {
    if (accountId == null
        || customerId == null
        || availableBalance == null
        || availableBalance.amount().signum() < 0) {
      throw new IllegalArgumentException("Account snapshot fields do not satisfy the contract");
    }
  }

  /** Returns the ISO 4217 currency of the snapshotted account. */
  public String currency() {
    return availableBalance.currency();
  }
}
