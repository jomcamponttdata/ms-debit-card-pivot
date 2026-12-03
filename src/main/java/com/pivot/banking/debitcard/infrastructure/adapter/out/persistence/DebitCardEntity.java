package com.pivot.banking.debitcard.infrastructure.adapter.out.persistence;

import com.pivot.banking.debitcard.domain.DebitCard;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

/** Relational representation of a debit card. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table("debit_cards")
public class DebitCardEntity {

  @Id private UUID id;
  private UUID customerId;
  private UUID accountId;
  private String cardNumber;
  private String holderName;
  private boolean active;
  @Version private Long version;
  private Instant createdAt;

  /** Converts a domain card to its relational row. */
  public static DebitCardEntity fromDomain(DebitCard card) {
    return new DebitCardEntity(
        card.id(),
        card.customerId(),
        card.accountId(),
        card.cardNumber(),
        card.holderName(),
        card.active(),
        null,
        card.createdAt());
  }

  /** Rebuilds the domain card from its relational row. */
  public DebitCard toDomain() {
    return new DebitCard(
        id, customerId, accountId, cardNumber, holderName, active, createdAt);
  }
}
