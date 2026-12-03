package com.pivot.banking.debitcard.infrastructure.adapter.in;

import com.pivot.banking.debitcard.application.port.in.DebitCardUseCases.ApplyAccountSnapshot;
import com.pivot.banking.debitcard.domain.AccountOpenedEvent;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.adapter.rxjava.RxJava3Adapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Consumes banking.account.opened.v1 to build the local primary-account read model. */
@Configuration
public class AccountOpenedConsumer {

  private static final Logger LOGGER = LoggerFactory.getLogger(AccountOpenedConsumer.class);

  /**
   * Returns the reactive consumer bound to the account-opened topic.
   *
   * <p>A reactive {@code Function<Flux<T>, Mono<Void>>} with {@code then()} is the documented Spring
   * Cloud Stream form: the framework subscribes to the returned {@code Mono}, so no manual
   * subscription is needed.
   */
  @Bean
  public Function<Flux<AccountOpenedEvent>, Mono<Void>> accountIn(
      ApplyAccountSnapshot applyAccountSnapshot) {
    return events ->
        events
            .concatMap(
                event ->
                    RxJava3Adapter.completableToMono(applyAccountSnapshot.apply(event))
                        .onErrorResume(
                            failure -> {
                              LOGGER.warn("Could not apply account opened event", failure);
                              return Mono.empty();
                            }))
            .then();
  }
}
