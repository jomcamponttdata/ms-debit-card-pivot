package com.pivot.banking.debitcard.application.port.out;

import com.pivot.banking.debitcard.domain.CardUsage;
import com.pivot.banking.debitcard.domain.DebitCard;
import com.pivot.banking.debitcard.domain.DebitCardFilter;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import java.util.UUID;

/** Persistence contract for debit cards and their local usage records. */
public interface DebitCardRepositoryPort {

  /** Persists a card with optimistic locking. */
  Single<DebitCard> save(DebitCard card);

  /** Finds a card by identifier. */
  Maybe<DebitCard> findById(UUID cardId);

  /** Finds cards matching the filter. */
  Flowable<DebitCard> findAll(DebitCardFilter filter);

  /** Finds the local available balance of a card. */
  Maybe<CardUsage> findUsage(UUID cardId);

  /** Persists a usage record with optimistic locking. */
  Single<CardUsage> saveUsage(CardUsage usage);
}
