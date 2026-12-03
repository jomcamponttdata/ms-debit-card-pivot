package com.pivot.banking.debitcard.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Deserialization contract for the {@code banking.account.primary-changed.v1} event.
 *
 * <p>The fields mirror the producer contract in account-service exactly. No unknown-property
 * tolerance is used, so a contract change fails loudly instead of being silently ignored.
 */
public record AccountPrimaryChangedEvent(
    UUID accountId,
    UUID customerId,
    List<UUID> holders,
    String accountType,
    String currency,
    BigDecimal balance,
    boolean primary,
    UUID previousPrimaryAccountId,
    Instant changedAt,
    String correlationId) {

  /** Defensively copies the holder list. */
  public AccountPrimaryChangedEvent {
    holders = holders == null ? List.of() : List.copyOf(holders);
  }

  /** Converts this event into the immutable local account snapshot. */
  public AccountSnapshot toSnapshot() {
    if (accountId == null
        || customerId == null
        || currency == null
        || currency.isBlank()
        || balance == null) {
      throw new IllegalArgumentException("Account primary-changed event is incomplete");
    }
    return new AccountSnapshot(accountId, customerId, new Money(balance, currency), primary);
  }
}
