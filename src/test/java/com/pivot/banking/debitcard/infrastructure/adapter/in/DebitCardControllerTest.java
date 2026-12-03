package com.pivot.banking.debitcard.infrastructure.adapter.in;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.CreateDebitCard;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.CreateDebitCardCommand;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.DebitCardPaymentCommand;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.GetDebitCards;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.PayWithDebitCard;
import com.pivot.banking.debitcard.domain.DebitCardFilter;
import com.pivot.banking.debitcard.domain.Money;
import com.pivot.banking.debitcard.domain.PaymentReceipt;
import com.pivot.banking.debitcard.domain.exception.BusinessRuleViolationException;
import com.pivot.banking.debitcard.domain.exception.ResourceNotFoundException;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class DebitCardControllerTest {

  private static final String URI = "/api/v1/debit-cards";

  @Mock private CreateDebitCard createDebitCard;
  @Mock private GetDebitCards getDebitCards;
  @Mock private PayWithDebitCard payWithDebitCard;
  @Spy private DebitCardRestMapper mapper = new DebitCardRestMapper();

  private DebitCardController controller;
  private WebTestClient webTestClient;

  @BeforeEach
  void setUp() {
    controller = new DebitCardController(createDebitCard, getDebitCards, payWithDebitCard, mapper);
    webTestClient =
        WebTestClient.bindToController(controller)
            .controllerAdvice(new DebitCardExceptionHandler())
            .build();
  }

  @Test
  void createsCardAndReturnsLocation() {
    // Arrange
    UUID customerId = UUID.randomUUID();
    UUID accountId = UUID.randomUUID();
    var created = card(customerId, accountId);
    when(createDebitCard.create(any(CreateDebitCardCommand.class))).thenReturn(Single.just(created));

    // Act
    var response =
        webTestClient
            .post()
            .uri(URI)
            .header("X-Correlation-ID", "card-create-1")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(
                "{\"customerId\":\"%s\",\"accountId\":\"%s\",\"holderName\":\"Jane Doe\"}"
                    .formatted(customerId, accountId))
            .exchange();

    // Assert
    response
        .expectStatus()
        .isCreated()
        .expectHeader()
        .valueEquals("Location", URI + "/" + created.id())
        .expectBody()
        .jsonPath("$.id")
        .isEqualTo(created.id().toString())
        .jsonPath("$.holderName")
        .isEqualTo("Jane Doe");
    var captor = ArgumentCaptor.forClass(CreateDebitCardCommand.class);
    verify(createDebitCard).create(captor.capture());
    assertEquals(customerId, captor.getValue().customerId());
    assertEquals(accountId, captor.getValue().accountId());
    assertEquals("card-create-1", captor.getValue().correlationId());
  }

  @Test
  void findsCardByIdAndListsByCustomer() {
    // Arrange
    var existing = card(UUID.randomUUID(), UUID.randomUUID());
    when(getDebitCards.findById(existing.id())).thenReturn(Single.just(existing));
    when(getDebitCards.findAll(new DebitCardFilter(null))).thenReturn(Flowable.just(existing));
    when(getDebitCards.findAll(new DebitCardFilter(existing.customerId())))
        .thenReturn(Flowable.empty());

    // Act
    var byId = webTestClient.get().uri(URI + "/{id}", existing.id()).exchange();
    var all = webTestClient.get().uri(URI).exchange();
    var filtered =
        webTestClient
            .get()
            .uri(builder -> builder.path(URI).queryParam("customerId", existing.customerId()).build())
            .exchange();

    // Assert
    byId.expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.cardNumber")
        .isEqualTo("**** **** **** 1234");
    all.expectStatus().isOk().expectBody().jsonPath("$[0].id").isEqualTo(existing.id().toString());
    filtered.expectStatus().isOk().expectBody().json("[]");
  }

  @Test
  void mapsMissingCardTo404AndBusinessRuleTo422() {
    // Arrange
    UUID missing = UUID.randomUUID();
    UUID conflicted = UUID.randomUUID();
    when(getDebitCards.findById(missing))
        .thenReturn(Single.error(new ResourceNotFoundException("Card not found")));
    when(createDebitCard.create(any(CreateDebitCardCommand.class)))
        .thenReturn(Single.error(new BusinessRuleViolationException("Snapshot missing")));

    // Act
    var notFound = webTestClient.get().uri(URI + "/{id}", missing).exchange();
    var rejected =
        webTestClient
            .post()
            .uri(URI)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(
                "{\"customerId\":\"%s\",\"accountId\":\"%s\",\"holderName\":\"Jane Doe\"}"
                    .formatted(UUID.randomUUID(), conflicted))
            .exchange();

    // Assert
    notFound.expectStatus().isNotFound().expectBody().jsonPath("$.status").isEqualTo(404);
    rejected
        .expectStatus()
        .value(status -> assertEquals(422, status))
        .expectBody()
        .jsonPath("$.detail")
        .isEqualTo("Snapshot missing");
  }

  @Test
  void paysWithTrustedCardholderHeader() {
    // Arrange
    UUID cardId = UUID.randomUUID();
    UUID payer = UUID.randomUUID();
    var receipt = new PaymentReceipt(
        cardId,
        payer,
        UUID.randomUUID(),
        new Money(new BigDecimal("25.50"), "PEN"),
        "Groceries",
        "corr-pay-1",
        Instant.parse("2026-01-01T00:00:00Z"));
    when(payWithDebitCard.pay(any(DebitCardPaymentCommand.class))).thenReturn(Single.just(receipt));

    // Act
    var response =
        webTestClient
            .post()
            .uri(URI + "/{id}/payments", cardId)
            .header("X-Customer-Id", payer.toString())
            .header("X-Correlation-ID", "corr-pay-1")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("{\"amount\":25.50,\"currency\":\"PEN\",\"description\":\"Groceries\"}")
            .exchange();

    // Assert
    response
        .expectStatus()
        .isCreated()
        .expectBody()
        .jsonPath("$.amount")
        .isEqualTo(25.50)
        .jsonPath("$.currency")
        .isEqualTo("PEN");
    var captor = ArgumentCaptor.forClass(DebitCardPaymentCommand.class);
    verify(payWithDebitCard).pay(captor.capture());
    assertEquals(payer, captor.getValue().payerCustomerId());
    assertEquals(new BigDecimal("25.50"), captor.getValue().amount().amount());
    assertEquals("corr-pay-1", captor.getValue().correlationId());
  }

  @Test
  void rejectsPaymentsWithoutOrWithMalformedPayerHeader() {
    // Arrange
    UUID cardId = UUID.randomUUID();

    // Act
    var missing =
        webTestClient
            .post()
            .uri(URI + "/{id}/payments", cardId)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("{\"amount\":25.50,\"currency\":\"PEN\"}")
            .exchange();
    var malformed =
        webTestClient
            .post()
            .uri(URI + "/{id}/payments", cardId)
            .header("X-Customer-Id", "not-a-uuid")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("{\"amount\":25.50,\"currency\":\"PEN\"}")
            .exchange();

    // Assert
    missing.expectStatus().isBadRequest();
    malformed.expectStatus().isBadRequest();
    verify(payWithDebitCard, never()).pay(any());
  }

  @Test
  void parsesPayerHeaderFromExchange() {
    // Arrange
    UUID cardId = UUID.randomUUID();
    UUID payer = UUID.randomUUID();
    var valid =
        MockServerWebExchange.from(
            MockServerHttpRequest.post(URI + "/" + cardId + "/payments")
                .header("X-Customer-Id", payer.toString()));
    var missing =
        MockServerWebExchange.from(
            MockServerHttpRequest.post(URI + "/" + cardId + "/payments"));
    var malformed =
        MockServerWebExchange.from(
            MockServerHttpRequest.post(URI + "/" + cardId + "/payments")
                .header("X-Customer-Id", "invalid"));

    // Act
    var result = controller.payDebitCard(cardId, null, Mono.empty(), valid);

    // Assert
    StepVerifier.create(result).verifyComplete();
    assertThrows(
        IllegalArgumentException.class,
        () -> controller.payDebitCard(cardId, null, Mono.empty(), missing));
    assertThrows(
        IllegalArgumentException.class,
        () -> controller.payDebitCard(cardId, null, Mono.empty(), malformed));
    verify(payWithDebitCard, never()).pay(any());
  }

  private com.pivot.banking.debitcard.domain.DebitCard card(UUID customerId, UUID accountId) {
    return new com.pivot.banking.debitcard.domain.DebitCard(
        UUID.randomUUID(),
        customerId,
        accountId,
        "**** **** **** 1234",
        "Jane Doe",
        true,
        Instant.parse("2026-01-01T00:00:00Z"));
  }
}
