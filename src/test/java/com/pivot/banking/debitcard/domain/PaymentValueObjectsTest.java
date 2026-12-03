package com.pivot.banking.debitcard.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for payment domain value objects. */
class PaymentValueObjectsTest {

  @Test
  void createsValidReceiptAndEvent() {
    Money amount = new Money(new BigDecimal("20.00"), "PEN");
    UUID cardId = UUID.randomUUID();
    UUID accountId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();
    Instant now = Instant.now();

    PaymentReceipt receipt =
        new PaymentReceipt(cardId, customerId, accountId, amount, "Groceries", "corr-1", now);
    PaymentRequestedEvent event =
        new PaymentRequestedEvent(cardId, accountId, customerId, amount.amount(), "PEN", "Food", "corr-1");

    assertEquals(cardId, receipt.cardId());
    assertEquals("corr-1", event.correlationId());
    assertEquals(new BigDecimal("20.00"), event.amount());
  }

  @Test
  void rejectsIncompleteReceipts() {
    Money amount = new Money(new BigDecimal("20.00"), "PEN");

    assertThrows(
        IllegalArgumentException.class,
        () ->
            new PaymentReceipt(null, UUID.randomUUID(), UUID.randomUUID(), amount, "", "c", Instant.now()));
    assertThrows(
        IllegalArgumentException.class,
        () -> new PaymentReceipt(UUID.randomUUID(), null, UUID.randomUUID(), amount, "", "c", Instant.now()));
    assertThrows(
        IllegalArgumentException.class,
        () -> new PaymentReceipt(UUID.randomUUID(), UUID.randomUUID(), null, amount, "", "c", Instant.now()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new PaymentReceipt(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), null, "", "c", Instant.now()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new PaymentReceipt(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), amount, "", "c", null));
  }

  @Test
  void rejectsInvalidPaymentEvents() {
    UUID id = UUID.randomUUID();

    assertThrows(
        IllegalArgumentException.class,
        () -> new PaymentRequestedEvent(null, id, id, BigDecimal.ONE, "PEN", "", "c"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new PaymentRequestedEvent(id, null, id, BigDecimal.ONE, "PEN", "", "c"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new PaymentRequestedEvent(id, id, null, BigDecimal.ONE, "PEN", "", "c"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new PaymentRequestedEvent(id, id, id, null, "PEN", "", "c"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new PaymentRequestedEvent(id, id, id, BigDecimal.ZERO, "PEN", "", "c"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new PaymentRequestedEvent(id, id, id, BigDecimal.ONE, "pen", "", "c"));
  }
}
