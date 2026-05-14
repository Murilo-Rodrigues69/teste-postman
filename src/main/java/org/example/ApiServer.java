package org.example;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class ApiServer {
    private static final String APPLICATION_JSON = "application/json; charset=utf-8";

    private final HttpServer server;
    private final ObjectMapper objectMapper;
    private final Instant startedAt;
    private final List<Product> products;
    private final List<UserResponse> users = new CopyOnWriteArrayList<>();
    private final AtomicInteger userIdSequence = new AtomicInteger(1);

    public ApiServer(int port) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.setExecutor(Executors.newCachedThreadPool());
        this.objectMapper = new ObjectMapper().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.startedAt = Instant.now();
        this.products = seedProducts();
        registerRoutes();
    }

    public void start() {
        server.start();
    }

    public void stop(int delaySeconds) {
        server.stop(delaySeconds);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    private void registerRoutes() {
        server.createContext("/calculadora/divisao", exchange -> handle(exchange, this::handleDivision));
        server.createContext("/calculadora/multiplicacao", exchange -> handle(exchange, this::handleMultiplication));
        server.createContext("/usuarios", exchange -> handle(exchange, this::handleUsers));
        server.createContext("/produtos", exchange -> handle(exchange, this::handleProducts));
        server.createContext("/status", exchange -> handle(exchange, this::handleStatus));
    }

    private void handle(HttpExchange exchange, ExchangeHandler handler) throws IOException {
        try {
            handler.handle(exchange);
        } catch (BadRequestException e) {
            writeJson(exchange, 400, Map.of("erro", e.getMessage()));
        } catch (MethodNotAllowedException e) {
            exchange.getResponseHeaders().set("Allow", String.join(", ", e.allowedMethods()));
            writeJson(exchange, 405, Map.of("erro", e.getMessage()));
        } catch (Exception e) {
            writeJson(exchange, 500, Map.of("erro", "Erro interno no servidor."));
        } finally {
            exchange.close();
        }
    }

    private void handleDivision(HttpExchange exchange) throws IOException {
        ensureMethod(exchange, "POST");
        OperationRequest request = readJson(exchange, OperationRequest.class);
        validateOperationRequest(request);

        if (request.valor2() == 0.0d) {
            throw new BadRequestException("Divisao por zero nao e permitida.");
        }

        double result = request.valor1() / request.valor2();
        writeJson(exchange, 200, Map.of(
                "operacao", "divisao",
                "resultado", result,
                "mensagem", "Operacao realizada com sucesso."
        ));
    }

    private void handleMultiplication(HttpExchange exchange) throws IOException {
        ensureMethod(exchange, "POST");
        OperationRequest request = readJson(exchange, OperationRequest.class);
        validateOperationRequest(request);

        double result = request.valor1() * request.valor2();
        writeJson(exchange, 200, Map.of(
                "operacao", "multiplicacao",
                "resultado", result,
                "mensagem", "Operacao realizada com sucesso."
        ));
    }

    private void handleUsers(HttpExchange exchange) throws IOException {
        Map<String, List<String>> query = parseQuery(exchange.getRequestURI());
        if (!query.isEmpty()) {
            String unsupported = query.keySet().iterator().next();
            throw new BadRequestException("Parametro '" + unsupported + "' nao e suportado para /usuarios.");
        }

        switch (exchange.getRequestMethod()) {
            case "GET" -> writeJson(exchange, 200, Map.of(
                    "total", users.size(),
                    "usuarios", users
            ));
            case "POST" -> {
                UserRequest request = readJson(exchange, UserRequest.class);
                validateUserRequest(request);

                UserResponse created = new UserResponse(
                        userIdSequence.getAndIncrement(),
                        request.nome().trim(),
                        request.email().trim(),
                        request.idade()
                );
                users.add(created);

                writeJson(exchange, 201, Map.of(
                        "mensagem", "Usuario criado com sucesso.",
                        "usuario", created
                ));
            }
            case "DELETE" -> throw new MethodNotAllowedException(
                    "Metodo DELETE nao suportado para /usuarios.",
                    List.of("GET", "POST")
            );
            default -> throw new MethodNotAllowedException(
                    "Metodo " + exchange.getRequestMethod() + " nao suportado para /usuarios.",
                    List.of("GET", "POST")
            );
        }
    }

    private void handleProducts(HttpExchange exchange) throws IOException {
        ensureMethod(exchange, "GET");
        Map<String, List<String>> query = parseQuery(exchange.getRequestURI());

        for (String key : query.keySet()) {
            if (!Objects.equals(key, "categoria")) {
                throw new BadRequestException("Parametro '" + key + "' nao e suportado para /produtos.");
            }
        }

        String category = query.getOrDefault("categoria", List.of()).stream().findFirst().orElse(null);
        List<Product> result = products;
        if (category != null && !category.isBlank()) {
            result = products.stream()
                    .filter(product -> product.categoria().equalsIgnoreCase(category))
                    .toList();
        }

        writeJson(exchange, 200, Map.of(
                "total", result.size(),
                "produtos", result
        ));
    }

    private void handleStatus(HttpExchange exchange) throws IOException {
        ensureMethod(exchange, "GET");
        writeJson(exchange, 200, Map.of(
                "status", "ok",
                "timestamp", Instant.now().toString(),
                "uptime_ms", Duration.between(startedAt, Instant.now()).toMillis()
        ));
    }

    private void ensureMethod(HttpExchange exchange, String expectedMethod) {
        if (!expectedMethod.equals(exchange.getRequestMethod())) {
            throw new MethodNotAllowedException(
                    "Metodo " + exchange.getRequestMethod() + " nao suportado para " + exchange.getRequestURI().getPath() + ".",
                    List.of(expectedMethod)
            );
        }
    }

    private void validateOperationRequest(OperationRequest request) {
        if (request == null || request.valor1() == null || request.valor2() == null) {
            throw new BadRequestException("Os campos valor1 e valor2 sao obrigatorios.");
        }
    }

    private void validateUserRequest(UserRequest request) {
        if (request == null) {
            throw new BadRequestException("Corpo JSON obrigatorio.");
        }
        if (request.nome() == null || request.nome().isBlank()) {
            throw new BadRequestException("O campo nome e obrigatorio.");
        }
        if (request.email() == null || request.email().isBlank()) {
            throw new BadRequestException("O campo email e obrigatorio.");
        }
        if (!request.email().contains("@")) {
            throw new BadRequestException("O campo email deve conter um endereco valido.");
        }
        if (request.idade() == null || request.idade() <= 0) {
            throw new BadRequestException("O campo idade deve ser maior que zero.");
        }
    }

    private <T> T readJson(HttpExchange exchange, Class<T> type) throws IOException {
        try (InputStream body = exchange.getRequestBody()) {
            byte[] content = body.readAllBytes();
            if (content.length == 0) {
                throw new BadRequestException("Corpo JSON obrigatorio.");
            }
            try {
                return objectMapper.readValue(content, type);
            } catch (JsonProcessingException e) {
                throw new BadRequestException("JSON invalido no corpo da requisicao.");
            }
        }
    }

    private void writeJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] payload = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", APPLICATION_JSON);
        exchange.sendResponseHeaders(statusCode, payload.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(payload);
        }
    }

    private Map<String, List<String>> parseQuery(URI uri) {
        String rawQuery = uri.getRawQuery();
        Map<String, List<String>> values = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return values;
        }

        Arrays.stream(rawQuery.split("&"))
                .filter(part -> !part.isBlank())
                .forEach(part -> {
                    String[] tokens = part.split("=", 2);
                    String key = decode(tokens[0]);
                    String value = tokens.length > 1 ? decode(tokens[1]) : "";
                    values.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
                });

        return values;
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private List<Product> seedProducts() {
        return List.of(
                new Product(1, "Camiseta basica", "vestuario", 49.90),
                new Product(2, "Calca jeans", "vestuario", 129.90),
                new Product(3, "Fone bluetooth", "eletronicos", 199.90),
                new Product(4, "Livro de testes de software", "livros", 79.90)
        );
    }

    @FunctionalInterface
    private interface ExchangeHandler {
        void handle(HttpExchange exchange) throws IOException;
    }

    public record OperationRequest(Double valor1, Double valor2) {
    }

    public record UserRequest(String nome, String email, Integer idade) {
    }

    public record UserResponse(int id, String nome, String email, int idade) {
    }

    public record Product(int id, String nome, String categoria, double preco) {
    }

    private static class BadRequestException extends RuntimeException {
        private BadRequestException(String message) {
            super(message);
        }
    }

    private static class MethodNotAllowedException extends RuntimeException {
        private final List<String> allowedMethods;

        private MethodNotAllowedException(String message, List<String> allowedMethods) {
            super(message);
            this.allowedMethods = allowedMethods;
        }

        public List<String> allowedMethods() {
            return allowedMethods;
        }
    }
}
