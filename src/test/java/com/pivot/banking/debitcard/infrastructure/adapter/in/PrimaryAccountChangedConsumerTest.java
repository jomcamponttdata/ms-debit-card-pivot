package com.pivot.banking.debitcard.infrastructure.adapter.in;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.ApplyPrimaryAccountChange;
import com.pivot.banking.debitcard.domain.AccountPrimaryChangedEvent;
import io.reactivex.rxjava3.core.Completable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class PrimaryAccountChangedConsumerTest {

  @Mock private ApplyPrimaryAccountChange applyPrimaryAccountChange;

  @Test
  void appliesEachConsumedEvent() {
    // Arrange
    when(applyPrimaryAccountChange.apply(any(AccountPrimaryChangedEvent.class)))
        .thenReturn(Completable.complete());
    var consumer = new PrimaryAccountChangedConsumer().primaryChangedIn(applyPrimaryAccountChange);
    var event = event();

    // Act
    var result = consumer.apply(Flux.just(event));

    // Assert
    StepVerifier.create(result).verifyComplete();
    verify(applyPrimaryAccountChange).apply(event);
  }

  @Test
  void logsAndContinuesAfterFailedEvent() {
    // Arrange
    when(applyPrimaryAccountChange.apply(any(AccountPrimaryChangedEvent.class)))
        .thenReturn(Completable.error(new IllegalStateException("invalid event")));
    var consumer = new PrimaryAccountChangedConsumer().primaryChangedIn(applyPrimaryAccountChange);

    // Act
    var result = consumer.apply(Flux.just(event(), event()));

    // Assert
    StepVerifier.create(result).verifyComplete();
    verify(applyPrimaryAccountChange, times(2)).apply(any(AccountPrimaryChangedEvent.class));
  }

  private AccountPrimaryChangedEvent event() {
    return new AccountPrimaryChangedEvent(
        UUID.randomUUID(),
        UUID.randomUUID(),
        List.of(),
        "CHECKING",
        "PEN",
        new BigDecimal("100.00"),
        true,
        UUID.randomUUID(),
        Instant.now(),
        "correlation-2");
  }
}
