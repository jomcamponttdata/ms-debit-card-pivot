package com.pivot.banking.debitcard.infrastructure.adapter.in;

import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.ApplyPrimaryAccountChange;
import com.pivot.banking.debitcard.domain.AccountPrimaryChangedEvent;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.adapter.rxjava.RxJava3Adapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Consumes banking.account.primary-changed.v1 to refresh the local account read model. */
@Configuration
public class PrimaryAccountChangedConsumer {

  private static final Logger LOGGER = LoggerFactory.getLogger(PrimaryAccountChangedConsumer.class);

  /**
   * Returns the reactive consumer bound to the primary-changed topic.
   *
   * <p>The documented {@code Function<Flux<T>, Mono<Void>>} form with {@code then()} lets Spring
   * Cloud Stream subscribe to the returned publisher, avoiding manual subscriptions.
   */
  @Bean
  public Function<Flux<AccountPrimaryChangedEvent>, Mono<Void>> primaryChangedIn(
      ApplyPrimaryAccountChange applyPrimaryAccountChange) {
    return events ->
        events
            .concatMap(
                event ->
                    RxJava3Adapter.completableToMono(applyPrimaryAccountChange.apply(event))
                        .onErrorResume(
                            failure -> {
                              LOGGER.warn("Could not apply primary-changed event", failure);
                              return Mono.empty();
                            }))
            .then();
  }
}
