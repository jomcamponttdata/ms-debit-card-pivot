package com.pivot.banking.debitcard.infrastructure.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;

/** Spring Data repository for debit card rows. */
public interface SpringDataDebitCardRepository extends R2dbcRepository<DebitCardEntity, UUID> {}
