package org.roam.rental.proxy;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

/**
 * Calls a service from inside the gateway, as the signed-in user. Used by GET /api/me (customer service) and
 * GET /api/staff/me (pricing service, for the branches).
 *
 * <p>If the service answers with an error such as {@code {"error": {"code": "not_found", ...}}}, the same
 * status, code and message are thrown as an ApiException, so the browser sees the service's own error.
 */
@Component
public class ServiceClient {

    private final RouteTable routes;
    private final HttpClient http;
    private final JsonMapper json = JsonMapper.builder().build();

    public ServiceClient(RouteTable routes, HttpClient http) {
        this.routes = routes;
        this.http = http;
    }

    /**
     * GET {@code path} from {@code service} and read the JSON answer as {@code type},
     * e.g. get("pricing", "/api/locations", user, Location[].class).
     */
    public <T> T get(String service, String path, SessionUser user, Class<T> type) {
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .uri(URI.create(routes.baseUrl(service) + path))
                .timeout(Duration.ofSeconds(10))
                .GET();

        // add X-User-Id and X-Role into http header
        Identity.addHeaders(request, user);

        // proxy request
        HttpResponse<byte[]> answer;
        try {
            answer = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException | InterruptedException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "service_unavailable",
                    "The " + service + " service is not responding. Try again in a minute.");
        }

        if (answer.statusCode() >= 400) {
            throw errorFrom(answer);
        }
        return json.readValue(answer.body(), type);
    }

    private ApiException errorFrom(HttpResponse<byte[]> answer) {
        HttpStatus status = HttpStatus.valueOf(answer.statusCode());
        try {
            ErrorBody body = json.readValue(answer.body(), ErrorBody.class);
            if (body.error() != null) {
                return new ApiException(status, body.error().code(), body.error().message(), body.error().fields(), null);
            }
        } catch (RuntimeException notJson) {
            // the body was not our error shape: use a plain error below
        }
        return new ApiException(status, "remote_error", status.getReasonPhrase());
    }

    /** The error shape every service uses: {"error": {"code", "message", "fields"}}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ErrorBody(ErrorDetail error) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ErrorDetail(String code, String message, Map<String, String> fields) {}
}
