package com.pivot.banking.debitcard.infrastructure.adapter.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pivot.banking.debitcard.domain.CardUsage;
import com.pivot.banking.debitcard.domain.DebitCard;
import com.pivot.banking.debitcard.domain.DebitCardFilter;
import com.pivot.banking.debitcard.domain.Money;
import com.pivot.banking.debitcard.domain.exception.ConcurrentModificationException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Query;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@ExtendWith(MockitoExtension.class)
class R2dbcDebitCardRepositoryAdapterTest {

  @Mock private SpringDataDebitCardRepository repository;
  @Mock private SpringDataCardUsageRepository usageRepository;
  @Mock private R2dbcEntityTemplate template;
  @InjectMocks private R2dbcDebitCardRepositoryAdapter adapter;

  @Test
  void savesCardAndMapsOptimisticFailure() {
    // Arrange
    DebitCard card = card();
    when(repository.save(any(DebitCardEntity.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)))
        .thenReturn(Mono.error(new OptimisticLockingFailureException("stale")));

    // Act
    var saved = adapter.save(card);
    var conflict = adapter.save(card);

    // Assert
    saved.test().assertResult(card);
    conflict.test().assertError(ConcurrentModificationException.class);
  }

  @Test
  void findsCardByIdOrReturnsEmpty() {
    // Arrange
    DebitCard card = card();
    UUID missing = UUID.randomUUID();
    when(repository.findById(card.id())).thenReturn(Mono.just(DebitCardEntity.fromDomain(card)));
    when(repository.findById(missing)).thenReturn(Mono.empty());

    // Act
    var found = adapter.findById(card.id());
    var empty = adapter.findById(missing);

    // Assert
    found.test().assertValue(card).assertComplete();
    empty.test().assertNoValues().assertComplete();
  }

  @Test
  void findsCardsWithAndWithoutCustomerFilter() {
    // Arrange
    when(template.select(any(Query.class), any(Class.class)))
        .thenReturn(Flux.just(DebitCardEntity.fromDomain(card())));

    // Act
    var filtered = adapter.findAll(new DebitCardFilter(UUID.randomUUID()));
    var unfiltered = adapter.findAll(new DebitCardFilter(null));

    // Assert
    filtered.test().assertValueCount(1).assertComplete();
    unfiltered.test().assertValueCount(1).assertComplete();
    var query = ArgumentCaptor.forClass(Query.class);
    verify(template, org.mockito.Mockito.times(2)).select(query.capture(), any(Class.class));
    assertTrue(query.getAllValues().get(0).getCriteria().toString().contains("customerId"));
    assertFalse(query.getAllValues().get(1).getCriteria().toString().contains("customerId"));
  }

  @Test
  void findsUsageByIdOrReturnsEmpty() {
    // Arrange
    CardUsage usage = usage();
    UUID missing = UUID.randomUUID();
    when(usageRepository.findById(usage.cardId()))
        .thenReturn(Mono.just(CardUsageEntity.fromDomain(usage)));
    when(usageRepository.findById(missing)).thenReturn(Mono.empty());

    // Act
    var found = adapter.findUsage(usage.cardId());
    var empty = adapter.findUsage(missing);

    // Assert
    found.test().assertValue(usage).assertComplete();
    empty.test().assertNoValues().assertComplete();
  }

  @Test
  void savesUsageAndMapsOptimisticFailure() {
    // Arrange
    CardUsage usage = usage();
    when(usageRepository.save(any(CardUsageEntity.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)))
        .thenReturn(Mono.error(new OptimisticLockingFailureException("stale")));

    // Act
    var saved = adapter.saveUsage(usage);
    var conflict = adapter.saveUsage(usage);

    // Assert
    saved.test().assertResult(usage);
    conflict.test().assertError(ConcurrentModificationException.class);
  }

  private DebitCard card() {
    return new DebitCard(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        "**** **** **** 1234",
        "Jane Doe",
        true,
        Instant.parse("2026-01-01T00:00:00Z"));
  }

  private CardUsage usage() {
    return new CardUsage(UUID.randomUUID(), new Money(new BigDecimal("100.00"), "PEN"), 1L);
  }
}
