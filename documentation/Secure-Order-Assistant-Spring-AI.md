# Secure Order Assistant — Spring AI Integration

**Revision:** 29 December 2026  
**Purpose:** Project-specific learning notes explaining how Spring AI is used in the Secure Order Assistant, how the AI Host connects to the Order MCP Server, and how a model-selected tool call becomes a secured backend operation.

> **Relationship to the existing notes:** `spring-ai-intro.md` contains the broader Spring AI course notes: ChatModel, ChatClient, advisors, RAG, tool calling and MCP fundamentals. This document does not repeat that course. It connects the relevant concepts to the implementation in this project.
>
> **Current-state rule:** These notes describe the implementation verified in the project checkpoint as of 29 December 2026. Check the current source code before changing exact APIs or configuration.

---

## 1. Where Spring AI fits in this application

The Secure Order Assistant uses Spring AI in the **AI Host** application (`secure-order-assistant`, port `8080`).

The AI Host is responsible for:

- Accepting a user's chat request.
- Building a prompt through Spring AI's `ChatClient`.
- Making the remote order tools available to the model.
- Calling the configured chat model.
- Coordinating remote tool execution through the MCP client.
- Returning the assistant's final response.

The Order MCP Server (`order-mcp-server`, port `8081`) owns the order capabilities. It exposes those capabilities as MCP tools and performs the actual order lookup.

The Identity Server (port `9000`) is not a Spring AI component. It authenticates users and issues the tokens used to secure the AI Host-to-MCP Server request.

```text
Browser / Postman
       |
       | Chat request + AI Host session
       v
AI Host :8080
  - Spring AI ChatClient
  - Chat model integration
  - MCP client
       |
       | MCP request + delegated Bearer access token
       v
Order MCP Server :8081
  - MCP server
  - OrderTools
  - SecurityCurrentUserProvider
  - OrderService
       |
       v
User-scoped order data

Identity Server :9000
  - Authenticates the user
  - Issues the delegated access token
```

**Important boundary:** Spring AI coordinates the conversation and tool use. It does not replace the normal order service, and it is not the authority for deciding which user's data may be accessed.

---

## 2. ChatModel and ChatClient in this project

Spring AI provides abstractions for interacting with chat models.

### ChatModel

`ChatModel` is the lower-level model interface. It represents the ability to send a prompt to a chat model and receive a response.

It is useful when an application needs lower-level control over model interaction.

### ChatClient

`ChatClient` is the higher-level, fluent API used by the AI Host. It provides a builder-style way to construct a request, add user input, attach tools and advisors, and invoke the model.

The project uses `ChatClient` in `AiChatClientController`.

The controller's request flow is conceptually:

1. Resolve the authenticated user ID in the AI Host.
2. Combine that ID with the supplied conversation ID to create a user-namespaced session ID.
3. Add the user's query to the ChatClient prompt.
4. Make the remote MCP tool callbacks available.
5. Attach the session-related advisor parameters.
6. Invoke the model and obtain the assistant's response.

The relevant implementation shape is:

```java
chatClient
    .prompt()
    .user(aiChatRequest.query())
    .tools(mcpToolCallbacks)
    .advisors(/* session-related parameters */)
    .call()
    .content();
```

This is a simplified excerpt, not a replacement for the current controller. The actual controller also supplies the session ID and metadata.

### What `.call().content()` means

- `.call()` performs a synchronous model interaction through the ChatClient API.
- `.content()` extracts the textual content from the resulting response.

A model interaction can involve tool execution before the final textual answer is returned. Therefore, the response is not necessarily produced by a single model request.

---

## 3. Tool calling: what the model does and does not do

A chat model normally generates text. It does not automatically know how to query our order service.

Tool calling gives the model a controlled way to request that the application execute an operation.

A tool has a name, description and input schema. The model can use those details to decide whether a tool is appropriate and what arguments to provide.

For this project, the Order MCP Server exposes four read-only order tools:

- `getMyOrders()`
- `getOrderByNumber(orderNumber)`
- `getOrdersByStatus(status)`
- `getTotalOrderAmount()`

The model can select among the capabilities made available to it. The model does **not** execute Java methods itself and does not directly connect to the order data store.

### The tool-calling loop

At a high level:

```text
User asks a question
       |
       v
AI Host sends prompt and available tool definitions to model
       |
       v
Model decides whether a tool is needed
       |
       +---- No tool needed ----> Model returns a normal answer
       |
       +---- Tool needed
                 |
                 v
          Model returns a tool call
                 |
                 v
          Spring AI handles the tool call
                 |
                 v
          Tool callback invokes the MCP client
                 |
                 v
          MCP Server executes the requested tool
                 |
                 v
          Tool result returns to the AI Host
                 |
                 v
          Spring AI gives the result to the model
                 |
                 v
          Model produces the final answer
```

The model may request more than one tool call or another model turn, depending on the task and the available tools.

### The important separation of responsibilities

| Component | Responsibility |
|---|---|
| Chat model | Decides whether an available tool is relevant and proposes its arguments |
| Spring AI / ChatClient | Coordinates the model interaction and tool-calling cycle |
| MCP client | Sends the tool request to the remote MCP server |
| MCP server | Receives and dispatches the tool call |
| `OrderTools` | Adapts the tool request to application functionality |
| `OrderService` | Applies order business rules and user-scoped data access |

The LLM is not a replacement for business logic. Tool descriptions guide model behaviour, but they do not enforce authorization.

---

## 4. Why the order tools live on a separate MCP Server

Spring AI supports local tools as well as tools provided by a remote MCP server.

### Local Spring AI tool

With a local tool, the AI application registers a Java method or callback directly with the ChatClient. The application can execute that tool without making an MCP network request.

This is useful when the tool implementation belongs inside the same application.

### Remote MCP tool

In this project, order capabilities are hosted by a separate Spring Boot application. The AI Host connects to that application using MCP over Streamable HTTP.

This separation gives the applications distinct responsibilities:

- AI Host: conversation orchestration and model interaction.
- Order MCP Server: order capabilities and order-domain execution.

The MCP protocol provides a standard way for the client to discover and invoke capabilities exposed by the server. Spring AI's MCP integration connects that protocol to the ChatClient tool-calling model.

---

## 5. How the AI Host registers remote MCP tools with ChatClient

The AI Host uses the Spring AI MCP client starter and a synchronous MCP tool callback provider.

The controller supplies the provider to the ChatClient:

```java
.tools(mcpToolCallbacks)
```

The provider represents the remote MCP tools made available to the ChatClient. It allows Spring AI to treat those remote capabilities as tools during model interaction.

This does **not** mean that the tool implementation has moved into the AI Host. The callback is the client-side bridge to the remote MCP server.

### Tool discovery and invocation are different operations

**Discovery** establishes which tools the MCP server exposes and makes their definitions available to the client.

**Invocation** happens later, when the model requests one of those tools and the client sends the corresponding MCP tool-call request.

The Order MCP Server startup log confirmed registration of four modern tools. The AI Host successfully discovered and invoked the remote tools in the end-to-end test.

---

## 6. Modern MCP transport used by the project

The MCP client and server were migrated from the legacy Streamable HTTP implementation to the modern MCP implementation.

Both applications explicitly select the modern protocol.

### Order MCP Server

```properties
spring.ai.mcp.server.protocol=MODERN
```

### AI Host connection

```properties
spring.ai.mcp.client.streamable-http.connections.order-server.url=http://localhost:8081
spring.ai.mcp.client.streamable-http.connections.order-server.protocol=MODERN
```

The AI Host connection is named `order-server`.

The explicit client protocol property matters. During migration, leaving the client protocol unset caused it to use the legacy transport by default, even though the server had already been changed. The resulting legacy client failed to communicate correctly with the modern server.

**Lesson from the migration:** when changing an MCP protocol implementation, verify the protocol selection on both the client and server. A successful server startup alone does not prove that the client is using the matching transport.

---

## 7. How a remote tool call is secured

The AI Host does not forward its browser session cookie to the MCP Server.

Instead, it obtains the authenticated user's delegated OAuth2 access token and sends that token as a Bearer token on the MCP HTTP request.

The current AI Host MCP customization uses these components:

- `McpClientCustomizer<McpClient.SyncBuilder>`
- `McpTransportContext`
- `McpHttpRequestCustomizer.fromSync(...)`
- `OAuth2AuthorizedClientManager`

The MCP transport context carries the authenticated principal needed by the request customization. The HTTP request customizer uses the `identity-server` OAuth2 client registration and the authenticated principal to ask the authorized-client manager for the appropriate authorized client. It then sets the outgoing `Authorization` header.

Conceptually:

```text
AI Host authenticated principal
          |
          v
MCP transport context
          |
          v
MCP HTTP request customizer
          |
          v
OAuth2AuthorizedClientManager
          |
          v
Authorized client for this principal
          |
          v
Access token
          |
          v
Authorization: Bearer <access-token>
```

The MCP Server independently validates the access token. It checks the token's signature, issuer, expiry, audience and required scope before allowing the protected MCP request.

The MCP Server then derives the user ID from the validated JWT through `SecurityCurrentUserProvider`. The model does not provide the user ID.

This security design is explained in more depth in `Secure-Order-Assistant-Security-Architecture.md`.

> **Implementation caution:** do not replace the current modern MCP customization with the older `AuthenticationMcpTransportContextProvider` or `OAuth2AuthorizationCodeSyncHttpRequestCustomizer` approach. Those belonged to the earlier client integration. Also, do not change the `mcp-client-security` dependency version without verifying that the version exists and is compatible with the project's dependency set.

---

## 8. End-to-end example: “Show me my recent orders”

Consider a user who has already authenticated through the AI Host.

1. The user sends a chat request to the AI Host.
2. `AiChatClientController` obtains the authenticated user ID and constructs a user-namespaced conversation session ID.
3. The controller builds a ChatClient request and supplies the remote MCP tool callback provider.
4. Spring AI sends the prompt and available tool definitions to the configured chat model.
5. The model decides that `getMyOrders()` is appropriate and returns a tool-call request.
6. Spring AI routes that request through the MCP client.
7. The MCP client sends an MCP HTTP request to `http://localhost:8081/mcp`, including the user's delegated Bearer access token.
8. Spring Security on the MCP Server validates the token and checks the required `orders.read` authority.
9. The MCP tool implementation obtains the authenticated user's ID from `SecurityCurrentUserProvider`.
10. `OrderTools` calls `OrderService` with the trusted user ID.
11. `OrderService` restricts the result to that user's orders.
12. The tool result returns through the MCP client to the AI Host.
13. Spring AI makes the result available to the model.
14. The model produces a natural-language answer for the user.

The key point is that the model chooses the capability, but the server-side security context determines whose orders can be returned.

---

## 9. Verified behaviour

The following behaviour was tested in the running applications:

- The AI Host successfully discovered and invoked the remote order tools.
- The modern MCP client and server communicated successfully.
- Restarting only the Order MCP Server while keeping the AI Host and Identity Server running did not require an AI Host restart; a subsequent chat request successfully invoked the tools.
- A new conversation ID also successfully invoked the remote tools.
- Requests authenticated as `user101` and `user102` returned only the respective user's orders.
- The Order MCP Server registered four modern tools at startup.

These are runtime verification results, not merely conclusions drawn from unit tests.

---

## 10. What this document does not cover

To keep the learning notes focused and avoid duplication:

- OAuth2 Authorization Code, OIDC, PKCE, JWT validation, token refresh and user isolation are covered in `Secure-Order-Assistant-Security-Architecture.md`.
- Session Memory, conversation IDs, metadata, compaction and conversation APIs will be covered in `Secure-Order-Assistant-Conversation-Management.md`.
- Test design and test coverage will be covered in `Secure-Order-Assistant-Testing.md`.
- General Spring AI fundamentals, RAG and the broader course material remain in `spring-ai-intro.md`.

---

## 11. Self-check questions

Try answering these without looking at the earlier sections:

1. What responsibility does `ChatClient` have in the AI Host?
2. What is the difference between a local Spring AI tool and a remote MCP tool?
3. Does the LLM execute the Java tool method directly?
4. What is the difference between tool discovery and tool invocation?
5. What role does `SyncMcpToolCallbackProvider` play?
6. Why does the AI Host need an MCP client if the tool implementation lives on the MCP Server?
7. Why must both the MCP client and server select the modern protocol?
8. What information is carried through `McpTransportContext` in the current security design?
9. Why does the MCP HTTP request need a delegated Bearer token?
10. Why must the MCP Server validate that token independently?
11. Which component obtains the trusted user ID for order retrieval?
12. Why should the LLM never be allowed to choose the user ID used for authorization?

---

## Final mental model

- **ChatClient** builds and coordinates the AI interaction.
- **The model** interprets the user's request and can propose a call to an available tool.
- **Spring AI** manages the tool-calling cycle.
- **The MCP client** communicates with the remote MCP server.
- **The MCP server** exposes and dispatches the order capabilities.
- **OrderTools and OrderService** perform the application operation.
- **Spring Security** establishes the trusted identity and enforces access control.

**The model can choose what capability to request; the backend remains responsible for whether that request is authenticated, authorized and safe.**
