package com.pivot.banking.debitcard.domain;

import java.time.Instant;
import java.util.UUID;

/** Immutable debit card aggregate linked to a primary bank account. */
public record DebitCard(
    UUID id,
    UUID customerId,
    UUID accountId,
    String cardNumber,
    String holderName,
    boolean active,
    Instant createdAt) {

  /** Creates a card after enforcing its identity and descriptive field invariants. */
  public DebitCard {
    if (id == null
        || customerId == null
        || accountId == null
        || cardNumber == null
        || cardNumber.isBlank()
        || holderName == null
        || holderName.isBlank()
        || createdAt == null) {
      throw new IllegalArgumentException("Debit card fields do not satisfy the contract");
    }
  }
}
