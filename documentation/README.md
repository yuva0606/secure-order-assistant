# Secure Order Assistant

A secure, conversational order assistant built with Spring Boot, Spring AI and the Model Context Protocol (MCP).

The application allows an authenticated user to ask questions about their own orders. Spring AI enables the assistant to select and invoke order tools, while OAuth2/OIDC and the Order MCP Server enforce user identity and data isolation.

> **Project status (29 December 2026):** The three Spring Boot applications are implemented and verified for the current read-only order-retrieval scope. A React + JavaScript + Vite frontend scaffold has been created under `frontend/`; feature implementation and backend integration are the next phase. This is a development project, not a production-ready deployment.

## Key capabilities

- Authenticate users through an OpenID Connect login flow.
- Maintain a browser session at the AI Host.
- Use Spring AI `ChatClient` to process natural-language questions.
- Discover and invoke remote order tools exposed by an MCP Server.
- Forward the authenticated user's delegated OAuth2 access token from the AI Host to the MCP Server.
- Validate JWT signature, issuer, expiry, audience and required scope at the MCP Server.
- Derive the user ID from the validated JWT rather than trusting an LLM or frontend-supplied user ID.
- Maintain conversation history using Spring AI Session Memory with JDBC-backed storage.
- List conversations, retrieve their messages and enforce conversation ownership.

The current business scope is **read-only order retrieval**. Order cancellation and other state-changing operations are intentionally outside the implemented scope.

## Architecture

The backend consists of three independently running Spring Boot applications, with a separate React frontend.

| Application | Local address | Responsibility |
|---|---|---|
| React frontend | `http://localhost:5173` | Browser UI, built with React, JavaScript and Vite; communicates only with the AI Host |
| Secure Order Assistant (AI Host) | `http://localhost:8080` | Browser-facing backend, OAuth2 client/OIDC relying party, ChatClient, session memory, MCP client and conversation APIs |
| Identity Server | `http://localhost:9000` | OAuth2 Authorization Server and OIDC Provider; authenticates users and issues tokens |
| Order MCP Server | `http://localhost:8081` | MCP server, OAuth2 resource server, order tools and user-scoped order access |

### High-level request flow

```text
                         Browser
                            |
                            | React UI (`frontend/`)
                            | HTTP + AI Host session cookie
                            v
                 Secure Order Assistant
                     AI Host :8080
                 - OAuth2 Login / OIDC
                 - ChatClient
                 - Session Memory
                 - MCP Client
                            |
                            | MCP Streamable HTTP
                            | Authorization: Bearer <user access token>
                            v
                   Order MCP Server
                       :8081
                 - JWT validation
                 - Scope / audience checks
                 - Resolve authenticated user
                 - Execute order tools
                            ^
                            |
                     Tokens / JWKs
                            |
                    Identity Server
                        :9000
                 - OAuth2 Authorization Server
                 - OIDC Provider
                 - User authentication
                 - Token customization
```

### Security boundary

The AI Host is the browser-facing authentication boundary. The browser uses the AI Host session; it does not receive or manage the MCP access token.

When an order tool is invoked:

1. The AI Host obtains the logged-in user's authorized access token.
2. The AI Host sends the token with the MCP request.
3. The Order MCP Server validates the token, including its issuer, signature, expiry, audience (`order-mcp-server`) and `orders.read` scope.
4. `SecurityCurrentUserProvider` reads the trusted `user_id` claim from the authenticated JWT.
5. `OrderTools` and `OrderService` use that identity to restrict the result to the current user.

**The LLM can choose a tool and provide business inputs, but it cannot choose the user's identity.**

## Technology stack

The current project uses:

- Java 25
- Spring Boot 4.2.x (AI Host and Order MCP Server: `4.2.1`; Identity Server: `4.2.0`)
- Spring Security
- Spring Authorization Server and OpenID Connect
- Spring AI 2.1.x (AI Host and Order MCP Server: `2.1.1`)
- Spring AI `ChatClient`
- Model Context Protocol (MCP), using Streamable HTTP with the modern protocol configuration
- Spring AI Community MCP client security integration (`mcp-client-security` `0.1.15`)
- Spring AI JDBC Session Model for session storage
- H2 in-memory database for development session storage
- Groq through its OpenAI-compatible API

The AI Host and Order MCP Server use the Spring AI MCP client/server integration. Both sides are configured to use the modern MCP protocol. The AI Host's MCP connection targets `http://localhost:8081`.

## Prerequisites

Install and configure:

- JDK 25
- Maven (or use each application's Maven Wrapper)
- A Groq API key for the AI Host
- Node.js 24 or a compatible supported release and npm
- The three Spring Boot application projects

Set the Groq API key in the environment before starting the AI Host:

**PowerShell**
```powershell
$env:GROQ_API_KEY = "your-groq-api-key"
```

**macOS / Linux**
```bash
export GROQ_API_KEY="your-groq-api-key"
```

Do not commit API keys, client secrets or other credentials to source control. Use local environment configuration for development and a proper secret-management solution for deployed environments.

## Running locally

Start the applications as three separate processes. Start the Identity Server first because the other applications depend on its issuer and JWK endpoints.

### 1. Identity Server

From the Identity Server project directory:

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

The Identity Server runs on `http://localhost:9000`.

### 2. Order MCP Server

From the Order MCP Server project directory:

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

The Order MCP Server runs on `http://localhost:8081`.

### 3. Secure Order Assistant / AI Host

Set `GROQ_API_KEY`, then run from the AI Host Spring Boot application directory:

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

The AI Host runs on `http://localhost:8080`.

Open the AI Host in a browser. If the user is not authenticated, the application starts the OIDC login flow through the Identity Server.

> The commands above assume the Maven Wrapper is present in each application's project directory. Confirm the current project layout before running them; the uploaded ZIPs are development snapshots and may not contain the latest source changes.

### 4. React frontend

From the repository root, run the frontend development server:

```powershell
cd frontend
npm install
npm run dev
```

Vite normally serves the UI at `http://localhost:5173`. The browser communicates with the AI Host; it must not call the Order MCP Server directly or handle OAuth access/refresh tokens. The frontend scaffold currently uses React 19, Vite 8 and JavaScript. See [Secure-Order-Assistant-Frontend-Plan.md](Secure-Order-Assistant-Frontend-Plan.md) for the implementation milestones and learning approach.

## Configuration overview

The main development configuration relationships are:

| Setting | Expected value / purpose |
|---|---|
| Identity Server issuer | `http://localhost:9000` |
| Identity Server JWK Set endpoint | `http://localhost:9000/oauth2/jwks` |
| AI Host OAuth2 registration ID | `identity-server` |
| AI Host OAuth2 scopes | `openid`, `orders.read` |
| AI Host callback | `http://localhost:8080/login/oauth2/code/identity-server` |
| AI Host MCP connection name | `order-server` |
| AI Host MCP target | `http://localhost:8081` |
| MCP Server expected audience | `order-mcp-server` |
| MCP Server required scope | `orders.read` |
| AI Host session cookie | `AIHOSTSESSION` |
| Identity Server session cookie | `IDENTITYSESSION` |
| AI model provider | Groq OpenAI-compatible API |
| Configured chat model | `openai/gpt-oss-20b` |

The active AI Host user flow uses Authorization Code with OIDC and delegated access to the MCP Server. The OAuth2 registration ID is referenced by application configuration and code; changing it requires updating the related references and redirect URI.

## Order tools

The Order MCP Server currently exposes these read-only tools:

| Tool | Purpose |
|---|---|
| `getMyOrders()` | Retrieve orders belonging to the authenticated user |
| `getOrderByNumber(orderNumber)` | Retrieve an order by its order number, subject to ownership |
| `getOrdersByStatus(status)` | Retrieve the authenticated user's orders with the requested status |
| `getTotalOrderAmount()` | Retrieve the total order amount for the authenticated user |

The tools resolve the current user through the authenticated security context. The LLM does not supply a `userId`.

## Conversation management

The AI Host uses Spring AI Session Memory with JDBC-backed storage.

Current behaviour includes:

- A conversation session is created implicitly when the first chat message is sent.
- The conversation ID is namespaced with the authenticated user's ID to isolate users' sessions.
- The same conversation ID continues the existing conversation.
- A different conversation ID creates a separate conversation history.
- Conversation listing and message retrieval check ownership.
- Session compaction is configured to summarize older conversation context while retaining recent turns.

Explicit conversation creation and the React **New Chat** experience are deferred to frontend integration.

## API overview

The currently documented AI Host API includes:

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/api/ai/chat` | Submit a chat message to the assistant |
| `GET` | `/api/conversations` | List the authenticated user's conversations |
| `GET` | `/api/conversations/{conversationId}/messages` | Retrieve messages for a conversation |

Conversation deletion is also implemented with an ownership check. Check the current controller source for the exact HTTP mapping and request/response DTOs before building an API client; the README intentionally does not guess those details.

The Order MCP Server also contains REST order endpoints for development/testing. The MCP tools are the integration used by the AI Host for conversational order retrieval.

## Testing

Run tests separately from each Spring Boot application's project directory.

**PowerShell**
```powershell
.\mvnw.cmd clean test
```

**macOS / Linux**
```bash
./mvnw clean test
```

Recorded backend verification:

- Order MCP Server test suite: **19 tests, 0 failures, 0 errors**.
- AI Host `ConversationControllerTest`: **17 tests, 0 failures, 0 errors**.
- The complete AI Host suite was reported as passing after a Mockito test correction, but its final aggregate count was not recorded.
- Identity Server authentication, OIDC login, token issuance, token customization and refresh behaviour were verified through the end-to-end flow; no final aggregate automated test count was recorded.
- Manual/Postman checks covered user-specific order retrieval, cross-user isolation, conversation continuation, separate conversation histories, conversation listing/message retrieval, ownership checks, compaction-event handling and MCP server restart recovery.

For the detailed test scope, evidence and pending verification, see [Secure-Order-Assistant-Testing.md](Secure-Order-Assistant-Testing.md).

## Current limitations and production-hardening work

This project is still a development implementation. Important known limitations include:

- Identity Server users, registered clients and authorization state are held in memory.
- Identity Server signing keys are generated at startup; persistent key management and rotation are not implemented.
- Order data is dummy/in-memory data; persistent order storage is future work.
- AI Host session storage currently uses an H2 in-memory database in the development configuration; session data is not durable across application restarts.
- Refresh-token expiry/failure and explicit logout/revocation behaviour need further testing.
- AI Host CSRF protection needs review before production, especially for cookie-authenticated state-changing requests.
- Endpoint exposure, security configuration and logging levels need production review.
- The React frontend currently contains the initial Vite scaffold; chat, conversation management and authentication UI are not implemented yet.
- Order cancellation and other state-changing order operations are not implemented.

Never log credentials, authorization codes, access tokens or refresh tokens. Do not treat the current development configuration or sample data as production-ready.

## Learning and architecture documents

The following documents explain the implementation in more depth:

- [Security Architecture & Request Flow](Secure-Order-Assistant-Security-Architecture.md)
- [Spring AI Integration](Secure-Order-Assistant-Spring-AI.md)
- [Conversation Management & Session Memory](Secure-Order-Assistant-Conversation-Management.md)
- [Testing & Verification](Secure-Order-Assistant-Testing.md)
- [Project Checkpoint](Secure-Order-Assistant-Project-Checkpoint.md)

`Secure-Order-Assistant-Project-Checkpoint.md` is the maintained checkpoint linked above and is the source of truth for the latest verified implementation state. An older uploaded file named `Secure-Order-Assistant-Project-Checkpoint-Updated(2).md` contains pre-migration details (including the legacy MCP protocol and older dependency versions); do not use that older copy as the current implementation reference. If this README and the maintained checkpoint differ, verify the current source code and update the documentation accordingly.

## Roadmap

1. Complete backend learning documentation.
2. Update and review the README and supporting documents for consistency.
3. Implement the React assistant UI and integrate browser login, chat, conversation navigation and session handling with the AI Host.
4. Continue backend hardening, persistence and deployment work.
