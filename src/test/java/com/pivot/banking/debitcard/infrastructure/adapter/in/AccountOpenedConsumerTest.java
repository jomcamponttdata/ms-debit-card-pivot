package com.pivot.banking.debitcard.infrastructure.adapter.in;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.ApplyAccountSnapshot;
import com.pivot.banking.debitcard.domain.AccountOpenedEvent;
import io.reactivex.rxjava3.core.Completable;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class AccountOpenedConsumerTest {

  @Mock private ApplyAccountSnapshot applyAccountSnapshot;

  @Test
  void appliesEachConsumedEvent() {
    // Arrange
    when(applyAccountSnapshot.apply(any(AccountOpenedEvent.class)))
        .thenReturn(Completable.complete());
    var consumer = new AccountOpenedConsumer().accountIn(applyAccountSnapshot);
    var event = event();

    // Act
    var result = consumer.apply(Flux.just(event));

    // Assert
    StepVerifier.create(result).verifyComplete();
    verify(applyAccountSnapshot).apply(event);
  }

  @Test
  void logsAndContinuesAfterFailedEvent() {
    // Arrange
    when(applyAccountSnapshot.apply(any(AccountOpenedEvent.class)))
        .thenReturn(Completable.error(new IllegalStateException("invalid event")));
    var consumer = new AccountOpenedConsumer().accountIn(applyAccountSnapshot);

    // Act
    var result = consumer.apply(Flux.just(event(), event()));

    // Assert
    StepVerifier.create(result).verifyComplete();
    verify(applyAccountSnapshot, org.mockito.Mockito.times(2))
        .apply(any(AccountOpenedEvent.class));
  }

  private AccountOpenedEvent event() {
    return new AccountOpenedEvent(
        UUID.randomUUID(),
        UUID.randomUUID(),
        List.of(),
        "CHECKING",
        "PEN",
        new BigDecimal("100.00"),
        true,
        java.time.Instant.now(),
        "correlation-1");
  }
}
