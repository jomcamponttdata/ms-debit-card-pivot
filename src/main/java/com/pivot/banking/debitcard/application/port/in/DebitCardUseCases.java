package com.pivot.banking.debitcard.application.port.in;

import com.pivot.banking.debitcard.domain.AccountOpenedEvent;
import com.pivot.banking.debitcard.domain.AccountPrimaryChangedEvent;
import com.pivot.banking.debitcard.domain.DebitCard;
import com.pivot.banking.debitcard.domain.DebitCardFilter;
import com.pivot.banking.debitcard.domain.Money;
import com.pivot.banking.debitcard.domain.PaymentReceipt;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import java.util.UUID;

/** Inbound contracts for debit card issuance, lookup and payments. */
public final class DebitCardUseCases {

  private DebitCardUseCases() {}

  /** Data required to issue a debit card against a primary account. */
  public record CreateDebitCardCommand(
      UUID customerId, UUID accountId, String holderName, String correlationId) {}

  /** Data required by a cardholder payment. */
  public record DebitCardPaymentCommand(
      UUID cardId,
      Money amount,
      String description,
      String correlationId,
      UUID payerCustomerId) {}

  /** Issues a debit card. */
  public interface CreateDebitCard {
    Single<DebitCard> create(CreateDebitCardCommand command);
  }

  /** Retrieves debit cards. */
  public interface GetDebitCards {
    Single<DebitCard> findById(UUID cardId);

    Flowable<DebitCard> findAll(DebitCardFilter filter);
  }

  /** Accepts a payment from the cardholder and publishes its downstream event. */
  public interface PayWithDebitCard {
    Single<PaymentReceipt> pay(DebitCardPaymentCommand command);
  }

  /** Applies a consumed primary-account event to the local read model. */
  public interface ApplyAccountSnapshot {
    Completable apply(AccountOpenedEvent event);
  }

  /** Replaces the local primary-account snapshot after an explicit primary change. */
  public interface ApplyPrimaryAccountChange {
    Completable apply(AccountPrimaryChangedEvent event);
  }
}
