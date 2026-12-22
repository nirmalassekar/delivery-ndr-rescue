
package com.nirmala.deliveryndrrescue;

import com.nirmala.deliveryndrrescue.tms.TmsNdrClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TmsNdrClientRetryTest {

    @Test
    void shouldRetryAfterServerError() throws Exception {

        AtomicInteger requests = new AtomicInteger();

        HttpServer server = HttpServer.create(
                new InetSocketAddress("localhost", 0), 0);

        server.createContext("/v1/shipments/test", exchange -> {

            int count = requests.incrementAndGet();

            int status = count == 1 ? 500 : 200;

            byte[] response = "{\"status\":\"success\"}"
                    .getBytes();

            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });

        server.start();

        try {
            String url = "http://localhost:"
                    + server.getAddress().getPort();

            TmsNdrClient client = new TmsNdrClient(
                    new ObjectMapper(), url, "test-key");

            client.getShipmentDetails("test");

            assertEquals(2, requests.get());

        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldRetryAfterRateLimitError() throws Exception {

        AtomicInteger requests = new AtomicInteger();

        HttpServer server = HttpServer.create(
                new InetSocketAddress("localhost", 0), 0);

        server.createContext("/v1/shipments/test", exchange -> {

            int count = requests.incrementAndGet();

            if (count == 1) {
                exchange.getResponseHeaders()
                        .add("Retry-After", "1");

                exchange.sendResponseHeaders(429, -1);
            } else {
                byte[] response = "{\"status\":\"success\"}"
                        .getBytes();

                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }

            exchange.close();
        });

        server.start();

        try {
            String url = "http://localhost:"
                    + server.getAddress().getPort();

            TmsNdrClient client = new TmsNdrClient(
                    new ObjectMapper(), url, "test-key");

            client.getShipmentDetails("test");

            assertEquals(2, requests.get());

        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldRetryAfterTimeout() throws Exception {

        AtomicInteger requests = new AtomicInteger();

        HttpServer server = HttpServer.create(
                new InetSocketAddress("localhost", 0), 0);

        server.createContext("/v1/shipments/test", exchange -> {

            int count = requests.incrementAndGet();

            if (count == 1) {
                try {
                    Thread.sleep(1200);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }

            try {
                byte[] response = "{\"status\":\"success\"}"
                        .getBytes();

                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            } catch (IOException ignored) {
                // Client may close the connection after timeout.
            } finally {
                exchange.close();
            }
        });

        server.start();

        try {
            String url = "http://localhost:"
                    + server.getAddress().getPort();

            TmsNdrClient client = new TmsNdrClient(
                    new ObjectMapper(),
                    url,
                    "test-key",
                    Duration.ofMillis(500)
            );

            client.getShipmentDetails("test");

            assertEquals(2, requests.get());

        } finally {
            server.stop(0);
        }
    }
}
