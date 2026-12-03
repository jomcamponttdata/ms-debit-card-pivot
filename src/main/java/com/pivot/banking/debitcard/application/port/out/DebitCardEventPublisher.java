package com.pivot.banking.debitcard.application.port.out;

import com.pivot.banking.debitcard.domain.DebitCardCreatedEvent;
import com.pivot.banking.debitcard.domain.PaymentRequestedEvent;
import io.reactivex.rxjava3.core.Completable;

/** Publishes debit card domain events to Kafka. */
public interface DebitCardEventPublisher {

  /** Publishes a debit-card-created event after a card is issued. */
  Completable publishCardCreated(DebitCardCreatedEvent event);

  /** Publishes a payment-requested event. */
  Completable publishPaymentRequested(PaymentRequestedEvent event);
}
