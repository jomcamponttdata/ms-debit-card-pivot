package com.pivot.banking.debitcard.domain;

import java.util.UUID;

/** Local available balance of a debit card, guarded by an optimistic version. */
public record CardUsage(UUID cardId, Money availableBalance, Long version) {

  /** Creates a usage record after enforcing its identity and balance invariants. */
  public CardUsage {
    if (cardId == null
        || availableBalance == null
        || availableBalance.amount().signum() < 0) {
      throw new IllegalArgumentException("Card usage fields do not satisfy the contract");
    }
  }

  /**
   * Creates the initial usage record for a newly issued card. The persistence version is left
   * unassigned so Spring Data inserts the row and the database supplies the initial value.
   */
  public static CardUsage create(UUID cardId, Money availableBalance) {
    return new CardUsage(cardId, availableBalance, null);
  }

  /** Reduces the available balance by a payment in the same currency. */
  public CardUsage spend(Money amount) {
    if (amount == null || amount.amount().signum() <= 0) {
      throw new IllegalArgumentException("Payment amount must be greater than zero");
    }
    if (!currency().equals(amount.currency())) {
      throw new IllegalArgumentException("Payment currency must match the card currency");
    }
    if (!availableBalance.covers(amount)) {
      throw new IllegalStateException("Payment cannot exceed the available balance");
    }
    return new CardUsage(cardId, availableBalance.subtract(amount), version);
  }

  /** Returns a copy carrying the persistence version. */
  public CardUsage withVersion(Long updatedVersion) {
    return new CardUsage(cardId, availableBalance, updatedVersion);
  }

  /** Returns the ISO 4217 currency of the card balance. */
  public String currency() {
    return availableBalance.currency();
  }
}
