package org.example.Fitness.services;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class PrometheusHttpServer {

    private final HttpServer server;
    private final PrometheusMeterRegistry registry;

    public PrometheusHttpServer(
            PrometheusMeterRegistry registry,
            int port
    ) throws IOException {

        this.registry = registry;

        server = HttpServer.create(
                new InetSocketAddress("0.0.0.0", port),
                0
        );

        server.createContext("/metrics", this::handleMetrics);
    }

    private void handleMetrics(HttpExchange exchange)
            throws IOException {

        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(405, -1);
            exchange.close();
            return;
        }

        String response = registry.scrape();
        byte[] responseBytes =
                response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "text/plain; version=0.0.4; charset=utf-8"
        );

        exchange.sendResponseHeaders(200, responseBytes.length);

        try (var output = exchange.getResponseBody()) {
            output.write(responseBytes);
        }
    }

    public void start() {
        server.start();

        System.out.println(
                "Prometheus metrics available at http://localhost:"
                        + server.getAddress().getPort() + "/metrics"
        );
    }

    public void stop() {
        server.stop(0);
    }
}
