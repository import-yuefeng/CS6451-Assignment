package org.roam.rental.booking;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import org.roam.rental.auth.Auth;
import org.roam.rental.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

/**
 * The REST clients for the other three services. Every call:
 * <ul>
 *   <li>passes on the gateway's X-User-Id and X-Role headers (rule 3 in services/README.md);</li>
 *   <li>turns an error answer {"error": {code, message}} back into our ApiException with the same status, so the
 *       customer sees the same error as in the monolith (e.g. 409 payment_declined);</li>
 *   <li>gives up after 2 s (connect) / 5 s (read);</li>
 *   <li>writes and reads JSON with this service's own settings (WebConfig: dates as 2026-10-16T10:00), the format
 *       the other services expect.</li>
 * </ul>
 */
@Configuration
public class RemoteConfig {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Bean
    CustomerClient customerClient(@Value("${services.customer-url}") String url, JsonMapper json) {
        return new CustomerClient(restClient(RestClient.builder(), url, json).build());
    }

    @Bean
    PricingClient pricingClient(@Value("${services.pricing-url}") String url, JsonMapper json) {
        return new PricingClient(restClient(RestClient.builder(), url, json).build());
    }

    @Bean
    PaymentClient paymentClient(@Value("${services.payment-url}") String url, JsonMapper json) {
        return new PaymentClient(restClient(RestClient.builder(), url, json).build());
    }

    static RestClient.Builder restClient(RestClient.Builder builder, String baseUrl, JsonMapper json) {
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(2));
        timeouts.setReadTimeout(Duration.ofSeconds(5));
        return builder.baseUrl(baseUrl).requestFactory(timeouts)
                .configureMessageConverters(converters -> converters.withJsonConverter(new JacksonJsonHttpMessageConverter(json)))
                .requestInterceptor((request, body, execution) -> {
                    forwardGatewayHeaders(request);
                    return execution.execute(request, body);
                })
                .defaultStatusHandler(HttpStatusCode::isError, RemoteConfig::throwApiException);
    }

    private static void forwardGatewayHeaders(HttpRequest outgoing) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            for (String header : new String[] {Auth.USER_HEADER, Auth.ROLE_HEADER}) {
                String value = attributes.getRequest().getHeader(header);
                if (value != null) {
                    outgoing.getHeaders().set(header, value);
                }
            }
        }
    }

    private static void throwApiException(HttpRequest request, ClientHttpResponse response) throws IOException {
        HttpStatus status = HttpStatus.valueOf(response.getStatusCode().value());
        ErrorBody body;
        try {
            body = JSON.readValue(response.getBody(), ErrorBody.class);
        } catch (RuntimeException notOurErrorShape) {
            body = null;
        }
        if (body == null || body.error() == null) {
            throw new ApiException(status, "remote_error", status.getReasonPhrase());
        }
        throw new ApiException(status, body.error().code(), body.error().message(), body.error().fields(), null);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ErrorBody(Error error) {

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Error(String code, String message, Map<String, String> fields) {}
    }
}
