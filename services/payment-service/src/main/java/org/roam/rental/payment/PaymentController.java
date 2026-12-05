package org.roam.rental.payment;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * The payment service's REST API. In the monolith BookingService called PaymentService directly; now the booking
 * service calls these endpoints over HTTP. A declined card is 409 payment_declined, a blocked charge is 409
 * payment_blocked (same error body as the rest of the API).
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService payments;
    private final PaymentRepository records;

    public PaymentController(PaymentService payments, PaymentRepository records) {
        this.payments = payments;
        this.records = records;
    }

    /** Reserve: put the €300 hold on the card. */
    @PostMapping("/{ref}/hold")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hold(@PathVariable String ref) {
        payments.hold(ref);
    }

    /** Cancel: give the €300 back (does nothing if there is no open hold). */
    @PostMapping("/{ref}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable String ref) {
        payments.release(ref);
    }

    /** Close: charge the extras (if any), then release the hold. */
    @PostMapping("/{ref}/settle")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void settle(@PathVariable String ref, @Valid @RequestBody SettleRequest body) {
        payments.settle(ref, body.charge());
    }

    /** Every hold, charge and release for a booking, oldest first. */
    @GetMapping("/{ref}")
    public List<PaymentRecord> history(@PathVariable String ref) {
        return records.findByBooking(ref);
    }

    public record SettleRequest(@NotNull @PositiveOrZero BigDecimal charge) {}
}
