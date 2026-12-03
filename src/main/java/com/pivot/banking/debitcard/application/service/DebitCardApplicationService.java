package com.pivot.banking.debitcard.application.service;

import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.CreateDebitCard;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.CreateDebitCardCommand;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.DebitCardPaymentCommand;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.GetDebitCards;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.PayWithDebitCard;
import com.pivot.banking.debitcard.application.port.out.AccountSnapshotPort;
import com.pivot.banking.debitcard.application.port.out.DebitCardEventPublisher;
import com.pivot.banking.debitcard.application.port.out.DebitCardRepositoryPort;
import com.pivot.banking.debitcard.domain.AccountSnapshot;
import com.pivot.banking.debitcard.domain.CardUsage;
import com.pivot.banking.debitcard.domain.DebitCard;
import com.pivot.banking.debitcard.domain.DebitCardCreatedEvent;
import com.pivot.banking.debitcard.domain.DebitCardFilter;
import com.pivot.banking.debitcard.domain.PaymentReceipt;
import com.pivot.banking.debitcard.domain.PaymentRequestedEvent;
import com.pivot.banking.debitcard.domain.exception.BusinessRuleViolationException;
import com.pivot.banking.debitcard.domain.exception.ResourceNotFoundException;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;

/** Coordinates debit card issuance, lookup and cardholder payments. */
@Service
public class DebitCardApplicationService
    implements CreateDebitCard, GetDebitCards, PayWithDebitCard {

  private final DebitCardRepositoryPort repository;
  private final AccountSnapshotPort accounts;
  private final DebitCardEventPublisher publisher;

  /** Creates the service with its persistence port, account read model and event publisher. */
  public DebitCardApplicationService(
      DebitCardRepositoryPort repository,
      AccountSnapshotPort accounts,
      DebitCardEventPublisher publisher) {
    this.repository = repository;
    this.accounts = accounts;
    this.publisher = publisher;
  }

  /** Issues a card after validating it against the consumed primary-account snapshot. */
  @Override
  public Single<DebitCard> create(CreateDebitCardCommand command) {
    if (command.customerId() == null
        || command.accountId() == null
        || command.holderName() == null
        || command.holderName().isBlank()) {
      return Single.error(
          new BusinessRuleViolationException("Customer, primary account and holder name are"
              + " required"));
    }
    return accounts
        .findByAccountId(command.accountId())
        .switchIfEmpty(
            Maybe.error(
                new BusinessRuleViolationException(
                    "Primary account snapshot for "
                        + command.accountId()
                        + " has not arrived yet; retry after the account opened event is"
                        + " consumed")))
        .toSingle()
        .flatMap(snapshot -> issue(command, snapshot));
  }

  /** Retrieves a card or reports that it does not exist. */
  @Override
  public Single<DebitCard> findById(UUID cardId) {
    return repository
        .findById(cardId)
        .switchIfEmpty(
            Maybe.error(new ResourceNotFoundException("Debit card not found: " + cardId)))
        .toSingle();
  }

  /** Returns the cards matching the filter. */
  @Override
  public Flowable<DebitCard> findAll(DebitCardFilter filter) {
    return repository.findAll(filter);
  }

  /** Reduces the card's local balance and publishes the downstream payment event. */
  @Override
  public Single<PaymentReceipt> pay(DebitCardPaymentCommand command) {
    if (command.payerCustomerId() == null) {
      return Single.error(new BusinessRuleViolationException("Authenticated payer is required"));
    }
    if (command.amount() == null || command.amount().amount().signum() <= 0) {
      return Single.error(
          new BusinessRuleViolationException("Payment amount must be greater than zero"));
    }
    return findById(command.cardId()).flatMap(card -> payWithCard(card, command));
  }

  private Single<DebitCard> issue(CreateDebitCardCommand command, AccountSnapshot snapshot) {
    if (!snapshot.primaryAccount()) {
      return Single.error(
          new BusinessRuleViolationException(
              "Account " + command.accountId() + " is not a primary account"));
    }
    if (!snapshot.customerId().equals(command.customerId())) {
      return Single.error(
          new BusinessRuleViolationException(
              "Primary account " + command.accountId() + " does not belong to the customer"));
    }
    DebitCard card =
        new DebitCard(
            UUID.randomUUID(),
            command.customerId(),
            command.accountId(),
            maskedNumber(),
            command.holderName(),
            true,
            Instant.now());
    CardUsage usage = CardUsage.create(card.id(), snapshot.availableBalance());
    return repository
        .save(card)
        .flatMap(saved -> repository.saveUsage(usage).map(ignored -> saved))
        .flatMap(
            saved ->
                publisher
                    .publishCardCreated(DebitCardCreatedEvent.from(saved, snapshot.primaryAccount()))
                    .andThen(Single.just(saved)));
  }

  private Single<PaymentReceipt> payWithCard(
      DebitCard card, DebitCardPaymentCommand command) {
    if (!card.active()) {
      return Single.error(new BusinessRuleViolationException("Debit card is not active"));
    }
    if (!card.customerId().equals(command.payerCustomerId())) {
      return Single.error(
          new BusinessRuleViolationException("Only the cardholder may pay with a debit card"));
    }
    return repository
        .findUsage(card.id())
        .switchIfEmpty(
            Maybe.error(
                new BusinessRuleViolationException(
                    "Local usage record for debit card " + card.id() + " is unavailable")))
        .toSingle()
        .flatMap(usage -> spendAndPublish(card, command, usage));
  }

  private Single<PaymentReceipt> spendAndPublish(
      DebitCard card, DebitCardPaymentCommand command, CardUsage usage) {
    CardUsage updated;
    try {
      updated = usage.spend(command.amount());
    } catch (RuntimeException failure) {
      return Single.error(new BusinessRuleViolationException(failure.getMessage()));
    }
    PaymentRequestedEvent event =
        new PaymentRequestedEvent(
            card.id(),
            card.accountId(),
            card.customerId(),
            command.amount().amount(),
            command.amount().currency(),
            command.description(),
            command.correlationId());
    PaymentReceipt receipt =
        new PaymentReceipt(
            card.id(),
            card.customerId(),
            card.accountId(),
            command.amount(),
            command.description(),
            command.correlationId(),
            Instant.now());
    return repository
        .saveUsage(updated)
        .flatMap(saved -> publisher.publishPaymentRequested(event).andThen(Single.just(receipt)));
  }

  private String maskedNumber() {
    int suffix = ThreadLocalRandom.current().nextInt(1000, 10000);
    return "**** **** **** " + suffix;
  }
}
