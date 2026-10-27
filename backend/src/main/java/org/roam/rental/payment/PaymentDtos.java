package org.roam.rental.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** The JSON shapes for payments. */
public final class PaymentDtos {

    private PaymentDtos() {}

    /** A booking's card history. held is what is still blocked on the card, charged what was taken. */
    public record Ledger(String ref, List<Entry> entries, BigDecimal held, BigDecimal charged) {}

    /** One line of the history, e.g. "Card hold · €300.00". */
    public record Entry(PaymentKind kind, String label, BigDecimal amount, LocalDateTime at) {}
}
