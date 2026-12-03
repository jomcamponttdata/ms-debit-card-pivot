package com.pivot.banking.debitcard.domain;

import java.time.Instant;
import java.util.UUID;

/** Immutable event emitted after a debit card is issued and linked to a primary account. */
public record DebitCardCreatedEvent(
    UUID cardId,
    UUID customerId,
    UUID accountId,
    boolean primary,
    String cardNumber,
    String holderName,
    Instant createdAt) {

  /** Creates the event from the persisted card and the primary flag of its account. */
  public static DebitCardCreatedEvent from(DebitCard card, boolean primary) {
    return new DebitCardCreatedEvent(
        card.id(),
        card.customerId(),
        card.accountId(),
        primary,
        card.cardNumber(),
        card.holderName(),
        card.createdAt());
  }
}
