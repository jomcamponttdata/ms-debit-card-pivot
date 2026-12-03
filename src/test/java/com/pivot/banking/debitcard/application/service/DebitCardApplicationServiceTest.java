package com.pivot.banking.debitcard.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.CreateDebitCardCommand;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.DebitCardPaymentCommand;
import com.pivot.banking.debitcard.application.port.out.AccountSnapshotPort;
import com.pivot.banking.debitcard.application.port.out.DebitCardEventPublisher;
import com.pivot.banking.debitcard.application.port.out.DebitCardRepositoryPort;
import com.pivot.banking.debitcard.domain.AccountSnapshot;
import com.pivot.banking.debitcard.domain.CardUsage;
import com.pivot.banking.debitcard.domain.DebitCard;
import com.pivot.banking.debitcard.domain.DebitCardFilter;
import com.pivot.banking.debitcard.domain.Money;
import com.pivot.banking.debitcard.domain.PaymentRequestedEvent;
import com.pivot.banking.debitcard.domain.exception.BusinessRuleViolationException;
import com.pivot.banking.debitcard.domain.exception.ConcurrentModificationException;
import com.pivot.banking.debitcard.domain.exception.ResourceNotFoundException;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DebitCardApplicationServiceTest {

  @Mock private DebitCardRepositoryPort repository;
  @Mock private AccountSnapshotPort accounts;
  @Mock private DebitCardEventPublisher publisher;

  private DebitCardApplicationService service;

  @BeforeEach
  void setUp() {
    service = new DebitCardApplicationService(repository, accounts, publisher);
  }

  @Test
  void issuesCardAgainstConsumedPrimarySnapshot() {
    // Arrange
    UUID customerId = UUID.randomUUID();
    UUID accountId = UUID.randomUUID();
    when(accounts.findByAccountId(accountId)).thenReturn(Maybe.just(snapshot(accountId, customerId, "500.00", true)));
    when(repository.save(any(DebitCard.class)))
        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));
    when(repository.saveUsage(any(CardUsage.class)))
        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));
    when(publisher.publishCardCreated(any())).thenReturn(Completable.complete());

    // Act
    var result =
        service.create(new CreateDebitCardCommand(customerId, accountId, "Jane Doe", "corr-1"));

    // Assert
    result
        .test()
        .assertValue(
            card -> {
              assertEquals(customerId, card.customerId());
              assertEquals(accountId, card.accountId());
              assertEquals("Jane Doe", card.holderName());
              assertEquals(true, card.cardNumber().startsWith("****"));
              assertEquals(true, card.active());
              return true;
            })
        .assertComplete();
    var usageCaptor = ArgumentCaptor.forClass(CardUsage.class);
    verify(repository).saveUsage(usageCaptor.capture());
    assertEquals(new BigDecimal("500.00"), usageCaptor.getValue().availableBalance().amount());
    assertEquals(null, usageCaptor.getValue().version());
    verify(publisher, never()).publishPaymentRequested(any());
  }

  @Test
  void rejectsIssuanceWhenAccountEventHasNotArrived() {
    // Arrange
    UUID accountId = UUID.randomUUID();
    when(accounts.findByAccountId(accountId)).thenReturn(Maybe.empty());

    // Act
    var result =
        service.create(new CreateDebitCardCommand(UUID.randomUUID(), accountId, "Jane Doe", null));

    // Assert
    result
        .test()
        .assertError(
            error ->
                error instanceof BusinessRuleViolationException
                    && error.getMessage().contains("has not arrived yet"));
    verify(repository, never()).save(any());
    verify(repository, never()).saveUsage(any());
  }

  @Test
  void rejectsIssuanceForNonPrimaryOrForeignAccount() {
    // Arrange
    UUID customerId = UUID.randomUUID();
    UUID nonPrimaryAccount = UUID.randomUUID();
    UUID foreignAccount = UUID.randomUUID();
    when(accounts.findByAccountId(nonPrimaryAccount))
        .thenReturn(Maybe.just(snapshot(nonPrimaryAccount, customerId, "500.00", false)));
    when(accounts.findByAccountId(foreignAccount))
        .thenReturn(Maybe.just(snapshot(foreignAccount, UUID.randomUUID(), "500.00", true)));

    // Act
    var nonPrimary =
        service.create(new CreateDebitCardCommand(customerId, nonPrimaryAccount, "Jane Doe", null));
    var foreign =
        service.create(new CreateDebitCardCommand(customerId, foreignAccount, "Jane Doe", null));
    var incomplete =
        service.create(new CreateDebitCardCommand(null, foreignAccount, " ", null));

    // Assert
    nonPrimary.test().assertError(BusinessRuleViolationException.class);
    foreign.test().assertError(BusinessRuleViolationException.class);
    incomplete.test().assertError(BusinessRuleViolationException.class);
    verify(repository, never()).save(any());
  }

  @Test
  void findsCardsAndReportsMissingOnes() {
    // Arrange
    DebitCard card = card(UUID.randomUUID(), UUID.randomUUID(), true);
    when(repository.findById(card.id())).thenReturn(Maybe.just(card));
    UUID missing = UUID.randomUUID();
    when(repository.findById(missing)).thenReturn(Maybe.empty());
    when(repository.findAll(new DebitCardFilter(card.customerId()))).thenReturn(Flowable.just(card));

    // Act
    var found = service.findById(card.id());
    var notFound = service.findById(missing);
    var list = service.findAll(new DebitCardFilter(card.customerId()));

    // Assert
    found.test().assertValue(card).assertComplete();
    notFound.test().assertError(ResourceNotFoundException.class);
    list.test().assertValue(card).assertComplete();
  }

  @Test
  void paysWithOwnCardReducesBalanceAndPublishesEvent() {
    // Arrange
    UUID customerId = UUID.randomUUID();
    UUID accountId = UUID.randomUUID();
    DebitCard card = card(customerId, accountId, true);
    when(repository.findById(card.id())).thenReturn(Maybe.just(card));
    when(repository.findUsage(card.id())).thenReturn(Maybe.just(new CardUsage(card.id(), money("100.00"), 2L)));
    when(repository.saveUsage(any(CardUsage.class)))
        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));
    when(publisher.publishPaymentRequested(any(PaymentRequestedEvent.class)))
        .thenReturn(Completable.complete());

    // Act
    var result =
        service.pay(payment(card.id(), customerId, "25.50", "Groceries", "corr-2"));

    // Assert
    result
        .test()
        .assertValue(
            receipt -> {
              assertEquals(card.id(), receipt.cardId());
              assertEquals(customerId, receipt.customerId());
              assertEquals(accountId, receipt.accountId());
              assertEquals(new BigDecimal("25.50"), receipt.amount().amount());
              return true;
            })
        .assertComplete();
    var usageCaptor = ArgumentCaptor.forClass(CardUsage.class);
    verify(repository).saveUsage(usageCaptor.capture());
    assertEquals(new BigDecimal("74.50"), usageCaptor.getValue().availableBalance().amount());
    var eventCaptor = ArgumentCaptor.forClass(PaymentRequestedEvent.class);
    verify(publisher).publishPaymentRequested(eventCaptor.capture());
    PaymentRequestedEvent event = eventCaptor.getValue();
    assertEquals(card.id(), event.cardId());
    assertEquals(accountId, event.accountId());
    assertEquals(customerId, event.customerId());
    assertEquals(new BigDecimal("25.50"), event.amount());
    assertEquals("PEN", event.currency());
    assertEquals("Groceries", event.description());
    assertEquals("corr-2", event.correlationId());
  }

  @Test
  void rejectsPaymentsForMissingInactiveOrForeignCards() {
    // Arrange
    UUID payer = UUID.randomUUID();
    DebitCard inactive = card(UUID.randomUUID(), UUID.randomUUID(), false);
    DebitCard foreign = card(UUID.randomUUID(), UUID.randomUUID(), true);
    UUID missing = UUID.randomUUID();
    when(repository.findById(inactive.id())).thenReturn(Maybe.just(inactive));
    when(repository.findById(foreign.id())).thenReturn(Maybe.just(foreign));
    when(repository.findById(missing)).thenReturn(Maybe.empty());

    // Act
    var inactiveResult = service.pay(payment(inactive.id(), payer, "10.00", "", "c"));
    var foreignResult = service.pay(payment(foreign.id(), payer, "10.00", "", "c"));
    var missingResult = service.pay(payment(missing, payer, "10.00", "", "c"));

    // Assert
    inactiveResult.test().assertError(BusinessRuleViolationException.class);
    foreignResult
        .test()
        .assertError(
            error ->
                error instanceof BusinessRuleViolationException
                    && error.getMessage().contains("cardholder"));
    missingResult.test().assertError(ResourceNotFoundException.class);
    verify(repository, never()).findUsage(any());
  }

  @Test
  void rejectsPaymentsWithoutPayerOrWithInvalidAmount() {
    // Arrange
    UUID cardId = UUID.randomUUID();

    // Act
    var noPayer =
        service.pay(new DebitCardPaymentCommand(cardId, money("10.00"), "", "c", null));
    var noAmount =
        service.pay(new DebitCardPaymentCommand(cardId, null, "", "c", UUID.randomUUID()));
    var negativeAmount =
        service.pay(payment(cardId, UUID.randomUUID(), "-1.00", "", "c"));

    // Assert
    noPayer.test().assertError(BusinessRuleViolationException.class);
    noAmount.test().assertError(BusinessRuleViolationException.class);
    negativeAmount.test().assertError(BusinessRuleViolationException.class);
    verify(repository, never()).findById(any());
  }

  @Test
  void rejectsPaymentsWithoutUsageOrWithInsufficientBalance() {
    // Arrange
    UUID payer = UUID.randomUUID();
    DebitCard card = card(payer, UUID.randomUUID(), true);
    UUID noUsageCard = card.id();
    DebitCard poorCard = card(payer, UUID.randomUUID(), true);
    when(repository.findById(noUsageCard)).thenReturn(Maybe.just(card));
    when(repository.findUsage(noUsageCard)).thenReturn(Maybe.empty());
    when(repository.findById(poorCard.id())).thenReturn(Maybe.just(poorCard));
    when(repository.findUsage(poorCard.id()))
        .thenReturn(Maybe.just(new CardUsage(poorCard.id(), money("5.00"), 0L)));

    // Act
    var noUsage = service.pay(payment(noUsageCard, payer, "10.00", "", "c"));
    var insufficient = service.pay(payment(poorCard.id(), payer, "10.00", "", "c"));

    // Assert
    noUsage.test().assertError(BusinessRuleViolationException.class);
    insufficient.test().assertError(BusinessRuleViolationException.class);
    verify(repository, never()).saveUsage(any());
    verify(publisher, never()).publishPaymentRequested(any());
  }

  @Test
  void propagatesPersistenceAndEventFailures() {
    // Arrange
    UUID payer = UUID.randomUUID();
    DebitCard card = card(payer, UUID.randomUUID(), true);
    when(repository.findById(eq(card.id()))).thenReturn(Maybe.just(card));
    when(repository.findUsage(card.id()))
        .thenReturn(Maybe.just(new CardUsage(card.id(), money("100.00"), 0L)))
        .thenReturn(Maybe.just(new CardUsage(card.id(), money("100.00"), 0L)));
    when(repository.saveUsage(any(CardUsage.class)))
        .thenReturn(Single.error(new ConcurrentModificationException(card.id())))
        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));
    when(publisher.publishPaymentRequested(any(PaymentRequestedEvent.class)))
        .thenReturn(Completable.error(new IllegalStateException("broker down")));

    // Act
    var conflict = service.pay(payment(card.id(), payer, "10.00", "", "c"));
    var brokerFailure = service.pay(payment(card.id(), payer, "10.00", "", "c"));

    // Assert
    conflict.test().assertError(ConcurrentModificationException.class);
    brokerFailure.test().assertError(IllegalStateException.class);
  }

  private AccountSnapshot snapshot(
      UUID accountId, UUID customerId, String amount, boolean primary) {
    return new AccountSnapshot(accountId, customerId, money(amount), primary);
  }

  private DebitCard card(UUID customerId, UUID accountId, boolean active) {
    return new DebitCard(
        UUID.randomUUID(),
        customerId,
        accountId,
        "**** **** **** 1234",
        "Jane Doe",
        active,
        Instant.parse("2026-01-01T00:00:00Z"));
  }

  private DebitCardPaymentCommand payment(
      UUID cardId, UUID payer, String amount, String description, String correlationId) {
    return new DebitCardPaymentCommand(
        cardId, money(amount), description, correlationId, payer);
  }

  private Money money(String amount) {
    return new Money(new BigDecimal(amount), "PEN");
  }
}
