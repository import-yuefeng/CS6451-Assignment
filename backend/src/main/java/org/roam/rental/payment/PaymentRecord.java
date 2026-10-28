package org.roam.rental.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One row of {@code payments}. Rows are only ever added, so the list is the card's history for a booking.
 * {@code providerRef} is the card provider's id for the transaction (needed to release a hold later).
 */
public record PaymentRecord(String bookingRef, PaymentKind kind, BigDecimal amount, String providerRef, LocalDateTime at) {}
