package com.pivot.banking.debitcard.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for the account opened event contract and its local snapshot. */
class AccountSnapshotTest {

  @Test
  void convertsPrimaryAccountEventToSnapshot() {
    // Arrange
    AccountOpenedEvent event = event(true);

    // Act
    AccountSnapshot snapshot = event.toSnapshot();

    // Assert
    assertEquals(event.accountId(), snapshot.accountId());
    assertEquals("PEN", snapshot.currency());
    assertEquals(new BigDecimal("500.00"), snapshot.availableBalance().amount());
    assertTrue(snapshot.primaryAccount());
  }

  @Test
  void keepsNonPrimarySnapshotsDistinct() {
    // Arrange
    AccountOpenedEvent event = event(false);

    // Act
    AccountSnapshot snapshot = event.toSnapshot();

    // Assert
    assertFalse(snapshot.primaryAccount());
  }

  @Test
  void rejectsIncompleteOrInvalidEvents() {
    // Arrange
    AccountOpenedEvent missingCustomer = event(true, null, "PEN");
    AccountOpenedEvent badCurrency = event(true, UUID.randomUUID(), "pen");

    // Act / Assert
    assertThrows(IllegalArgumentException.class, missingCustomer::toSnapshot);
    assertThrows(IllegalArgumentException.class, badCurrency::toSnapshot);
  }

  @Test
  void rejectsInvalidSnapshots() {
    // Act / Assert
    assertThrows(
        IllegalArgumentException.class,
        () -> new AccountSnapshot(UUID.randomUUID(), UUID.randomUUID(), null, true));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new AccountSnapshot(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new Money(new BigDecimal("-1.00"), "PEN"),
                true));
  }

  private AccountOpenedEvent event(boolean primary) {
    return event(primary, UUID.randomUUID(), "PEN");
  }

  private AccountOpenedEvent event(boolean primary, UUID customerId, String currency) {
    return new AccountOpenedEvent(
        UUID.randomUUID(),
        customerId,
        List.of(),
        "CHECKING",
        currency,
        new BigDecimal("500.00"),
        primary,
        Instant.now(),
        "correlation-1");
  }
}
