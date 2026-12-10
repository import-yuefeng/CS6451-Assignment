package org.roam.rental.testing;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

/**
 * A stand-in microservice for tests: a real, tiny HTTP server (built into Java) on a free port.
 * It remembers the last request it got and answers with whatever the test set in {@code status} and {@code answer}.
 */
public class FakeService implements HttpHandler {

    private final HttpServer server;

    // What to answer
    public int status = 200;
    public String answer = "{}";
    public String contentType = "application/json";

    // The last request received
    public int calls;
    public String method;
    public String path;
    public String query;
    public Headers headers;
    public String body;

    public FakeService() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);   // port 0: any free port
        server.createContext("/", this);
        server.start();
    }

    public String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        calls++;
        method = exchange.getRequestMethod();
        path = exchange.getRequestURI().getPath();
        query = exchange.getRequestURI().getRawQuery();
        headers = exchange.getRequestHeaders();
        body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

        byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        if (bytes.length == 0) {
            exchange.sendResponseHeaders(status, -1);   // -1 means: no body
        } else {
            exchange.sendResponseHeaders(status, bytes.length);
            OutputStream out = exchange.getResponseBody();
            out.write(bytes);
            out.close();
        }
        exchange.close();
    }
}
