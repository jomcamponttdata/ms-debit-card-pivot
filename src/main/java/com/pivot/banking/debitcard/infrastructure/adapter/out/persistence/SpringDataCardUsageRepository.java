package com.pivot.banking.debitcard.infrastructure.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;

/** Spring Data repository for card usage rows. */
public interface SpringDataCardUsageRepository extends R2dbcRepository<CardUsageEntity, UUID> {}
