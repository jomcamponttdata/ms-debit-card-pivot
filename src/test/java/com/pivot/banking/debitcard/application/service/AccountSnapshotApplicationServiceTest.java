package com.pivot.banking.debitcard.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pivot.banking.debitcard.application.port.out.AccountSnapshotPort;
import com.pivot.banking.debitcard.domain.AccountOpenedEvent;
import com.pivot.banking.debitcard.domain.AccountPrimaryChangedEvent;
import com.pivot.banking.debitcard.domain.AccountSnapshot;
import io.reactivex.rxjava3.core.Completable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountSnapshotApplicationServiceTest {

  @Mock private AccountSnapshotPort snapshots;

  private AccountSnapshotApplicationService service;

  @BeforeEach
  void setUp() {
    service = new AccountSnapshotApplicationService(snapshots);
  }

  @Test
  void storesPrimaryAccountSnapshot() {
    // Arrange
    when(snapshots.save(any(AccountSnapshot.class))).thenReturn(Completable.complete());

    // Act
    var result = service.apply(event(true));

    // Assert
    result.test().assertComplete();
    var captor = ArgumentCaptor.forClass(AccountSnapshot.class);
    verify(snapshots).save(captor.capture());
    AccountSnapshot snapshot = captor.getValue();
    assertEquals(true, snapshot.primaryAccount());
    assertEquals("PEN", snapshot.currency());
  }

  @Test
  void ignoresNonPrimaryAccounts() {
    // Act
    var result = service.apply(event(false));

    // Assert
    result.test().assertComplete();
    verify(snapshots, never()).save(any());
  }

  @Test
  void rejectsNullAndIncompleteEvents() {
    // Arrange
    var incomplete =
        new AccountOpenedEvent(
            UUID.randomUUID(), null, List.of(), "CHECKING", "PEN", new BigDecimal("500.00"), true,
            Instant.now(), "correlation-1");

    // Act
    var nullEvent = service.apply((AccountOpenedEvent) null);
    var incompleteEvent = service.apply(incomplete);

    // Assert
    nullEvent.test().assertError(IllegalArgumentException.class);
    incompleteEvent.test().assertError(IllegalArgumentException.class);
    verify(snapshots, never()).save(any());
  }

  @Test
  void propagatesStoreFailures() {
    // Arrange
    when(snapshots.save(any(AccountSnapshot.class)))
        .thenReturn(Completable.error(new IllegalStateException("redis down")));

    // Act
    var result = service.apply(event(true));

    // Assert
    result.test().assertError(IllegalStateException.class);
  }

  @Test
  void primaryChangeInvalidatesPreviousAndStoresNewSnapshot() {
    // Arrange
    UUID previous = UUID.randomUUID();
    when(snapshots.deleteByAccountId(previous)).thenReturn(Completable.complete());
    when(snapshots.save(any(AccountSnapshot.class))).thenReturn(Completable.complete());

    // Act
    var result = service.apply(primaryChanged(true, previous));

    // Assert
    result.test().assertComplete();
    verify(snapshots).deleteByAccountId(previous);
    var captor = ArgumentCaptor.forClass(AccountSnapshot.class);
    verify(snapshots).save(captor.capture());
    assertEquals(true, captor.getValue().primaryAccount());
  }

  @Test
  void primaryChangeClearsCurrentSnapshotWhenFlagIsFalse() {
    // Arrange
    when(snapshots.deleteByAccountId(any(UUID.class))).thenReturn(Completable.complete());

    // Act
    var result = service.apply(primaryChanged(false, null));

    // Assert
    result.test().assertComplete();
    verify(snapshots).deleteByAccountId(any(UUID.class));
    verify(snapshots, never()).save(any());
  }

  private AccountOpenedEvent event(boolean primary) {
    return new AccountOpenedEvent(
        UUID.randomUUID(),
        UUID.randomUUID(),
        List.of(),
        "CHECKING",
        "PEN",
        new BigDecimal("500.00"),
        primary,
        Instant.now(),
        "correlation-1");
  }

  private AccountPrimaryChangedEvent primaryChanged(boolean primary, UUID previous) {
    return new AccountPrimaryChangedEvent(
        UUID.randomUUID(),
        UUID.randomUUID(),
        List.of(),
        "CHECKING",
        "PEN",
        new BigDecimal("500.00"),
        primary,
        previous,
        Instant.now(),
        "correlation-2");
  }
}
