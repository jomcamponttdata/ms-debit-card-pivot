package com.pivot.banking.debitcard.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for the debit card aggregate. */
class DebitCardTest {

  @Test
  void createsValidCard() {
    DebitCard card = card();

    assertEquals("**** **** **** 1234", card.cardNumber());
    assertEquals(true, card.active());
  }

  @Test
  void rejectsIncompleteCards() {
    DebitCard valid = card();

    assertThrows(
        IllegalArgumentException.class,
        () ->
            new DebitCard(
                null,
                valid.customerId(),
                valid.accountId(),
                valid.cardNumber(),
                valid.holderName(),
                true,
                valid.createdAt()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new DebitCard(
                valid.id(),
                null,
                valid.accountId(),
                valid.cardNumber(),
                valid.holderName(),
                true,
                valid.createdAt()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new DebitCard(
                valid.id(),
                valid.customerId(),
                null,
                valid.cardNumber(),
                valid.holderName(),
                true,
                valid.createdAt()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new DebitCard(
                valid.id(),
                valid.customerId(),
                valid.accountId(),
                " ",
                valid.holderName(),
                true,
                valid.createdAt()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new DebitCard(
                valid.id(),
                valid.customerId(),
                valid.accountId(),
                valid.cardNumber(),
                "",
                true,
                valid.createdAt()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new DebitCard(
                valid.id(),
                valid.customerId(),
                valid.accountId(),
                valid.cardNumber(),
                valid.holderName(),
                true,
                null));
  }

  private DebitCard card() {
    return new DebitCard(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        "**** **** **** 1234",
        "Jane Doe",
        true,
        Instant.parse("2026-01-01T00:00:00Z"));
  }
}
