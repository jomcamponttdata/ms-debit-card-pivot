package com.pivot.banking.debitcard.infrastructure.adapter.out.event;

import com.pivot.banking.debitcard.application.port.out.DebitCardEventPublisher;
import com.pivot.banking.debitcard.domain.DebitCardCreatedEvent;
import com.pivot.banking.debitcard.domain.PaymentRequestedEvent;
import io.reactivex.rxjava3.core.Completable;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;
import reactor.adapter.rxjava.RxJava3Adapter;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** Publishes debit card events through a Spring Cloud Stream output binding. */
@Component
public class StreamBridgeDebitCardEventPublisher implements DebitCardEventPublisher {

  /** Name of the output binding declared in the service configuration. */
  public static final String PAYMENT_BINDING = "paymentOut-out-0";

  /** Name of the debit-card-created output binding. */
  public static final String CARD_CREATED_BINDING = "cardCreatedOut-out-0";

  private final StreamBridge streamBridge;

  /** Creates the publisher with the Spring Cloud Stream bridge. */
  public StreamBridgeDebitCardEventPublisher(StreamBridge streamBridge) {
    this.streamBridge = streamBridge;
  }

  /** Sends a debit-card-created event to the configured Kafka destination. */
  @Override
  public Completable publishCardCreated(DebitCardCreatedEvent event) {
    // StreamBridge.send() is synchronous: run it on the elastic scheduler.
    return RxJava3Adapter.monoToCompletable(
        Mono.fromRunnable(() -> streamBridge.send(CARD_CREATED_BINDING, event))
            .subscribeOn(Schedulers.boundedElastic()));
  }

  /** Sends a payment-requested event to the configured Kafka destination. */
  @Override
  public Completable publishPaymentRequested(PaymentRequestedEvent event) {
    return RxJava3Adapter.monoToCompletable(
        Mono.fromRunnable(() -> streamBridge.send(PAYMENT_BINDING, event))
            .subscribeOn(Schedulers.boundedElastic()));
  }
}
