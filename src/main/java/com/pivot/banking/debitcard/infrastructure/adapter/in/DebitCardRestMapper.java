package com.pivot.banking.debitcard.infrastructure.adapter.in;

import com.pivot.banking.debitcard.adapter.in.dto.DebitCardCreateRequest;
import com.pivot.banking.debitcard.adapter.in.dto.DebitCardPaymentRequest;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.CreateDebitCardCommand;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.DebitCardPaymentCommand;
import com.pivot.banking.debitcard.domain.Money;
import com.pivot.banking.debitcard.domain.PaymentReceipt;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Converts generated REST DTOs to commands and domain objects to responses. */
@Component
public class DebitCardRestMapper {

  /** Converts a card creation request and its HTTP correlation identifier. */
  public CreateDebitCardCommand toCreateCommand(
      DebitCardCreateRequest request, String correlationId) {
    return new CreateDebitCardCommand(
        request.getCustomerId(),
        request.getAccountId(),
        request.getHolderName(),
        correlationId);
  }

  /** Converts a payment request with the trusted payer and correlation identifier. */
  public DebitCardPaymentCommand toPaymentCommand(
      UUID cardId,
      DebitCardPaymentRequest request,
      UUID payerCustomerId,
      String correlationId) {
    return new DebitCardPaymentCommand(
        cardId,
        new Money(request.getAmount(), request.getCurrency()),
        request.getDescription(),
        correlationId,
        payerCustomerId);
  }

  /** Converts a domain card to its REST representation. */
  public com.pivot.banking.debitcard.adapter.in.dto.DebitCard toCardResponse(
      com.pivot.banking.debitcard.domain.DebitCard card) {
    return new com.pivot.banking.debitcard.adapter.in.dto.DebitCard(
        card.id(),
        card.customerId(),
        card.accountId(),
        card.cardNumber(),
        card.holderName(),
        card.active(),
        OffsetDateTime.ofInstant(card.createdAt(), ZoneOffset.UTC));
  }

  /** Converts a domain payment receipt to its REST representation. */
  public com.pivot.banking.debitcard.adapter.in.dto.PaymentReceipt toPaymentResponse(
      PaymentReceipt receipt) {
    var response =
        new com.pivot.banking.debitcard.adapter.in.dto.PaymentReceipt(
            receipt.cardId(),
            receipt.customerId(),
            receipt.accountId(),
            receipt.amount().amount(),
            receipt.amount().currency(),
            receipt.correlationId(),
            OffsetDateTime.ofInstant(receipt.createdAt(), ZoneOffset.UTC));
    response.setDescription(receipt.description());
    return response;
  }
}
