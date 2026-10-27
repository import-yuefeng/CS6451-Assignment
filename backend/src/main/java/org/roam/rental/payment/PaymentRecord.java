package org.roam.rental.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One row of {@code payments}. Rows are only ever added, so the list is the card's history for a booking. */
public record PaymentRecord(String bookingRef, PaymentKind kind, BigDecimal amount, LocalDateTime at) {}
