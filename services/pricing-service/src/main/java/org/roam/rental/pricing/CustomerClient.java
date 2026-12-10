package org.roam.rental.pricing;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;

import org.roam.rental.auth.Auth;
import org.roam.rental.auth.SessionUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

/**
 * Asks the customer service (8081) for the two facts pricing needs: loyalty tier and date of birth.
 * In the monolith PricingService read them straight from AccountRepository (the {@code users} table);
 * as a microservice it calls {@code GET /api/customers/{id}} instead (rule 2 in services/README.md).
 *
 * <p>The call is made as the same user (X-User-Id / X-Role), so the customer service lets a customer read their
 * own record. If the customer service is down or says no, {@link #find} returns null and the quote falls back to
 * the signed-out price (Blue, age 30) instead of failing.
 */
@Component
public class CustomerClient {

    /** The part of the customer service's answer that pricing uses; other fields are ignored. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CustomerFacts(LoyaltyTier tier, LocalDate dateOfBirth) {}

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2))
            .build();
    private final JsonMapper json = JsonMapper.builder().build();

    public CustomerClient(@Value("${services.customer-url}") String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /** Tier and date of birth of {@code user}, or null when the customer service cannot tell us. */
    public CustomerFacts find(SessionUser user) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/customers/" + user.id()))
                .timeout(Duration.ofSeconds(5))
                .header(Auth.USER_HEADER, user.id())
                .header(Auth.ROLE_HEADER, user.role().json())
                .GET()
                .build();
        try {
            HttpResponse<byte[]> answer = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (answer.statusCode() != 200) {
                return null;
            }
            return json.readValue(answer.body(), CustomerFacts.class);
        } catch (IOException | InterruptedException | RuntimeException e) {
            return null;   // not reachable, too slow, or an answer we cannot read
        }
    }
}
