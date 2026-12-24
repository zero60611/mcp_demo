package com.wh.mcp_demo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.shutdown=immediate")
class UserMcpServerTests {

    private final JsonMapper json = new JsonMapper();

    @LocalServerPort
    private int port;

    @Test
    void initializesOverSseAndAdvertisesTheExistingToolContract() {
        try (McpSyncClient client = connect()) {
            var initialized = client.initialize();
            assertThat(initialized.serverInfo().name()).isEqualTo("users-management-server");
            assertThat(initialized.serverInfo().version()).isEqualTo("1.0.0");
            assertThat(initialized.protocolVersion()).isNotBlank();
            assertThat(initialized.capabilities().tools()).isNotNull();

            Map<String, Tool> tools = client.listTools().tools().stream()
                    .collect(Collectors.toMap(Tool::name, Function.identity()));
            assertThat(tools).containsOnlyKeys("findUserById", "createUser", "deleteUser", "findAllUser");
            assertParameter(tools.get("findUserById"), "id", "integer");
            assertParameter(tools.get("deleteUser"), "id", "integer");
            assertParameter(tools.get("createUser"), "user", "object");
            JsonNode userSchema = json.valueToTree(tools.get("createUser").inputSchema())
                    .path("properties").path("user");
            assertThat(userSchema.path("required").size()).isZero();
            assertThat(userSchema.path("properties").propertyNames())
                    .containsExactlyInAnyOrder("id", "name", "email", "phone");
            assertThat(json.valueToTree(tools.get("findAllUser").inputSchema()).path("properties").size()).isZero();
        }
    }

    @Test
    void callsAllToolsAndSharesDataWithRest() throws Exception {
        try (McpSyncClient client = connect(); HttpClient http = HttpClient.newHttpClient()) {
            client.initialize();

            CallToolResult listed = client.callTool(call("findAllUser", Map.of()));
            assertThat(listed.isError()).isNotEqualTo(true);
            assertThat(listed.content().toString()).contains("otani@example.com");

            JsonNode user = resultJson(client.callTool(call("createUser", Map.of("user", Map.of(
                    "name", "MCP Test", "email", "mcp-test@example.com")))));
            assertThat(user.path("phone").isNull()).isTrue();
            long id = user.path("id").asLong();
            assertThat(id).isPositive();
            assertThat(resultJson(client.callTool(call("findUserById", Map.of("id", id))))).isEqualTo(user);

            HttpResponse<String> rest = http.send(request("/user/" + id).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(rest.statusCode()).isEqualTo(200);
            assertThat(json.readTree(rest.body())).isEqualTo(user);

            assertThat(client.callTool(call("deleteUser", Map.of("id", id))).isError()).isNotEqualTo(true);
            assertThat(client.callTool(call("findUserById", Map.of("id", id))).isError()).isTrue();
        }
    }

    @Test
    void restCreateUpdateAndDeletePreserveTheExistingPayloadRules() throws Exception {
        try (HttpClient http = HttpClient.newHttpClient(); McpSyncClient client = connect()) {
            client.initialize();
            HttpResponse<String> created = http.send(request("/user")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("""
                            {"name":"REST Test","email":"rest-test@example.com","phone":"456"}
                            """)).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(created.statusCode()).isEqualTo(200);
            long id = json.readTree(created.body()).path("id").asLong();
            assertThat(id).isPositive();

            String path = "/user/" + id;
            HttpResponse<String> updated = http.send(request(path).header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString("""
                            {"name":"New name","email":"changed@example.com","phone":"ignored"}
                            """)).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(updated.statusCode()).isEqualTo(200);
            JsonNode user = json.readTree(updated.body());
            assertThat(user.path("name").asString()).isEqualTo("New name");
            assertThat(user.path("email").asString()).isEqualTo("changed@example.com");
            assertThat(user.path("phone").asString()).isEqualTo("456");
            assertThat(resultJson(client.callTool(call("findUserById", Map.of("id", id))))).isEqualTo(user);

            assertThat(http.send(request(path).DELETE().build(), HttpResponse.BodyHandlers.discarding()).statusCode())
                    .isEqualTo(200);
            assertThat(client.callTool(call("findUserById", Map.of("id", id))).isError()).isTrue();
        }
    }

    @Test
    void startsWithoutAnOpenAiKeyAndKeepsTheChatResponseShape() throws Exception {
        try (HttpClient http = HttpClient.newHttpClient()) {
            HttpResponse<String> response = http.send(request("/api/chat").header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("""
                            {"message":"查詢使用者"}
                            """)).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(json.readTree(response.body()).path("content").asString())
                    .isEqualTo("處理請求出錯：聊天功能尚未設定");

            HttpResponse<Void> console = http.send(request("/h2-console/").GET().build(),
                    HttpResponse.BodyHandlers.discarding());
            assertThat(console.statusCode()).isEqualTo(200);
        }
    }

    @SuppressWarnings("deprecation") // The existing client contract uses SSE.
    private McpSyncClient connect() {
        return McpClient.sync(HttpClientSseClientTransport.builder(baseUrl()).sseEndpoint("/sse").build())
                .requestTimeout(Duration.ofSeconds(10))
                .build();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl() + path)).timeout(Duration.ofSeconds(10));
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + port;
    }

    private void assertParameter(Tool tool, String name, String type) {
        JsonNode schema = json.valueToTree(tool.inputSchema());
        assertThat(schema.path("properties").propertyNames()).containsExactly(name);
        assertThat(schema.path("properties").path(name).path("type").asString()).isEqualTo(type);
        assertThat(schema.path("required").get(0).asString()).isEqualTo(name);
    }

    private static CallToolRequest call(String name, Map<String, Object> arguments) {
        return new CallToolRequest(name, arguments, null);
    }

    private JsonNode resultJson(CallToolResult result) {
        assertThat(result.isError()).as("Tool response: %s", result.content()).isNotEqualTo(true);
        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst()).isInstanceOf(TextContent.class);
        return json.readTree(((TextContent) result.content().getFirst()).text());
    }
}
