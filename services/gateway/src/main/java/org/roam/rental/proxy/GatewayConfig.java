package org.roam.rental.proxy;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayConfig {

    /**
     * The HTTP client the gateway uses to call the services: Java's own java.net.http.HttpClient.
     * One client is shared by all requests. It gives up after 2 seconds when a service cannot be reached.
     */
    @Bean
    HttpClient httpClient() {
        return newHttpClient();
    }

    public static HttpClient newHttpClient() {
        return HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }
}
