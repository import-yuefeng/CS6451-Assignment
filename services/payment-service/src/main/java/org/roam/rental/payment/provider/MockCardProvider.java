package org.roam.rental.payment.provider;

import java.util.HashMap;
import java.util.Map;

/**
 * Pretends to be an outside card company's SDK (the "Adaptee" in the Adapter pattern).
 *
 * <p>Its API is not like ours on purpose, the way a real provider's would not be:
 * amounts are whole cents, results are status codes ("00" = approved), and holds are called
 * "authorisations" that you "void". We are not allowed to change this class, only to adapt it.
 *
 * <p>Test cards: a token containing "declined" is always refused, and nothing over €10,000 is approved.
 */
public class MockCardProvider {

    /** The provider's answer: a status code, its own transaction id, and a text. */
    public record ProviderResult(String code, String transactionId, String text) {}

    private static final long LIMIT_CENTS = 1_000_000;
    private final Map<String, Long> openAuthorisations = new HashMap<>();
    private int nextId = 1;

    public synchronized ProviderResult authorise(String token, long cents) {
        if (refused(token, cents)) {
            return new ProviderResult("05", null, "Do not honour");
        }
        String id = "AUTH-" + nextId++;
        openAuthorisations.put(id, cents);
        return new ProviderResult("00", id, "Authorised");
    }

    public synchronized ProviderResult sale(String token, long cents) {
        if (refused(token, cents)) {
            return new ProviderResult("05", null, "Do not honour");
        }
        return new ProviderResult("00", "SALE-" + nextId++, "Captured");
    }

    public synchronized ProviderResult voidAuthorisation(String authorisationId) {
        if (openAuthorisations.remove(authorisationId) == null) {
            return new ProviderResult("12", null, "Invalid transaction");
        }
        return new ProviderResult("00", authorisationId, "Voided");
    }

    private static boolean refused(String token, long cents) {
        return token == null || token.isBlank() || token.contains("declined") || cents <= 0 || cents > LIMIT_CENTS;
    }
}
