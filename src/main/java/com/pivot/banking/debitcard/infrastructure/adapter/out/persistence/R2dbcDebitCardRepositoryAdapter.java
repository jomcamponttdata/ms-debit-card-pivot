package com.pivot.banking.debitcard.infrastructure.adapter.out.persistence;

import com.pivot.banking.debitcard.application.port.out.DebitCardRepositoryPort;
import com.pivot.banking.debitcard.domain.CardUsage;
import com.pivot.banking.debitcard.domain.DebitCard;
import com.pivot.banking.debitcard.domain.DebitCardFilter;
import com.pivot.banking.debitcard.domain.exception.ConcurrentModificationException;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import reactor.adapter.rxjava.RxJava3Adapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** R2DBC implementation of the debit card persistence port. */
@Repository
public class R2dbcDebitCardRepositoryAdapter implements DebitCardRepositoryPort {

  private final SpringDataDebitCardRepository repository;
  private final SpringDataCardUsageRepository usageRepository;
  private final R2dbcEntityTemplate template;

  /** Creates the adapter with the Spring Data repositories and query template. */
  public R2dbcDebitCardRepositoryAdapter(
      SpringDataDebitCardRepository repository,
      SpringDataCardUsageRepository usageRepository,
      R2dbcEntityTemplate template) {
    this.repository = repository;
    this.usageRepository = usageRepository;
    this.template = template;
  }

  /** Saves a card with optimistic locking. */
  @Override
  @Transactional
  public Single<DebitCard> save(DebitCard card) {
    Mono<DebitCard> result =
        repository
            .save(DebitCardEntity.fromDomain(card))
            .map(DebitCardEntity::toDomain)
            .onErrorMap(
                OptimisticLockingFailureException.class,
                failure -> new ConcurrentModificationException(card.id()));
    return RxJava3Adapter.monoToSingle(result);
  }

  /** Finds a card by identifier. */
  @Override
  public Maybe<DebitCard> findById(UUID cardId) {
    Mono<DebitCard> result = repository.findById(cardId).map(DebitCardEntity::toDomain);
    return RxJava3Adapter.monoToMaybe(result);
  }

  /** Finds cards matching the optional customer filter in a stable order. */
  @Override
  public Flowable<DebitCard> findAll(DebitCardFilter filter) {
    Criteria criteria =
        filter.customerId() == null
            ? Criteria.empty()
            : Criteria.where("customerId").is(filter.customerId());
    Query query =
        Query.query(criteria).sort(Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id")));
    Flux<DebitCard> result =
        template.select(query, DebitCardEntity.class).map(DebitCardEntity::toDomain);
    return RxJava3Adapter.fluxToFlowable(result);
  }

  /** Finds the local usage record of a card. */
  @Override
  public Maybe<CardUsage> findUsage(UUID cardId) {
    Mono<CardUsage> result = usageRepository.findById(cardId).map(CardUsageEntity::toDomain);
    return RxJava3Adapter.monoToMaybe(result);
  }

  /** Saves a usage record with optimistic locking. */
  @Override
  @Transactional
  public Single<CardUsage> saveUsage(CardUsage usage) {
    Mono<CardUsage> result =
        usageRepository
            .save(CardUsageEntity.fromDomain(usage))
            .map(CardUsageEntity::toDomain)
            .onErrorMap(
                OptimisticLockingFailureException.class,
                failure -> new ConcurrentModificationException(usage.cardId()));
    return RxJava3Adapter.monoToSingle(result);
  }
}
