package com.pivot.banking.debitcard.infrastructure.adapter.in;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.pivot.banking.debitcard.adapter.in.dto.DebitCardCreateRequest;
import com.pivot.banking.debitcard.adapter.in.dto.DebitCardPaymentRequest;
import com.pivot.banking.debitcard.domain.DebitCard;
import com.pivot.banking.debitcard.domain.Money;
import com.pivot.banking.debitcard.domain.PaymentReceipt;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for the REST mapper. */
class DebitCardRestMapperTest {

  private final DebitCardRestMapper mapper = new DebitCardRestMapper();

  @Test
  void mapsCreationRequest() {
    UUID customerId = UUID.randomUUID();
    UUID accountId = UUID.randomUUID();
    DebitCardCreateRequest request = new DebitCardCreateRequest();
    request.setCustomerId(customerId);
    request.setAccountId(accountId);
    request.setHolderName("Jane Doe");

    var command = mapper.toCreateCommand(request, "corr-1");

    assertEquals(customerId, command.customerId());
    assertEquals(accountId, command.accountId());
    assertEquals("Jane Doe", command.holderName());
    assertEquals("corr-1", command.correlationId());
  }

  @Test
  void mapsPaymentRequest() {
    UUID cardId = UUID.randomUUID();
    UUID payer = UUID.randomUUID();
    DebitCardPaymentRequest request = new DebitCardPaymentRequest();
    request.setAmount(new BigDecimal("25.50"));
    request.setCurrency("PEN");
    request.setDescription("Groceries");

    var command = mapper.toPaymentCommand(cardId, request, payer, "corr-2");

    assertEquals(cardId, command.cardId());
    assertEquals(payer, command.payerCustomerId());
    assertEquals(new BigDecimal("25.50"), command.amount().amount());
    assertEquals("PEN", command.amount().currency());
    assertEquals("Groceries", command.description());
    assertEquals("corr-2", command.correlationId());
  }

  @Test
  void mapsDomainObjectsToResponses() {
    UUID customerId = UUID.randomUUID();
    UUID accountId = UUID.randomUUID();
    DebitCard card =
        new DebitCard(
            UUID.randomUUID(),
            customerId,
            accountId,
            "**** **** **** 1234",
            "Jane Doe",
            true,
            Instant.parse("2026-01-01T00:00:00Z"));

    var cardResponse = mapper.toCardResponse(card);
    assertEquals(card.id(), cardResponse.getId());
    assertEquals(accountId, cardResponse.getAccountId());
    assertEquals(true, cardResponse.getActive());

    PaymentReceipt receipt =
        new PaymentReceipt(
            card.id(),
            customerId,
            accountId,
            new Money(new BigDecimal("25.50"), "PEN"),
            null,
            "corr-3",
            Instant.parse("2026-01-01T00:00:00Z"));
    var paymentResponse = mapper.toPaymentResponse(receipt);
    assertEquals(new BigDecimal("25.50"), paymentResponse.getAmount());
    assertEquals("corr-3", paymentResponse.getCorrelationId());
    assertNull(paymentResponse.getDescription());
  }
}
