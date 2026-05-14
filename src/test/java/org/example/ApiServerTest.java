package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiServerTest {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static ApiServer apiServer;
    private static HttpClient httpClient;
    private static String baseUrl;

    @BeforeAll
    static void setUp() throws IOException {
        apiServer = new ApiServer(0);
        apiServer.start();
        httpClient = HttpClient.newHttpClient();
        baseUrl = "http://localhost:" + apiServer.getPort();
    }

    @AfterAll
    static void tearDown() {
        apiServer.stop(0);
    }

    @Test
    void parte1TesteFuncionalCalculadora() throws Exception {
        TestResponse divisaoValida = sendJson("POST", "/calculadora/divisao", """
                {
                  "valor1": 10,
                  "valor2": 2
                }
                """);
        TestResponse divisaoPorZero = sendJson("POST", "/calculadora/divisao", """
                {
                  "valor1": 10,
                  "valor2": 0
                }
                """);
        TestResponse multiplicacao = sendJson("POST", "/calculadora/multiplicacao", """
                {
                  "valor1": 6,
                  "valor2": 7
                }
                """);

        assertEquals(200, divisaoValida.statusCode());
        assertEquals(5.0d, divisaoValida.body().get("resultado").asDouble());
        assertEquals("Operacao realizada com sucesso.", divisaoValida.body().get("mensagem").asText());

        assertEquals(400, divisaoPorZero.statusCode());
        assertEquals("Divisao por zero nao e permitida.", divisaoPorZero.body().get("erro").asText());

        assertEquals(200, multiplicacao.statusCode());
        assertEquals(42.0d, multiplicacao.body().get("resultado").asDouble());

        printEvidence("Parte 1 - divisao valida", divisaoValida);
        printEvidence("Parte 1 - divisao por zero", divisaoPorZero);
        printEvidence("Parte 1 - multiplicacao", multiplicacao);
    }

    @Test
    void parte2TesteExploratorioUsuarios() throws Exception {
        String validUserJson = """
                {
                  "nome": "Maria Silva",
                  "email": "maria.silva@example.com",
                  "idade": 29
                }
                """;

        TestResponse parametroInvalido = sendJson("POST", "/usuarios?perfil=admin", validUserJson);
        TestResponse metodoDelete = sendWithoutBody("DELETE", "/usuarios");

        assertEquals(400, parametroInvalido.statusCode());
        assertEquals("Parametro 'perfil' nao e suportado para /usuarios.", parametroInvalido.body().get("erro").asText());

        assertEquals(405, metodoDelete.statusCode());
        assertEquals("Metodo DELETE nao suportado para /usuarios.", metodoDelete.body().get("erro").asText());
        assertEquals("GET, POST", metodoDelete.headers().get("allow").getFirst());

        printEvidence("Parte 2 - parametro invalido em /usuarios", parametroInvalido);
        printEvidence("Parte 2 - metodo DELETE em /usuarios", metodoDelete);
    }

    @Test
    void parte3TesteRegressaoProdutos() throws Exception {
        TestResponse produtosVestuario = sendWithoutBody("GET", "/produtos?categoria=vestuario");
        TestResponse todosProdutos = sendWithoutBody("GET", "/produtos");
        TestResponse calculadoraAindaFunciona = sendJson("POST", "/calculadora/multiplicacao", """
                {
                  "valor1": 3,
                  "valor2": 5
                }
                """);
        TestResponse statusAindaFunciona = sendWithoutBody("GET", "/status");

        assertEquals(200, produtosVestuario.statusCode());
        assertEquals(2, produtosVestuario.body().get("total").asInt());
        assertEquals("vestuario", produtosVestuario.body().get("produtos").get(0).get("categoria").asText());

        assertEquals(200, todosProdutos.statusCode());
        assertEquals(4, todosProdutos.body().get("total").asInt());

        assertEquals(200, calculadoraAindaFunciona.statusCode());
        assertEquals(15.0d, calculadoraAindaFunciona.body().get("resultado").asDouble());

        assertEquals(200, statusAindaFunciona.statusCode());
        assertEquals("ok", statusAindaFunciona.body().get("status").asText());

        printEvidence("Parte 3 - GET /produtos?categoria=vestuario", produtosVestuario);
        printEvidence("Parte 3 - GET /produtos", todosProdutos);
        printEvidence("Parte 3 - regressao calculadora", calculadoraAindaFunciona);
        printEvidence("Parte 3 - regressao status", statusAindaFunciona);
    }

    @Test
    void parte4TesteNaoFuncionalStatus() throws Exception {
        int repetitions = 10;
        long min = Long.MAX_VALUE;
        long max = Long.MIN_VALUE;
        long total = 0;

        for (int i = 0; i < repetitions; i++) {
            TestResponse response = sendWithoutBody("GET", "/status");
            long currentDuration = response.durationMs();

            assertEquals(200, response.statusCode());
            assertEquals("ok", response.body().get("status").asText());
            assertNotNull(response.body().get("timestamp").asText());
            assertTrue(currentDuration < 1000, "Tempo de resposta acima do limite local esperado.");

            min = Math.min(min, currentDuration);
            max = Math.max(max, currentDuration);
            total += currentDuration;

            printEvidence("Parte 4 - GET /status tentativa " + (i + 1), response);
            Thread.sleep(10);
        }

        double average = (double) total / repetitions;

        assertFalse(min == Long.MAX_VALUE);
        assertFalse(max == Long.MIN_VALUE);

        System.out.printf("Parte 4 - resumo tempos /status: min=%dms, max=%dms, media=%.1fms%n", min, max, average);
    }

    private static TestResponse sendJson(String method, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();

        return send(request);
    }

    private static TestResponse sendWithoutBody(String method, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();

        return send(request);
    }

    private static TestResponse send(HttpRequest request) throws Exception {
        long startedAt = System.nanoTime();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        long finishedAt = System.nanoTime();

        JsonNode body = response.body().isBlank()
                ? OBJECT_MAPPER.nullNode()
                : OBJECT_MAPPER.readTree(response.body());

        return new TestResponse(
                response.statusCode(),
                body,
                response.headers().map(),
                Duration.ofNanos(finishedAt - startedAt).toMillis()
        );
    }

    private static void printEvidence(String scenario, TestResponse response) {
        System.out.printf(
                "%s -> status=%d, tempo=%dms, body=%s%n",
                scenario,
                response.statusCode(),
                response.durationMs(),
                response.body().toPrettyString()
        );
    }

    private record TestResponse(int statusCode, JsonNode body, Map<String, List<String>> headers, long durationMs) {
    }
}
