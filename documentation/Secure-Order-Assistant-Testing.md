# Secure Order Assistant — Testing & Verification

**Document status:** Backend learning documentation  
**Last updated:** 29 December 2026  
**Project stage:** Backend verification completed for the currently implemented scope; React frontend not yet started.

---

## 1. Why testing and verification matter

Testing and verification are important because this project is not just a chatbot. It is a multi-application system that handles authentication, delegated access tokens, user-specific data, remote MCP tool calls, and conversation history.

A feature can appear to work while still having a security or integration defect. For example:

- An order query may return data, but accidentally return another user's order.
- The AI Host may authenticate a browser session correctly, but forward the wrong access token to the MCP Server.
- A conversation may work for one request but fail when the same conversation is continued.
- A compaction event may be mistaken for an ordinary chat message and break conversation-history processing.

Testing helps establish what has actually been verified, what has only been exercised manually, and what remains untested. It also provides a baseline for safely changing the backend while building the React frontend.

**Important distinction:** A successful manual test is useful evidence, but it is not the same as an automated regression test. Automated tests can be rerun consistently after code changes.

## 2. Testing scope and layers

The project has three independently running applications:

| Application | Port | Main testing concerns |
|---|---:|---|
| Secure Order Assistant / AI Host | `8080` | Chat request handling, conversation APIs, session ownership, OAuth2 client behaviour, MCP client integration |
| Order MCP Server | `8081` | JWT-authenticated identity, user-scoped order access, order tools and REST controller behaviour |
| Identity Server | `9000` | User authentication, OIDC login, token issuance, token claims and refresh behaviour |

The verification performed so far falls into these layers:

1. **Unit tests** — test an individual class or component in isolation, usually with dependencies mocked.
2. **Controller tests** — test HTTP/controller behaviour, including request handling and response or access decisions.
3. **Integration tests** — test multiple application components working together, such as tool execution or application-context startup.
4. **Manual end-to-end verification** — run the applications together and exercise the complete authentication, AI Host, MCP and order-retrieval flow, including Postman checks.

These layers complement one another. Unit tests are fast and focused; integration tests expose wiring problems; end-to-end checks validate that the independently running applications work together.

## 3. Order MCP Server tests

The Order MCP Server is the security boundary that protects order data. It validates the access token and derives the current user's identity from the trusted `user_id` claim. The LLM and frontend must not choose that identity.

### Components covered

- `SecurityCurrentUserProvider`
- `OrderService`
- `OrderTools`
- `OrderController`

`OrderControllerTest` was added to cover the four REST controller endpoints and current-user scoping.

### Security behaviour to protect

The key rule is:

> The authenticated identity must come from the validated JWT at the MCP Server, not from an LLM-generated tool argument or an untrusted `userId` supplied by the AI Host or frontend.

The tests and manual checks should preserve these properties:

- The current user is resolved from the authenticated security context.
- Order retrieval is scoped to that user.
- One user's identity cannot be replaced by a user ID supplied in a request or tool argument.
- The order service and tools operate using the resolved authenticated identity.

A separate `SecurityConfigTest` experiment was abandoned because it required unnecessary changes to the working production security configuration. The original configuration was restored. Do not reintroduce production changes solely to accommodate that test.

### Recorded result

| Test suite | Recorded result |
|---|---:|
| Order MCP Server suite | **19 tests, 0 failures, 0 errors** |

This is the final reported result after restoring the original production security configuration.

## 4. AI Host tests

The AI Host coordinates chat requests, conversation sessions, OAuth2 client behaviour and remote MCP tool invocation.

### Components and scenarios covered

- `OrderToolsTest`
- `OrderToolsExecutionIntegrationTest`
- Application-context tests
- `ConversationControllerTest`
- `AiChatClientControllerTest`

The chat controller test covers successful chat-response handling and the case where the authenticated user identity cannot be resolved.

The conversation controller test covers conversation access, ownership and deletion behaviour.

### Mockito test correction

An initial chat-controller test run reported a Mockito verification failure. The fluent `.user(...)` method was invoked once during test stubbing and again when the controller executed. The unnecessary verification was removed; no production code change was needed for that test issue.

### Recorded results

| Test run | Recorded result |
|---|---:|
| `ConversationControllerTest` | **17 tests, 0 failures, 0 errors** |
| Complete AI Host suite | Tests were reported as passing after the correction; the final aggregate count was **not recorded** |

Do not infer a total number from the individual test run. Run the complete suite again if an exact current count is required.

## 5. Identity Server verification

The Identity Server provides OAuth2 Authorization Server and OpenID Connect Provider functionality.

The following behaviours were verified through the end-to-end authentication flow:

- User authentication and OIDC login.
- Token issuance.
- Token customization, including the user identity claim used by the MCP Server.
- Refresh-token behaviour during the implemented flow.

No final aggregate automated test count for the Identity Server was recorded in the latest project review. Therefore, this document does not claim a specific automated test total for it.

Some token-lifecycle scenarios remain pending; see Section 9.

## 6. Manual and end-to-end verification

The applications were run together and exercised through Postman. The following behaviours were reported as verified:

| Scenario | Verification result |
|---|---|
| Retrieve the authenticated user's orders through the AI Host and MCP Server | Verified |
| Retrieve orders as different development users | Verified |
| Cross-user order isolation | Verified |
| Continue a conversation using the same conversation ID | Verified |
| Start a separate conversation using a new conversation ID | Verified |
| List conversations | Verified |
| Retrieve conversation messages | Verified |
| Check conversation ownership | Exercised |
| Delete a conversation with ownership validation | Covered by controller tests |
| Handle session events that do not contain chat messages, including compaction events | Verified after the event-handling fix |
| Restart only the Order MCP Server while AI Host and Identity Server remain running, then invoke a tool again | Verified |

### Why the compaction-event check matters

Not every session event represents an ordinary chat message. A compaction-related event may not contain a message. Code that immediately calls `getMessage()` can therefore fail.

The event-handling logic was corrected to check whether an event has a message and whether it is synthetic before accessing the message, then filter for the intended message types. Conversation listing and message retrieval were checked after this fix.

### Why the MCP restart check matters

The MCP Server is a separate process from the AI Host. Restarting it tests whether the client can recover and successfully invoke a remote tool after the server becomes available again. The reported test succeeded without restarting the other two applications.

**Scope note:** These are backend checks. The React frontend does not exist yet, so browser UI behaviour has not been verified.

## 7. Running automated tests

Run the Maven test suite from the root directory of each Spring Boot application.

On Windows, use the Maven wrapper:

```powershell
.\mvnw.cmd clean test
```

On macOS or Linux:

```bash
./mvnw clean test
```

For a full Maven verification lifecycle, use `clean verify` instead of `clean test` when that is the intended project check.

### What the commands do

- `clean` removes the previous build output, including old compiled classes and test reports.
- `test` compiles the application and test code, then runs the configured automated tests.
- `verify` runs the lifecycle through verification, including the earlier test phase and any additional verification goals configured by the project.

Run the command separately in each application because the AI Host, Order MCP Server and Identity Server are separate Maven projects.

After execution, inspect the Maven summary and test reports. Record the actual result rather than relying on a previous run.

## 8. What a test result does — and does not — prove

A passing test proves only the behaviour covered by that test under its test conditions.

For example:

- A unit test for `OrderService` does not prove that JWT validation is configured correctly.
- A controller test does not prove that the Identity Server can issue a token accepted by the MCP Server.
- A successful Postman flow does not automatically prove that the same behaviour is protected against future regressions.
- A passing test suite does not establish production readiness.

For this project, the strongest evidence comes from combining focused automated tests with the manual end-to-end checks described above.

## 9. Known gaps and pending verification

The following items are explicitly not considered fully verified or production-ready:

1. **Refresh-token expiry and failure:** test what happens when a refresh token expires, is rejected, or cannot be refreshed.
2. **Logout and revocation:** verify explicit logout and token/session revocation behaviour across the applications.
3. **CSRF protection:** the AI Host currently has global CSRF disablement. Revisit this before production because browser requests authenticated by cookies need appropriate CSRF protection.
4. **Persistent Identity Server state:** registered clients, users and authorization state are in memory and are lost on restart.
5. **Persistent signing keys:** the Identity Server generates its RSA signing key at startup. Tokens issued before a restart may no longer be verifiable after that restart. Production requires securely managed persistent signing keys and a rotation strategy.
6. **Production hardening:** review endpoint exposure, security configuration and logging levels across all three applications. Never log credentials, authorization codes or raw access tokens.
7. **Persistent order data:** order data is currently dummy/in-memory data; MySQL-backed persistence is future work.
8. **Sample-data cleanup:** `ORD-VERIFY-102` remains in user102's sample data for cross-user isolation testing. Decide whether to restore ordinary sample data before treating the sample dataset as final.
9. **Frontend verification:** React integration, browser workflows and UI-level tests are not yet available.
10. **Conversation/API follow-up:** explicit conversation creation is deferred until frontend integration. API response consistency, long-history pagination or bounds, and any rename/delete product requirements may need further review.

These are known gaps, not claims that the corresponding features are already broken. They identify work that must be deliberately tested or designed before production use.

## 10. Testing principles for future changes

When changing the backend:

1. Identify which application and behaviour the change affects.
2. Add or update the smallest relevant automated test.
3. Run that application's test suite.
4. If the change crosses application boundaries, repeat the relevant end-to-end flow.
5. For security changes, test both the allowed case and the denied case.
6. Update the project checkpoint when a meaningful behaviour or verification result changes.

For authorization-sensitive functionality, always test a negative case as well as the happy path. For example, verify that a user can retrieve their own order and cannot retrieve another user's order.

## 11. Self-check questions

1. Why is a passing unit test not enough to prove the complete OAuth2 and MCP flow works?
2. Why must the MCP Server derive the user ID from the validated JWT rather than accept it from the LLM?
3. What is the difference between a unit test, an integration test and a manual end-to-end check?
4. Why should cross-user isolation be tested with more than one development user?
5. Why can a session event fail if the code assumes every event contains a chat message?
6. What does restarting only the MCP Server help verify?
7. Why should we avoid recording an aggregate test count when it was not captured?
8. Which pending items must be addressed before considering the authentication flow production-ready?

---

## 12. Verification status summary

The currently implemented backend scope has meaningful automated and manual verification:

- Order MCP Server: recorded suite result of **19 passing tests**.
- AI Host: recorded conversation-controller result of **17 passing tests**; complete suite was reported passing, but its aggregate count was not recorded.
- Identity Server: authentication, OIDC, token issuance, token customization and refresh behaviour were manually verified; no aggregate automated test count was recorded.
- End-to-end: order retrieval, cross-user isolation, conversation behaviour, compaction-event handling and MCP restart recovery were verified.

This is a record of the evidence available as of the document date. It is not a production-readiness certification.

**Next roadmap step:** Update `README.md`, then review all backend documentation for consistency before starting the React frontend.
