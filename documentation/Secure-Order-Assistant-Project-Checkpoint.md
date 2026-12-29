# Secure Order Assistant — Project Checkpoint

**Checkpoint date:** 29 December 2026  
**Purpose:** Source-of-truth handoff for continuing implementation without relying on a long chat history.

> **Current-state rule:** Section 0 is the latest verified project state and supersedes conflicting statements in the historical implementation notes below. The older sections are retained for useful design context, but any exact code/configuration detail must be checked against the current application source. The uploaded ZIPs are snapshots and may not include changes made after they were created.

---

## 0. Latest implementation and verification update — 29 December 2026

### 0.1 Monorepo and frontend status

The repository has been reorganised as a monorepo. The current top-level structure is:

```text
secure-order-assistant/
├── ai-host/              # Spring Boot AI Host (port 8080)
├── identity-server/      # Spring Authorization Server / OIDC Provider (port 9000)
├── order-mcp-server/     # Spring Boot MCP Server (port 8081)
├── frontend/             # React + JavaScript + Vite (development server, normally port 5173)
├── documentation/        # Project checkpoint and learning/architecture documents
├── .gitattributes
└── .gitignore
```

The initial React + Vite scaffold has been created under `frontend/`, its dependencies installed, and the development server successfully started on the office laptop. The scaffold is published on `main`. Frontend feature work will be developed on `feature/react-frontend` and reviewed before merging. The frontend does not yet implement the assistant UI or backend integration.

The project now contains three independently running Spring Boot applications:

| Application | Port | Responsibility |
|---|---:|---|
| Secure Order Assistant / AI Host | `8080` | Browser-facing backend, ChatClient, session memory, OAuth2 client, MCP client, conversation APIs |
| Order MCP Server | `8081` | MCP server, order tools and service, OAuth2 resource server, user-scoped order access |
| Identity Server | `9000` | OAuth2 Authorization Server and OIDC Provider, user login, token issuance and JWK publication |

The AI Host is the browser-facing authentication boundary. The browser authenticates through the AI Host; the AI Host manages the server-side security context and authorized client. The AI Host calls the Order MCP Server using the logged-in user's delegated access token. The MCP Server validates that token and derives the user identity from its trusted `user_id` claim.

```text
                         Browser
                            |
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
                 - SecurityCurrentUserProvider
                 - OrderTools
                 - OrderService
                            ^
                            |
                    JWKs / OAuth2 tokens
                            |
                    Identity Server
                        :9000
                 - OAuth2 Authorization Server
                 - OIDC Provider
                 - User authentication
                 - Token customization
```

The LLM does not select or supply the user ID. The Order MCP Server derives it from the validated JWT. Order ownership is enforced in the service layer.

### 0.2 OAuth2 / OIDC authentication and delegated MCP access

The following behaviour was verified:

- Browser login through the AI Host and Identity Server works for the configured development users, including `user101` and `user102`.
- AI Host uses the OAuth2 registration ID `identity-server` with Authorization Code grant and `openid` plus `orders.read` scopes.
- The effective redirect URI is `http://localhost:8080/login/oauth2/code/identity-server`.
- AI Host and Identity Server use distinct session cookie names:
  - AI Host: `AIHOSTSESSION`
  - Identity Server: `IDENTITYSESSION`
- AI Host enables OAuth2 Login and OAuth2 Client support.
- The Identity Server ID Token includes the custom `user_id` claim. The AI Host authenticated OIDC principal was observed with `user_id=101` for `user101`.
- AI Host forwards the logged-in user's delegated access token to the `order-server` MCP connection using the modern MCP client request-customization API. The `mcp-client-security` dependency remains at version `0.1.15`; do not change it without verifying that the proposed version exists and is compatible.
- `McpOAuth2ClientConfig` supplies the authenticated principal through `McpTransportContext` and uses `McpHttpRequestCustomizer.fromSync(...)` to obtain the authorized client through `OAuth2AuthorizedClientManager` with registration ID `identity-server`. The outgoing MCP request receives `Authorization: Bearer <access token>`.
- Both the AI Host MCP client connection and the Order MCP Server are explicitly configured with `protocol=MODERN`. The AI Host property is `spring.ai.mcp.client.streamable-http.connections.order-server.protocol=MODERN`; the server property is `spring.ai.mcp.server.protocol=MODERN`.
- The Order MCP Server validates the access token's signature, issuer, expiry, audience `order-mcp-server`, and `orders.read` scope.
- End-to-end order requests for user101 and user102 were verified. The MCP Server extracted the corresponding `user_id` from each validated access token and returned that user's orders.
- User identity is not passed as an LLM tool argument or trusted from a frontend-supplied `userId`.

### 0.3 Identity Server token customization

- Access tokens receive audience `order-mcp-server`.
- Client Credentials access tokens receive `token_type=application` and deliberately do not receive `user_id`.
- Authorization Code and Refresh Token access tokens receive `user_id` from the authenticated `AppUserDetails` principal.
- ID Tokens receive `user_id` for the Authorization Code flow while retaining the OIDC client audience.
- The Refresh Token grant branch was added after an access token refresh initially produced a token without `user_id`. The MCP Server correctly rejected it. After including `AuthorizationGrantType.REFRESH_TOKEN` in the customizer, the refresh test succeeded.

### 0.4 OAuth2 access-token refresh

The access-token refresh flow was verified earlier in the project:

- AI Host's authorized-client storage was inspected using a temporary diagnostic endpoint, which has since been removed.
- After login, the authorized client contained an access token and refresh token.
- The access token was allowed to expire.
- A subsequent chat request successfully retrieved orders.
- The observed access-token expiry moved from `2026-12-24T04:39:07Z` to `2026-12-24T04:44:40Z`, while a refresh token remained present.
- The refreshed access token retained the `user_id` claim after the Identity Server customizer fix.

Refresh-token expiry, refresh failure, and explicit logout/revocation behaviour have not been separately verified.

### 0.5 MCP protocol migration and restart recovery

The MCP client and server were migrated from the legacy Streamable HTTP transport to the modern MCP implementation. Both sides must explicitly select the modern protocol; leaving the client protocol unset caused it to use the legacy transport by default.

Current configuration: 

- Order MCP Server: `spring.ai.mcp.server.protocol=MODERN`.
- AI Host connection: `spring.ai.mcp.client.streamable-http.connections.order-server.protocol=MODERN`.
- AI Host connection URL: `http://localhost:8081`.
- AI Host client type remains `SYNC`.
- The MCP server startup log confirmed registration of four modern tools.

Verified behaviour after the migration:

- The AI Host successfully discovered/invoked the remote order tools and retrieved orders.
- With the AI Host and Identity Server left running, restarting only the Order MCP Server did not require restarting the AI Host; a subsequent chat request successfully invoked the MCP tools again.
- A new conversation ID also successfully invoked the tools.
- Requests authenticated as `user101` and `user102` returned only the respective user's orders. Cross-user order isolation was verified.

This resolves the original development issue where the legacy client could retain an MCP session that became invalid after the server restarted. Durable server-side MCP session persistence is not implemented and is not required for the currently verified local setup.

Operational note: the modern server logged that `HmacRequestStateCodec` generated a random per-process key because no key was configured. This is acceptable for the current single-instance local development setup. Revisit key configuration if the server is deployed with multiple instances or requires stable state across process restarts.

### 0.6 Spring AI chat and Session Memory

The AI Host uses Spring AI `ChatClient` with the Session Memory API and JDBC-backed session storage.

Verified behaviour:

- A chat request can create a session implicitly when the user sends the first message.
- The conversation ID is namespaced with the authenticated user ID, in the form `userId + ":" + conversationId`, for example `101:summary-test`.
- Session metadata includes the authenticated principal name and a title generated from the first user query.
- The assistant successfully continued a conversation using the same conversation/session ID.
- A follow-up question such as “what is the status of the 1st one?” was answered using the previously retrieved order context.
- The assistant could summarize earlier questions in the same conversation.
- A separate conversation ID produced a separate conversation history.
- The conversation list endpoint returned conversation IDs, titles, creation timestamps and expiry timestamps.

Compaction is configured with:

- `TurnCountTrigger(3)`
- `WindowCompactionStrategy.lastTurns(2)`
- `ChatModelSummarizer`

A compaction event is a session-management event and does not necessarily contain a normal chat message. During conversation-history retrieval, `ConversationController` initially called `SessionEvent.getMessage()` before checking whether the event had a message. This caused:

```text
IllegalStateException:
Event '...' is a COMPACTION event and carries no message
```

The controller loop was corrected so it checks `event.hasMessage()` and `event.isSynthetic()` before calling `getMessage()`. It then filters to the intended user/assistant message types. The history retrieval request was tested again successfully after this correction.

The assistant's formatting of tool results (for example, JSON versus a Markdown table) is model-generated presentation and is separate from session memory or compaction behaviour.

### 0.7 Conversation APIs and ownership

The AI Host exposes conversation functionality through `ConversationController`.

Verified behaviour includes:

- Listing the authenticated user's conversations.
- Retrieving messages for a conversation.
- Validating conversation ownership before returning history.
- Validating ownership before deleting a conversation.
- Rejecting access to another user's conversation.
- Handling session events that do not carry chat messages, including compaction events.

Explicit conversation creation remains deferred. A session is currently created implicitly when the first message is sent. The explicit **New Chat** interaction and any required API design will be revisited during React integration.

The global expired-session deletion operation is intentional cleanup functionality. It is not part of a user's individual conversation-history operation. Review its exposure/authorization and eventual scheduling arrangement separately before production use; do not treat it as a missing per-user ownership check.

### 0.8 Automated test status

The following test work was completed during the backend review.

#### Order MCP Server

- Existing tests cover `SecurityCurrentUserProvider`, `OrderService`, and `OrderTools`.
- `OrderControllerTest` was added to cover the four REST controller endpoints and current-user scoping.
- A separate `SecurityConfigTest` experiment was abandoned after it required unnecessary changes to production security configuration. The original working `SecurityConfig` was restored. Do not reintroduce production configuration changes solely to accommodate that test.
- Final reported suite result after restoring the original production configuration: **19 tests, 0 failures, 0 errors**.

#### AI Host

- Existing tests include `OrderToolsTest`, `OrderToolsExecutionIntegrationTest`, and application context tests.
- `ConversationControllerTest` was added to cover conversation access, ownership and deletion behaviour.
- `AiChatClientControllerTest` was added to cover successful chat response handling and the case where authenticated user identity cannot be resolved.
- The first chat-controller test run had one Mockito verification failure because the fluent `.user(...)` call was invoked once during stubbing and again by the controller. The unnecessary verification was removed. No production code change was needed for that issue.
- The conversation controller test run reported **17 tests, 0 failures, 0 errors**.
- After correcting the Mockito verification, the user reported that the AI Host tests passed and that conversation continuation, conversation history retrieval and related Postman checks looked fine.
- A final complete AI Host suite count was not recorded in the latest conversation. Do not invent a total test count; if needed, run `./mvnw clean test` and record the actual result.

#### Identity Server

- Authentication, OIDC login and token issuance were verified through the end-to-end flow.
- Token customization and refresh-token behaviour were verified as described above.
- No final aggregate Identity Server automated test count was recorded in the latest review.

#### Manual / Postman verification

- User-specific order retrieval works through the AI Host and MCP Server.
- Cross-user order isolation was verified using different development users.
- Conversation continuation works with the same conversation ID.
- A new conversation ID keeps a separate conversation history.
- Conversation listing and message retrieval work after the compaction-event handling fix.
- Conversation ownership checks were exercised.
- Backend interaction was tested through Postman; a React frontend does not yet exist.

### 0.9 Configuration cleanup already completed

- Removed the unused `identity-machine` Client Credentials registration from AI Host configuration after confirming the active MCP flow uses the user-delegated `identity-server` registration.
- Removed `.clientCredentials()` from the AI Host `OAuth2AuthorizedClientProvider` builder; Authorization Code and Refresh Token providers remain.
- Reduced AI Host OAuth2 client logging from TRACE to DEBUG and web authentication logging from TRACE to INFO.
- Removed the temporary `/api/ai/oauth2-diagnostics` endpoint after token lifecycle verification.
- The AI Host's temporary diagnostic runners and raw-token logging described in the earlier ZIP snapshot were not current after cleanup. Never log or print raw access tokens.

### 0.10 Current known limitations and pending work

1. Test refresh-token expiry, refresh failure, and explicit logout/revocation behaviour.
2. Revisit global CSRF disablement in AI Host before production use. Cookie-authenticated state-changing browser requests need appropriate CSRF protection.
3. Identity Server uses in-memory registered clients and in-memory users/authorization state; these are development-only and are lost on restart.
4. Identity Server generates its RSA signing key at startup; previously issued tokens become unverifiable after restart. Production needs persistent, securely managed signing keys and a deliberate rotation strategy.
5. Review endpoint exposure and production hardening across all three applications.
6. Review Identity Server security logging levels for production. Never log credentials, authorization codes, or raw tokens.
7. The Order MCP Server sample data still contains user102's verification order `ORD-VERIFY-102` with amount `9999.00`, retained for cross-user isolation testing. Decide whether to restore ordinary sample data before treating sample data as final.
8. Order data is still dummy/in-memory service data; MySQL-backed persistence remains future work.
9. Explicit conversation creation is deferred until frontend integration.
10. Review API error/response consistency, long-history pagination or bounds, and conversation rename/delete requirements if the frontend/product needs them.
11. Review session ownership and lifecycle handling as the application evolves.
12. Implement the React frontend and integrate it with the AI Host as the backend-for-frontend/authentication boundary. The initial Vite scaffold is now present under `frontend/`; feature implementation remains pending.

---

## 1. Project goal

> **Historical implementation notes:** Sections 1 onward preserve useful design and implementation history. Where they conflict with Section 0, Section 0 is authoritative. In particular, the protocol and version values in the original ZIP-snapshot descriptions below are not the current values.

Build a secure conversational order assistant. An authenticated user can ask questions about their own orders. The LLM may choose and invoke available order tools, but it must never be trusted to choose the user's identity.

The identity used for order authorization must come from a validated access token at the Order MCP Server, not from an LLM-generated tool argument or an untrusted `userId` supplied by the AI Host or frontend.

The initial product scope is read-only order retrieval. Order cancellation and other state-changing operations are deliberately deferred until their authorization, confirmation and business rules are designed.

## 2. Applications and ports

| Application | Port | Responsibility |
|---|---:|---|
| Secure Order Assistant / AI Host | `8080` | Browser-facing backend, ChatClient, session memory, OAuth2 client, MCP client and conversation APIs |
| Order MCP Server | `8081` | Exposes order tools over MCP, validates access tokens, resolves authenticated user identity and executes order queries |
| Identity Server | `9000` | OAuth2 Authorization Server and OIDC Provider, user login, registered OAuth clients, token signing and JWK publication |

### Request flow

```text
Browser
  |
  | AI Host session cookie
  v
AI Host (:8080)
  |  ChatClient / LLM selects an available tool
  |
  | MCP Streamable HTTP + user-delegated Bearer token
  v
Order MCP Server (:8081)
  |  validates JWT: signature, issuer, expiry, audience, scope
  |  reads user_id from authenticated JWT
  v
SecurityCurrentUserProvider -> OrderTools -> OrderService
```

The Identity Server (:9000) authenticates users and issues tokens. The AI Host is an OAuth2 Client / OIDC Relying Party. The Order MCP Server is an OAuth2 Resource Server.

## 3. Technology versions

Current versions last verified during the MCP migration on 28 December 2026:

| Project | Spring Boot | Spring AI | Java |
|---|---|---|---|
| AI Host | `4.2.1` | `2.1.1` | `25` |
| Order MCP Server | `4.2.1` | `2.1.1` | `25` |
| Identity Server | `4.2.0`* | Not used directly | `25` |

`*` Identity Server was not upgraded as part of the MCP migration; confirm its current POM before changing it. The MCP SDK version is resolved transitively. The AI Host `mcp-client-security` dependency remains at `0.1.15`.

---

## 4. AI Host (`secure-order-assistant`)

### Responsibilities

- Browser-facing backend.
- OAuth2 Login / OIDC relying-party functionality.
- Maintains the authenticated browser session.
- Builds and invokes Spring AI `ChatClient` requests.
- Maintains conversation sessions and memory.
- Discovers and invokes remote MCP tools.
- Obtains/refreshes the logged-in user's authorized access token and forwards it to the MCP Server.
- Exposes chat and conversation REST APIs.

### Dependencies and configuration

The inspected POM includes:
- Spring MVC / Web
- Spring Security
- Spring Data JPA and H2
- Spring AI OpenAI model starter (configured for Groq's OpenAI-compatible endpoint)
- Spring AI MCP Client starter
- Spring AI JDBC session model starter
- Spring Boot OAuth2 Client starter

`application.yaml` configures the Groq OpenAI-compatible base URL, `GROQ_API_KEY`, model `openai/gpt-oss-20b`, and H2 in-memory database `secureorderdb`.

The current OAuth2 user registration is `identity-server`, using Authorization Code and the `openid` and `orders.read` scopes. The callback is:

`http://localhost:8080/login/oauth2/code/identity-server`

Do not rename the registration ID without updating the redirect URI and all related references.

### Security configuration

The AI Host uses session-based OAuth2 Login. The browser session cookie is `AIHOSTSESSION`. The Identity Server has a separate `IDENTITYSESSION` cookie.

The uploaded snapshot showed global CSRF disablement. Recheck the current source before assuming this setting is unchanged. It remains a production-hardening item because browser requests authenticated by cookies need appropriate CSRF protection, particularly state-changing operations.

### OAuth2 authorized-client manager

`OAuth2ClientConfig` creates an `AuthorizedClientServiceOAuth2AuthorizedClientManager`. The active user-delegated flow uses Authorization Code and Refresh Token support. The manager is invoked by application code to authorize a request; it does not independently fetch tokens without an authorization request.

### MCP OAuth2 customization

The active MCP connection is named `order-server` and targets `http://localhost:8081`.

The current MCP client uses the modern protocol. The connection is explicitly configured with `spring.ai.mcp.client.streamable-http.connections.order-server.protocol=MODERN`; the URL is `http://localhost:8081`. `McpOAuth2ClientConfig` uses `McpClientCustomizer<McpClient.SyncBuilder>` to provide an `McpTransportContext`, then `McpHttpRequestCustomizer.fromSync(...)` to authorize through the `OAuth2AuthorizedClientManager` using the `identity-server` registration. The outgoing MCP HTTP request receives:

`Authorization: Bearer <user access token>`

The previous `AuthenticationMcpTransportContextProvider` / `OAuth2AuthorizationCodeSyncHttpRequestCustomizer` approach is historical and is no longer the active implementation.

The browser's AI Host session cookie is not forwarded as the MCP authentication credential. The MCP Server receives and validates the access token.

### Chat and session memory

`AiChatClientConfig` creates a `ChatClient` with `SessionAdvisors` and JDBC-backed session service. Compaction uses `TurnCountTrigger(3)`, `WindowCompactionStrategy.lastTurns(2)`, and `ChatModelSummarizer`.

`AiChatClientController` exposes `POST /api/ai/chat`. It obtains the authenticated user ID through the AI Host's `CurrentUserProvider`, namespaces the session ID with that user ID and attaches the remote MCP callbacks.

### Conversation APIs

`ConversationController` exposes conversation listing, message retrieval and deletion operations. It validates ownership before returning or deleting a user's conversation. Session events without a message must be filtered before calling `SessionEvent.getMessage()`.

Explicit conversation creation is not currently provided. The first chat request creates the session implicitly.

---

## 5. Order MCP Server (`order-mcp-server`)

### Responsibilities

- Exposes order capabilities through the modern MCP Streamable HTTP protocol.
- Acts as an OAuth2 Resource Server.
- Validates incoming JWT access tokens.
- Enforces the `orders.read` scope on `/mcp`.
- Extracts the authenticated user's `user_id` claim.
- Exposes order tools and REST order endpoints.
- Enforces per-user order ownership in the service layer.

### Configuration

The current server protocol setting is `MODERN` (the older `STREAMABLE` value shown in the original ZIP snapshot has been superseded). The relevant configuration is:

```properties
server.port=8081

spring.ai.mcp.server.protocol=MODERN
spring.ai.mcp.server.name=order-mcp-server
spring.ai.mcp.server.version=1.0.0

spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:9000
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:9000/oauth2/jwks
spring.security.oauth2.resourceserver.jwt.audiences=order-mcp-server
```

Verify the current `application.properties` before making changes. The issuer and JWK Set URI identify the Identity Server; the audience ensures the token is intended for this resource server.

### Security

`SecurityConfig`:
- Disables CSRF for the stateless resource-server API.
- Uses stateless session management.
- Requires `SCOPE_orders.read` on `/mcp`.
- Requires authentication on other non-permitted requests.
- Enables JWT resource-server authentication.

The JWT scope `orders.read` is mapped by Spring Security to authority `SCOPE_orders.read`.

### MCP tools and order service

`McpToolConfiguration` registers `OrderTools` through `MethodToolCallbackProvider`.

The four exposed tools are:
- `getMyOrders()`
- `getOrderByNumber(orderNumber)`
- `getOrdersByStatus(status)`
- `getTotalOrderAmount()`

The tool methods obtain the authenticated user ID through `SecurityCurrentUserProvider` and pass it to `OrderService`. The LLM does not provide the user ID.

`OrderService` receives a user ID as an ordinary method argument and applies user-scoped filtering. This keeps the business service independent of Spring Security and AI-specific code.

### User identity extraction

`SecurityCurrentUserProvider`:
- Reads the `Authentication` from `SecurityContextHolder`.
- Requires a JWT principal.
- Reads the custom `user_id` claim.
- Requires the claim to be numeric and converts it to `Long`.

Application tokens without a user ID must not be treated as authenticated end-user identities for user-owned order operations.

### REST controller

`OrderController` exposes order retrieval endpoints, including:
- `GET /api/orders`
- `GET /api/orders/{orderNumber}`
- `GET /api/orders/status/{status}`
- `GET /api/orders/total`

The controller uses the current-user abstraction rather than a hardcoded user ID.

---

## 6. Identity Server (`identity-server`)

### Responsibilities

- OAuth2 Authorization Server.
- OIDC Provider.
- Authenticates development users.
- Registers the AI Host OAuth2 client.
- Issues authorization and token responses.
- Signs tokens and publishes JWKs for resource-server validation.

### Authorization Server filter chains

The inspected `AuthorizationServerConfig` defines:
- An `@Order(1)` authorization-server endpoint chain.
- OIDC enabled through `authorizationServer.oidc(...)`.
- Authorization endpoints requiring authentication.
- Browser redirection to `/login` when authentication is required.
- An `@Order(2)` default application chain requiring authentication and enabling form login.

### Issuer and signing keys

The issuer is:

`http://localhost:9000`

The inspected `JwkConfig` generates a 2048-bit RSA key pair at startup and publishes it through a JWK source.

**Development limitation:** a new signing key and key ID are generated on every restart. Previously issued tokens may no longer validate after restart. Production requires persistent, securely managed signing keys and a deliberate rotation strategy.

### Registered OAuth client

The inspected `RegisteredClientConfig` creates an in-memory client:
- Client ID: `secure-order-assistant`
- Client secret: development secret `dev-secret`, BCrypt encoded
- Authentication method: `client_secret_basic`
- Grant types: Authorization Code, Refresh Token and Client Credentials
- Redirect URI: `http://localhost:8080/login/oauth2/code/identity-server`
- Scopes: `orders.read`, `openid`
- PKCE required
- Authorization consent required

The active AI Host user flow uses Authorization Code and Refresh Token. The Identity Server registration also supports Client Credentials, but that does not make a client-credentials token an end-user token.

### Development users

The inspected `AppUserDetailsService` defines:
- `user101` / `password101` -> user ID `101`
- `user102` / `password102` -> user ID `102`
- `user103` / `password103` -> user ID `103`

These are development-only in-memory users.

### JWT customization

`JwtTokenCustomizerConfig` adds audience `order-mcp-server` to access tokens.

- Client Credentials tokens receive `token_type=application` and no `user_id`.
- Authorization Code and Refresh Token access tokens receive `user_id` from the authenticated `AppUserDetails` principal.
- ID Tokens receive `user_id` for the Authorization Code flow while retaining the OIDC client audience.

---

## 7. Security and architecture principles

1. The LLM must never determine the identity used for authorization.
2. Do not accept a user ID from LLM tool arguments to decide whose orders to retrieve.
3. Do not trust a frontend-supplied user ID for authorization.
4. The Order MCP Server must derive the end-user identity from the validated JWT.
5. The Order MCP Server must validate token signature, issuer, expiry, audience and required scope.
6. The order service must enforce user ownership independently of tool descriptions and controller-level assumptions.
7. Conversation IDs are identifiers, not authorization credentials.
8. Verify conversation ownership before exposing or deleting conversation data.
9. Keep business rules in the normal order service layer. Spring AI tools should adapt model requests to backend capabilities rather than own business rules.
10. Expose only explicitly intended capabilities to the LLM. Start with read-only order retrieval; state-changing operations require separate authorization and confirmation design.
11. Never log credentials, authorization codes, access tokens or refresh tokens.
12. Treat development secrets, in-memory users/clients, in-memory signing keys and in-memory order data as development-only.

---

## 8. Remaining work and roadmap

### Backend follow-up / hardening

- [ ] Test refresh-token expiry and refresh failure.
- [ ] Test explicit logout and decide whether/how token revocation is required.
- [ ] Review CSRF protection for cookie-authenticated AI Host requests.
- [ ] Review endpoint exposure and production security configuration across all three applications.
- [ ] Persist Identity Server registered clients, users and authorization state.
- [ ] Persist and securely manage Identity Server signing keys; define key rotation.
- [ ] Review Identity Server logging levels for production.
- [ ] Decide whether to restore `ORD-VERIFY-102` to ordinary sample data.
- [ ] Replace dummy order data with persistent storage when required.
- [ ] Review conversation API response/error consistency.
- [ ] Consider pagination or bounded history retrieval for long conversations.
- [ ] Decide whether conversation rename/delete functionality is required.
- [ ] Review session lifecycle and ownership handling as the application evolves.

### React frontend

- [x] Create the React + JavaScript + Vite application under `frontend/` and publish the initial scaffold to `main`.
- [x] Verify Node.js/npm and run the Vite development server successfully.
- [ ] Implement the assistant page layout and component structure.
- [ ] Decide and implement the browser-to-AI-Host communication and cookie/session strategy.
- [ ] Keep the AI Host as the authentication boundary; do not expose MCP access tokens to React.
- [ ] Integrate login and logout.
- [ ] Build the chat interface and message input.
- [ ] Build a conversation sidebar using `GET /api/conversations`.
- [ ] Add a New Chat interaction; revisit explicit session creation or implicit first-message creation.
- [ ] Load selected conversation messages using `GET /api/conversations/{conversationId}/messages`.
- [ ] Send chat requests to the AI Host.
- [ ] Continue existing conversations using their conversation IDs.
- [ ] Render user and assistant messages, including Markdown.
- [ ] Handle loading, errors and empty conversations.
- [ ] Test session persistence, conversation isolation and user isolation through the UI.

### Persistence and deployment

- [ ] Move order data to a persistent database.
- [ ] Choose durable storage for session data if required.
- [ ] Configure environment-specific settings and secret management.
- [ ] Add CI/CD and deployment pipeline.
- [ ] Deploy the applications.
- [ ] Add appropriate logging, monitoring and operational checks.

---

## 9. How to continue this project

Use the following learning loop:

**Understand → Implement → Test → Discuss the internals → Move forward.**

Working principles:

1. Continue from the completed state in this document; do not restart from basic Spring or Spring AI setup.
2. Inspect the relevant current source before proposing exact code or configuration changes.
3. Explain the reasoning and relevant internals behind each implementation.
4. Work on one concept or feature at a time.
5. Prefer small experiments and inspecting actual runtime behaviour.
6. Do not change working production configuration solely to make a test easier.
7. Do not assume code or package details from stale ZIP snapshots are still current.
8. Keep model API usage low; use deterministic Java code when sufficient.
9. Treat security and ownership checks as first-class requirements.
10. Update this checkpoint after meaningful milestones.

**Current next phase:** Implement the initial React assistant layout on `feature/react-frontend`. Use an AI-assisted workflow: the assistant writes the frontend code in small milestones; the learner reviews it, understands the relevant concepts and internals, tests the behaviour, and practises explaining the design and trade-offs for interviews. Keep the AI Host as the browser-facing backend and preserve the existing OAuth/MCP security boundaries.