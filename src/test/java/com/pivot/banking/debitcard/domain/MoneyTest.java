package com.pivot.banking.debitcard.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Unit tests for monetary values. */
class MoneyTest {

  @Test
  void validatesAmountAndCurrency() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new Money(null, "PEN"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new Money(new BigDecimal("1.001"), "PEN"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new Money(new BigDecimal("1.00"), null));
    assertThrows(
        IllegalArgumentException.class,
        () -> new Money(new BigDecimal("1.00"), "pen"));
  }

  @Test
  void comparesAndSubtractsSameCurrency() {
    Money balance = new Money(new BigDecimal("100.00"), "PEN");
    Money payment = new Money(new BigDecimal("40.00"), "PEN");

    assertTrue(balance.covers(payment));
    assertFalse(payment.covers(balance));
    assertEquals(new BigDecimal("60.00"), balance.subtract(payment).amount());
  }

  @Test
  void rejectsMixedCurrencies() {
    Money balance = new Money(new BigDecimal("100.00"), "PEN");
    Money payment = new Money(new BigDecimal("40.00"), "USD");

    assertThrows(IllegalArgumentException.class, () -> balance.covers(payment));
    assertThrows(IllegalArgumentException.class, () -> balance.subtract(payment));
  }
}
