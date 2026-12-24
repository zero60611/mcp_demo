package com.wh.mcp_demo;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:chat-test")
@ActiveProfiles("chat")
class ChatEndpointTests {

    private static final JsonMapper JSON = new JsonMapper();
    private static final List<JsonNode> REQUESTS = new CopyOnWriteArrayList<>();
    private static final HttpServer OPENAI = startOpenAiStub();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void configureOpenAi(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.api-key", () -> "local-stub-key");
        registry.add("spring.ai.openai.base-url", () -> "http://127.0.0.1:" + OPENAI.getAddress().getPort() + "/v1");
    }

    @AfterAll
    static void stopOpenAiStub() {
        OPENAI.stop(0);
    }

    @Test
    void executesTheRequestedUserToolAndReturnsTheModelReply() throws Exception {
        REQUESTS.clear();
        HttpResponse<String> response = post("請查詢 ID 1");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body()).path("content").asString()).isEqualTo("已查到使用者");

        assertThat(REQUESTS).hasSize(2);
        JsonNode first = REQUESTS.get(0);
        assertThat(first.path("model").asString()).isEqualTo("gpt-4o");
        assertThat(first.path("temperature").asDouble()).isEqualTo(0.7);
        assertThat(first.path("max_tokens").asInt()).isEqualTo(512);
        List<String> tools = new ArrayList<>();
        first.path("tools").forEach(tool -> tools.add(tool.path("function").path("name").asString()));
        assertThat(tools).containsExactlyInAnyOrder("findUserById", "createUser", "deleteUser", "findAllUser");

        List<JsonNode> toolMessages = new ArrayList<>();
        REQUESTS.get(1).path("messages").forEach(message -> {
            if (message.path("role").asString().equals("tool")) {
                toolMessages.add(message);
            }
        });
        assertThat(toolMessages).singleElement().satisfies(message -> {
            assertThat(message.path("tool_call_id").asString()).isEqualTo("user_lookup");
            JsonNode result = JSON.readTree(message.path("content").asString());
            assertThat(result.path("name").asString()).isEqualTo("大谷");
        });
    }

    @Test
    void returnsAStableErrorWithoutLeakingTheUpstreamResponse() throws Exception {
        HttpResponse<String> response = post("stub-http-error");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body()).path("content").asString()).isEqualTo("處理請求出錯");
        assertThat(response.body()).doesNotContain("private upstream detail");
    }

    private HttpResponse<String> post(String message) throws IOException, InterruptedException {
        try (HttpClient http = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/chat"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(JSON.createObjectNode().put("message", message).toString()))
                    .build();
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static HttpServer startOpenAiStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/v1/chat/completions", ChatEndpointTests::handleCompletion);
            server.start();
            return server;
        }
        catch (IOException failure) {
            throw new IllegalStateException("Could not start the local OpenAI stub", failure);
        }
    }

    private static void handleCompletion(HttpExchange exchange) throws IOException {
        try (exchange) {
            JsonNode request = JSON.readTree(exchange.getRequestBody());
            boolean toolResponse = false;
            for (JsonNode message : request.path("messages")) {
                if (message.path("content").asString("").equals("stub-http-error")) {
                    sendJson(exchange, 400, """
                            {"error":{"message":"private upstream detail","type":"invalid_request_error"}}
                            """);
                    return;
                }
                if (message.path("role").asString().equals("tool")) {
                    toolResponse = true;
                }
            }

            REQUESTS.add(request);
            String choice = toolResponse ? """
                    {"index":0,"message":{"role":"assistant","content":"已查到使用者"},"finish_reason":"stop"}
                    """ : """
                    {"index":0,"message":{"role":"assistant","content":null,"tool_calls":[
                      {"id":"user_lookup","type":"function","function":{"name":"findUserById","arguments":"{\\\"id\\\":1}"}}
                    ]},"finish_reason":"tool_calls"}
                    """;
            sendJson(exchange, 200, """
                    {"id":"local","object":"chat.completion","created":1,"model":"gpt-4o",
                     "choices":[%s],"usage":{"prompt_tokens":10,"completion_tokens":3,"total_tokens":13}}
                    """.formatted(choice));
        }
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] content = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, content.length);
        exchange.getResponseBody().write(content);
    }
}
