package com.pivot.banking.debitcard.domain.exception;

/** Signals that a requested resource does not exist. */
public class ResourceNotFoundException extends RuntimeException {

  /** Creates the exception with a business-readable detail. */
  public ResourceNotFoundException(String message) {
    super(message);
  }
}
