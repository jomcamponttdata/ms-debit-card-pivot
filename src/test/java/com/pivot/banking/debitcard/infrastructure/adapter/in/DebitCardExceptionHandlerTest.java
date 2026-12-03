package com.pivot.banking.debitcard.infrastructure.adapter.in;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.pivot.banking.debitcard.domain.exception.BusinessRuleViolationException;
import com.pivot.banking.debitcard.domain.exception.ConcurrentModificationException;
import com.pivot.banking.debitcard.domain.exception.ResourceNotFoundException;
import jakarta.validation.ConstraintViolationException;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.web.server.ServerWebInputException;

/** Unit tests for the RFC 7807 exception handler. */
class DebitCardExceptionHandlerTest {

  private final DebitCardExceptionHandler handler = new DebitCardExceptionHandler();

  @Test
  void mapsDomainAndFrameworkErrors() {
    assertEquals(
        404, handler.notFound(new ResourceNotFoundException("missing")).getStatusCode().value());
    assertEquals(
        409,
        handler
            .conflict(new ConcurrentModificationException(UUID.randomUUID()))
            .getStatusCode()
            .value());
    assertEquals(
        422,
        handler.businessRule(new BusinessRuleViolationException("rule")).getStatusCode().value());
    assertEquals(
        400, handler.badRequest(new IllegalArgumentException("bad")).getStatusCode().value());
    assertEquals(
        400,
        handler.parameterValidation(new ConstraintViolationException(Set.of())).getStatusCode().value());
    assertEquals(
        400, handler.unreadableInput(new ServerWebInputException("bad")).getStatusCode().value());
    assertEquals(
        503,
        handler
            .persistenceUnavailable(new DataAccessResourceFailureException("down"))
            .getStatusCode()
            .value());
  }

  @Test
  void includesDetailAndProblemContentType() {
    var response = handler.businessRule(new BusinessRuleViolationException("Account event missing"));

    assertEquals("application/problem+json", response.getHeaders().getContentType().toString());
    assertEquals("Account event missing", response.getBody().getDetail());
    assertEquals("Business rule violated", response.getBody().getTitle());
  }
}
