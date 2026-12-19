package ma.uca.code212.integration;

import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.io.IOException;
import java.util.Map;

public class BuildResultHttpProvider implements AutoCloseable {

    private final HttpServer server;

    public BuildResultHttpProvider() throws IOException {

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        ObjectMapper mapper = new ObjectMapper();

        server.createContext("/build-results/1", exchange -> {

            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }

            Map<String, Object> result = Map.of(
                    "commit", "a".repeat(40),
                    "buildNumber", 1,
                    "passed", true
            );

            byte[] response = mapper.writeValueAsBytes(result);

            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "application/json"
            );

            exchange.sendResponseHeaders(200, response.length);

            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });

        server.start();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}