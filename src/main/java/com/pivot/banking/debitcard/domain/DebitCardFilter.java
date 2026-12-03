package com.pivot.banking.debitcard.domain;

import java.util.UUID;

/** Criteria used to list debit cards. */
public record DebitCardFilter(UUID customerId) {}
