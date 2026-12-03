package com.pivot.banking.debitcard.infrastructure.adapter.in;

import com.pivot.banking.debitcard.adapter.in.api.DebitCardsApi;
import com.pivot.banking.debitcard.adapter.in.dto.DebitCardCreateRequest;
import com.pivot.banking.debitcard.adapter.in.dto.DebitCardPaymentRequest;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.CreateDebitCard;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.GetDebitCards;
import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.PayWithDebitCard;
import com.pivot.banking.debitcard.domain.DebitCardFilter;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ServerWebExchange;
import reactor.adapter.rxjava.RxJava3Adapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** REST adapter for debit card endpoints. */
@Controller
public class DebitCardController implements DebitCardsApi {

  private static final String PATH = "/api/v1/debit-cards";
  private static final String PAYER_ID_HEADER = "X-Customer-Id";

  private final CreateDebitCard createDebitCard;
  private final GetDebitCards getDebitCards;
  private final PayWithDebitCard payWithDebitCard;
  private final DebitCardRestMapper mapper;

  /** Creates the controller with its use cases and REST mapper. */
  public DebitCardController(
      CreateDebitCard createDebitCard,
      GetDebitCards getDebitCards,
      PayWithDebitCard payWithDebitCard,
      DebitCardRestMapper mapper) {
    this.createDebitCard = createDebitCard;
    this.getDebitCards = getDebitCards;
    this.payWithDebitCard = payWithDebitCard;
    this.mapper = mapper;
  }

  /** Issues a debit card. */
  @Override
  public Mono<ResponseEntity<com.pivot.banking.debitcard.adapter.in.dto.DebitCard>>
      createDebitCard(
          Mono<DebitCardCreateRequest> request, ServerWebExchange exchange) {
    return request
        .flatMap(
            body ->
                RxJava3Adapter.singleToMono(
                    createDebitCard.create(mapper.toCreateCommand(body, correlationId(exchange)))))
        .map(mapper::toCardResponse)
        .map(
            card ->
                ResponseEntity.created(URI.create(PATH + "/" + card.getId())).body(card));
  }

  /** Returns the cards matching the optional cardholder filter. */
  @Override
  public Mono<ResponseEntity<Flux<com.pivot.banking.debitcard.adapter.in.dto.DebitCard>>>
      findAllDebitCards(@Nullable UUID customerId, ServerWebExchange exchange) {
    Flux<com.pivot.banking.debitcard.adapter.in.dto.DebitCard> cards =
        RxJava3Adapter.flowableToFlux(getDebitCards.findAll(new DebitCardFilter(customerId)))
            .map(mapper::toCardResponse);
    return Mono.just(ResponseEntity.ok(cards));
  }

  /** Returns a card by identifier. */
  @Override
  public Mono<ResponseEntity<com.pivot.banking.debitcard.adapter.in.dto.DebitCard>>
      findDebitCardById(UUID cardId, ServerWebExchange exchange) {
    return RxJava3Adapter.singleToMono(getDebitCards.findById(cardId))
        .map(mapper::toCardResponse)
        .map(ResponseEntity::ok);
  }

  /**
   * Accepts a payment from the authenticated cardholder.
   *
   * <p>The generated header parameter is ignored: the trusted value is read from the exchange
   * because the gateway overwrites any client-supplied value of this header.
   */
  @Override
  public Mono<ResponseEntity<com.pivot.banking.debitcard.adapter.in.dto.PaymentReceipt>>
      payDebitCard(
          UUID cardId,
          UUID customerIdHeader,
          Mono<DebitCardPaymentRequest> request,
          ServerWebExchange exchange) {
    UUID payerCustomerId = payerCustomerId(exchange);
    return request
        .flatMap(
            body ->
                RxJava3Adapter.singleToMono(
                    payWithDebitCard.pay(
                        mapper.toPaymentCommand(
                            cardId, body, payerCustomerId, correlationId(exchange)))))
        .map(mapper::toPaymentResponse)
        .map(
            receipt ->
                ResponseEntity.created(URI.create(PATH + "/" + cardId + "/payments"))
                    .body(receipt));
  }

  private String correlationId(ServerWebExchange exchange) {
    String responseHeader = exchange.getResponse().getHeaders().getFirst("X-Correlation-ID");
    return responseHeader != null
        ? responseHeader
        : exchange.getRequest().getHeaders().getFirst("X-Correlation-ID");
  }

  private UUID payerCustomerId(ServerWebExchange exchange) {
    String header = exchange.getRequest().getHeaders().getFirst(PAYER_ID_HEADER);
    if (header == null || header.isBlank()) {
      throw new IllegalArgumentException("X-Customer-Id header is required");
    }
    try {
      return UUID.fromString(header);
    } catch (IllegalArgumentException failure) {
      throw new IllegalArgumentException("X-Customer-Id header must be a UUID", failure);
    }
  }
}
