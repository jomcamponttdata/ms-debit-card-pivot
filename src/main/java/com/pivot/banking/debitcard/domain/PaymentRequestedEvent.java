package com.pivot.banking.debitcard.domain;

import java.math.BigDecimal;
import java.util.UUID;

/** Kafka event published when a debit card payment is accepted locally. */
public record PaymentRequestedEvent(
    UUID cardId,
    UUID accountId,
    UUID customerId,
    BigDecimal amount,
    String currency,
    String description,
    String correlationId) {

  /** Creates an event after enforcing the required identifiers and monetary fields. */
  public PaymentRequestedEvent {
    if (cardId == null
        || accountId == null
        || customerId == null
        || amount == null
        || amount.signum() <= 0
        || currency == null
        || !currency.matches("[A-Z]{3}")) {
      throw new IllegalArgumentException("Payment event fields do not satisfy the contract");
    }
  }
}
