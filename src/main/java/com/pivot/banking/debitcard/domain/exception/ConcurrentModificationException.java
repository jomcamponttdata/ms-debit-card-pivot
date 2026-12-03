package com.pivot.banking.debitcard.domain.exception;

/** Signals an optimistic locking conflict on a card or usage record. */
public class ConcurrentModificationException extends RuntimeException {

  /** Creates the exception for the conflicting debit card identifier. */
  public ConcurrentModificationException(java.util.UUID cardId) {
    super("Debit card was modified concurrently: " + cardId);
  }
}
