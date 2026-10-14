package org.roam.rental.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** All money is EUR with 2 decimals. Use BigDecimal end to end; never double for stored amounts. */
public final class Money {

    private Money() {}

    public static BigDecimal eur(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }

    /** The database stores whole cents: 32558 -> 325.58. */
    public static BigDecimal cents(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }
}
