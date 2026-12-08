package org.roam.rental.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The one way into the shared Cloudflare D1 database. This service only sends statements
 * about the vehicles table.
 */
@Component
public class D1Client {

    private final RestClient http;

    public D1Client(@Value("${db.url}") String url, @Value("${db.secret}") String secret) {
        this.http = RestClient.builder()
                .baseUrl(url)
                .defaultHeader("Authorization", "Bearer " + secret)
                .build();
    }

    public List<Row> query(String sql, Object... params) {
        List<String> values = new ArrayList<>();
        for (Object param : params) {
            values.add(param == null ? null : String.valueOf(param));
        }
        Response response = send(new Request(sql, values));
        if (response == null || !response.success()) {
            throw new IllegalStateException("D1 query failed: " + (response == null ? "no response" : response.errors()));
        }
        List<Row> rows = new ArrayList<>();
        for (Map<String, Object> row : response.result().get(0).results()) {
            rows.add(new Row(row));
        }
        return rows;
    }

    public Row queryOne(String sql, Object... params) {
        List<Row> rows = query(sql, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Response send(Request request) {
        long waitMillis = 250;
        for (int attempt = 1; ; attempt++) {
            try {
                return http.post()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(Response.class);
            } catch (RestClientResponseException e) {
                boolean temporary = e.getStatusCode().value() == 429 || e.getStatusCode().is5xxServerError();
                if (!temporary || attempt == 4) {
                    throw new IllegalStateException("D1 query failed: " + e.getResponseBodyAsString(), e);
                }
            }
            try {
                Thread.sleep(waitMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting to retry a D1 query", e);
            }
            waitMillis *= 2;
        }
    }

    record Request(String sql, List<String> params) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(boolean success, List<Object> errors, List<Result> result) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Result(List<Map<String, Object>> results) {}
}
