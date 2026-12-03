package com.pivot.banking.debitcard.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for the local card usage record. */
class CardUsageTest {

  @Test
  void factoryLeavesVersionUnassignedForInsert() {
    CardUsage created =
        CardUsage.create(UUID.randomUUID(), new Money(new BigDecimal("100.00"), "PEN"));

    assertNull(created.version());
    assertEquals(new BigDecimal("100.00"), created.availableBalance().amount());
  }

  @Test
  void reducesAvailableBalance() {
    CardUsage usage = usage("100.00", 3L);

    CardUsage updated = usage.spend(new Money(new BigDecimal("25.50"), "PEN"));

    assertEquals(new BigDecimal("74.50"), updated.availableBalance().amount());
    assertEquals(3L, updated.version());
    assertEquals(usage.cardId(), updated.cardId());
  }

  @Test
  void preservesVersionWhenCopying() {
    assertEquals(9L, usage("100.00", 3L).withVersion(9L).version());
  }

  @Test
  void rejectsInvalidPayments() {
    CardUsage usage = usage("100.00", 0L);

    assertThrows(
        IllegalArgumentException.class,
        () -> usage.spend(new Money(new BigDecimal("0.00"), "PEN")));
    assertThrows(
        IllegalArgumentException.class,
        () -> usage.spend(new Money(new BigDecimal("10.00"), "USD")));
    assertThrows(
        IllegalStateException.class,
        () -> usage.spend(new Money(new BigDecimal("100.01"), "PEN")));
  }

  @Test
  void rejectsInvalidUsageRecords() {
    assertThrows(
        IllegalArgumentException.class, () -> new CardUsage(null, money("10.00"), 0L));
    assertThrows(
        IllegalArgumentException.class, () -> new CardUsage(UUID.randomUUID(), null, 0L));
    assertThrows(
        IllegalArgumentException.class,
        () -> new CardUsage(UUID.randomUUID(), money("-1.00"), 0L));
  }

  private CardUsage usage(String amount, Long version) {
    return new CardUsage(UUID.randomUUID(), money(amount), version);
  }

  private Money money(String amount) {
    return new Money(new BigDecimal(amount), "PEN");
  }
}
