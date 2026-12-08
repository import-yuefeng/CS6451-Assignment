package org.roam.rental.booking;

import java.math.BigDecimal;

import org.springframework.web.client.RestClient;

/** Calls the payment service (8082) over REST. In the monolith BookingService called PaymentService directly. */
public class PaymentClient {

    private final RestClient http;

    public PaymentClient(RestClient http) {
        this.http = http;
    }

    /** POST /api/payments/{ref}/hold: the €300 hold. 409 payment_declined if the card is declined. */
    public void hold(String ref) {
        http.post().uri("/api/payments/{ref}/hold", ref).retrieve().toBodilessEntity();
    }

    /** POST /api/payments/{ref}/release: give the hold back. */
    public void release(String ref) {
        http.post().uri("/api/payments/{ref}/release", ref).retrieve().toBodilessEntity();
    }

    /** POST /api/payments/{ref}/settle: charge the extras, then release the hold. */
    public void settle(String ref, BigDecimal charge) {
        http.post().uri("/api/payments/{ref}/settle", ref).body(new SettleRequest(charge)).retrieve().toBodilessEntity();
    }

    record SettleRequest(BigDecimal charge) {}
}
