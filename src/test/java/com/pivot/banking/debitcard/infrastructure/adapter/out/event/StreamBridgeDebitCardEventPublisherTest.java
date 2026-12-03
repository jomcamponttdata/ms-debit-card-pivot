package com.pivot.banking.debitcard.infrastructure.adapter.out.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pivot.banking.debitcard.domain.PaymentRequestedEvent;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.stream.function.StreamBridge;

@ExtendWith(MockitoExtension.class)
class StreamBridgeDebitCardEventPublisherTest {

  @Mock private StreamBridge streamBridge;

  private StreamBridgeDebitCardEventPublisher publisher;

  @BeforeEach
  void setUp() {
    publisher = new StreamBridgeDebitCardEventPublisher(streamBridge);
  }

  @Test
  void publishesPaymentRequestedEvent() {
    // Arrange
    PaymentRequestedEvent event = event();

    // Act
    var result = publisher.publishPaymentRequested(event);

    // Assert
    result.test().awaitDone(5, TimeUnit.SECONDS).assertComplete();
    verify(streamBridge).send(eq("paymentOut-out-0"), eq(event));
    assertEquals("corr-1", event.correlationId());
  }

  @Test
  void propagatesSendFailures() {
    // Arrange
    PaymentRequestedEvent event = event();
    doThrow(new IllegalStateException("broker down"))
        .when(streamBridge)
        .send(eq("paymentOut-out-0"), eq(event));

    // Act
    var result = publisher.publishPaymentRequested(event);

    // Assert
    result.test().awaitDone(5, TimeUnit.SECONDS).assertError(IllegalStateException.class);
  }

  private PaymentRequestedEvent event() {
    return new PaymentRequestedEvent(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        new BigDecimal("25.50"),
        "PEN",
        "Groceries",
        "corr-1");
  }
}
