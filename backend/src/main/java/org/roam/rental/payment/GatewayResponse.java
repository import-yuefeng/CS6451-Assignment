package org.roam.rental.payment;

/** What the payment gateway answered: approved or not, the provider's reference, and a readable message. */
public record GatewayResponse(boolean approved, String reference, String message) {

    public static GatewayResponse approved(String reference) {
        return new GatewayResponse(true, reference, "Approved");
    }

    public static GatewayResponse declined(String message) {
        return new GatewayResponse(false, null, message);
    }
}
