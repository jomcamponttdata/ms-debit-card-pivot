package com.pivot.banking.debitcard.domain;

import java.time.Instant;
import java.util.UUID;

/** Result of a locally accepted debit card payment. */
public record PaymentReceipt(
    UUID cardId,
    UUID customerId,
    UUID accountId,
    Money amount,
    String description,
    String correlationId,
    Instant createdAt) {

  /** Creates a receipt after enforcing the required identifiers and amount. */
  public PaymentReceipt {
    if (cardId == null
        || customerId == null
        || accountId == null
        || amount == null
        || createdAt == null) {
      throw new IllegalArgumentException("Payment receipt fields do not satisfy the contract");
    }
  }
}
