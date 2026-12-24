# MCP 使用者管理示範

以 Java 21、Spring Boot 4.2.1、Spring AI 2.1.1 和 H2 實作的使用者管理 MCP Server，也提供 REST API 和選用的 OpenAI 聊天端點。預設使用記憶體資料庫，啟動時會加入六筆範例資料。

## 建置與啟動

安裝 JDK 21。Maven Wrapper 會下載並驗證 Maven 3.9.16。

```sh
./mvnw clean verify
java -jar target/mcp_demo-0.0.1-SNAPSHOT.jar
```

Windows PowerShell 可用 `.\mvnw.cmd clean verify`。開發時也可以用 `./mvnw spring-boot:run` 直接啟動。預設 HTTP 連接埠為 8080。H2 Console 位於 `/h2-console/`，JDBC URL 為 `jdbc:h2:mem:testdb`，帳號為 `sa`，密碼留空。

這是本機示範。它提供可寫入資料的端點及 H2 Console，皆未配置應用程式驗證。

## MCP 客戶端

在 MCP Inspector 選擇 **SSE**，填入 `http://localhost:8080/sse`，連線後執行 **List Tools**。客戶端會從 SSE 事件取得包含 session ID 的 POST URL，路徑為 `/mcp/message`。

若使用 Spring AI MCP Client，可設定以下連線：

```yaml
spring:
  ai:
    mcp:
      client:
        sse:
          connections:
            users:
              url: http://localhost:8080
              sse-endpoint: /sse
```

| 工具 | `arguments` 範例 |
| --- | --- |
| `findAllUser` | `{}` |
| `findUserById` | `{"id": 1}` |
| `createUser` | `{"user":{"name":"Ada","email":"ada@example.com","phone":"123"}}` |
| `deleteUser` | `{"id": 1}` |

`POST /user` 新增使用者，`GET /user/{id}` 查詢，`PUT /user/{id}` 更新姓名及電子郵件，`DELETE /user/{id}` 刪除。REST 和 MCP 使用同一份資料。

## 選用聊天功能

在執行環境設定 `OPENAI_API_KEY`，再以 `chat` profile 啟動：

```sh
java -jar target/mcp_demo-0.0.1-SNAPSHOT.jar --spring.profiles.active=chat
```

`POST /api/chat` 接收 `{"message":"查詢使用者"}`，回傳含 `content` 的 JSON。聊天會為 OpenAI 模型提供同一組使用者工具。模型預設為 `gpt-4o`，可用 `SPRING_AI_OPENAI_CHAT_OPTIONS_MODEL` 覆寫。未啟用聊天時，MCP 和使用者 REST API 可獨立執行。

`./mvnw clean verify` 涵蓋透過 MCP Java SDK 的 SSE 初始化、工具結構與呼叫，以及 REST 和本機替身的聊天驗證。測試無需 API 金鑰或 Docker。
