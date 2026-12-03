package com.pivot.banking.debitcard.infrastructure.adapter.out.persistence;

import com.pivot.banking.debitcard.domain.CardUsage;
import com.pivot.banking.debitcard.domain.Money;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

/** Relational representation of the local available balance of a debit card. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table("card_usage")
public class CardUsageEntity {

  @Id private UUID cardId;
  private BigDecimal availableAmount;
  private String currency;
  @Version private Long version;

  /** Converts a domain usage record to its relational row. */
  public static CardUsageEntity fromDomain(CardUsage usage) {
    return new CardUsageEntity(
        usage.cardId(),
        usage.availableBalance().amount(),
        usage.availableBalance().currency(),
        usage.version());
  }

  /** Rebuilds the domain usage record from its relational row. */
  public CardUsage toDomain() {
    return new CardUsage(cardId, new Money(availableAmount, currency), version);
  }
}
