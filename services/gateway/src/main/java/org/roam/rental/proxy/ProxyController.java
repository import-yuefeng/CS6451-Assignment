package org.roam.rental.proxy;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import org.roam.rental.auth.Auth;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.common.ApiException;
import org.roam.rental.proxy.RouteTable.Route;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The gateway's routing. Every /api/* request that the gateway does not answer itself (sign-in) is sent on to the
 * microservice that owns it ({@link RouteTable}), and the service's answer is sent back to the browser unchanged.
 *
 * <p>The request to the service is built from scratch. It gets the same method, path, query string and body, a few
 * safe headers copied from the browser, and X-User-Id / X-Role from the session. Nothing else is copied: not the
 * session cookie, and not an X-Role header the browser might send itself to pretend to be a manager.
 */
@RestController
public class ProxyController {

    private static final Logger log = LoggerFactory.getLogger(ProxyController.class);

    // just forward these request header
    private static final String[] REQUEST_HEADERS = {"Content-Type", "Accept", "Accept-Language"};

    // just forward these response header
    private static final String[] RESPONSE_HEADERS = {"Content-Type", "Content-Disposition", "Location", "Cache-Control"};

    private final RouteTable routes;
    private final HttpClient http;

    public ProxyController(RouteTable routes, HttpClient http) {
        this.routes = routes;
        this.http = http;
    }

    // More specific mappings (POST /api/auth/login, GET /api/me, ...) win over this one, so sign-in stays in AuthController.
    @RequestMapping("/api/**")
    public ResponseEntity<byte[]> forward(HttpServletRequest request) throws IOException, InterruptedException {
        // find service
        String path = request.getRequestURI();
        Route route = routes.find(path);
        if (route == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "not_found", "No such endpoint");
        }
        String url = route.baseUrl() + path;
        if (request.getQueryString() != null) {
            url = url + "?" + request.getQueryString();
        }

        // build the request
        byte[] body = request.getInputStream().readAllBytes();
        HttpRequest.Builder outgoing = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10));
        if (body.length > 0) {
            outgoing.method(request.getMethod(), HttpRequest.BodyPublishers.ofByteArray(body));
        } else {
            outgoing.method(request.getMethod(), HttpRequest.BodyPublishers.noBody());
        }
        for (String name : REQUEST_HEADERS) {
            String value = request.getHeader(name);
            if (value != null) {
                outgoing.header(name, value);
            }
        }

        // add user info
        SessionUser user = Auth.currentUser(request);
        Identity.addHeaders(outgoing, user);

        // Send the request and wait for the answer
        long started = System.currentTimeMillis();
        HttpResponse<byte[]> answer;
        try {
            answer = http.send(outgoing.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            // connection refused or timed out: the service is not running or too slow
            log.warn("{} {} -> {} unreachable: {}", request.getMethod(), path, route.service(), e.toString());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "service_unavailable",
                    "The " + route.service() + " service is not responding. Try again in a minute.");
        }
        log.info("{} {} -> {} {} ({} ms)", request.getMethod(), path, route.service(), answer.statusCode(),
                System.currentTimeMillis() - started);

        // get the response and forward it to the user
        HttpHeaders headers = new HttpHeaders();
        for (String name : RESPONSE_HEADERS) {
            List<String> values = answer.headers().allValues(name);
            for (String value : values) {
                headers.add(name, value);
            }
        }
        return ResponseEntity.status(answer.statusCode()).headers(headers).body(answer.body());
    }
}
