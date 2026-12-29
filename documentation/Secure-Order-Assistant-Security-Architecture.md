# Secure Order Assistant --- Security Architecture & Request Flow

**Revision:** 29 December 2026\
**Purpose:** A practical revision guide to the security architecture of
the current Secure Order Assistant project.

> This document focuses on understanding the responsibilities and
> request flow. You do not need to memorise every Spring Security class
> name. Be able to explain what each component protects, which
> application is responsible, and how identity is carried between
> applications.

------------------------------------------------------------------------

## 1. System overview

The project has three Spring Boot applications:

  ------------------------------------------------------------------------------------------
  Application                  Local address             Security role     Main
                                                                           responsibility
  ---------------------------- ------------------------- ----------------- -----------------
  AI Host                      `http://localhost:8080`   OAuth2 Client /   Browser-facing
  (`secure-order-assistant`)                             OIDC Relying      application; logs
                                                         Party             the user in and
                                                                           calls the MCP
                                                                           server

  Identity Server              `http://localhost:9000`   OAuth2            Authenticates
  (`identity-server`)                                    Authorization     users and issues
                                                         Server / OIDC     tokens
                                                         Provider          

  Order MCP Server             `http://localhost:8081`   OAuth2 Resource   Validates access
  (`order-mcp-server`)                                   Server            tokens and
                                                                           exposes protected
                                                                           order tools
  ------------------------------------------------------------------------------------------

High-level relationship:

``` text
 Browser
    |
    | AIHOSTSESSION cookie
    v
+--------------------------+
| AI Host :8080            |
| OAuth2 Client / OIDC RP  |
+--------------------------+
    |                  ^
    | (1) Authorization| (2) Callback with code
    |     redirect    |
    v                  |
+--------------------------+
| Identity Server :9000    |
| Authorization Server     |
| OIDC Provider            |
+--------------------------+
    |
    | (3) Access token issued to AI Host
    |
    v
+--------------------------+
| Order MCP Server :8081   |
| Resource Server          |
+--------------------------+
    |
    v
 Order tools / service / database
```

The diagram is simplified: the browser is redirected to the Identity
Server for authorization, while the AI Host exchanges the authorization
code for tokens through a back-channel HTTP request. Later, the AI Host
sends an access token to the MCP Server.

### The three main security questions

1.  **Authentication:** Who is the user?
2.  **Authorization:** What is this user/client allowed to do?
3.  **Data isolation:** Which user's records may this operation access?

These are related but separate responsibilities.

------------------------------------------------------------------------

## 2. Initial browser login: Authorization Code + OIDC

### Step 1 --- Browser requests the AI Host

The user opens:

``` http
GET http://localhost:8080/
```

The AI Host's `SecurityConfig` requires authentication for every request
except the H2 console:

``` java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/h2-console/**").permitAll()
    .anyRequest().authenticated()
)
.oauth2Login(Customizer.withDefaults())
.oauth2Client(Customizer.withDefaults());
```

If there is no authenticated session, Spring Security starts the OAuth2
Login flow and redirects the browser to the Identity Server's
authorization endpoint.

The AI Host is not yet authenticated at this point.

### Step 2 --- AI Host sends an authorization request

The browser is redirected to the Identity Server:

``` http
GET http://localhost:9000/oauth2/authorize
    ?response_type=code
    &client_id=secure-order-assistant
    &scope=openid%20orders.read
    &redirect_uri=http://localhost:8080/login/oauth2/code/identity-server
    &state=...
    &code_challenge=...
    &code_challenge_method=S256
```

Important parameters:

  -----------------------------------------------------------------------
  Parameter                           Purpose
  ----------------------------------- -----------------------------------
  `response_type=code`                Requests the Authorization Code
                                      flow

  `client_id`                         Identifies the registered OAuth2
                                      client

  `scope=openid orders.read`          Requests OIDC authentication and
                                      order-reading permission

  `redirect_uri`                      Where the Identity Server sends the
                                      browser after authorization

  `state`                             Correlates the authorization
                                      response with the original request
                                      and helps protect against CSRF

  `code_challenge`                    PKCE challenge derived from the AI
                                      Host's secret verifier
  -----------------------------------------------------------------------

The AI Host's client registration properties define its client ID,
secret, grant type, redirect URI and scopes. The Identity Server's
`RegisteredClient` record defines what it will accept for that client.

### Step 3 --- Identity Server selects a filter chain

The Identity Server has two `SecurityFilterChain` beans in
`AuthorizationServerConfig`:

-   `@Order(1)`: Authorization Server endpoints.
-   `@Order(2)`: The fallback application chain, including form login.

Spring Security's `FilterChainProxy` checks chains in order and uses the
**first matching chain**. It does not run both chains for the same
request.

The first chain uses:

``` java
authorizationServer.getEndpointsMatcher()
```

That matcher identifies Authorization Server endpoints such as
`/oauth2/authorize` and `/oauth2/token`.

The second chain has no specific `securityMatcher`, so it acts as the
fallback for requests not matched by the first chain.

### Step 4 --- Unauthenticated user is redirected to the login page

The first chain requires authentication:

``` java
.authorizeHttpRequests(auth ->
    auth.anyRequest().authenticated()
)
```

If the browser requests `/oauth2/authorize` without an authenticated
Identity Server session, Spring Security's exception-translation
mechanism invokes an `AuthenticationEntryPoint`.

The configuration includes:

``` java
.exceptionHandling(exceptions ->
    exceptions.defaultAuthenticationEntryPointFor(
        new LoginUrlAuthenticationEntryPoint("/login"),
        new MediaTypeRequestMatcher(MediaType.TEXT_HTML)
    )
)
```

Meaning:

-   For matching HTML-oriented requests, redirect the browser to
    `/login`.
-   This is not a normal Java `try/catch` around the request.
-   The redirect causes a **new browser request** to `/login`.
-   `/login` is not an Authorization Server endpoint, so the second
    filter chain handles it.
-   `formLogin()` provides the login form and processes the submitted
    credentials.

The human user is authenticated by the Identity Server. This is separate
from the AI Host's own authentication state.

### Step 5 --- Consent

The registered client requires consent:

``` java
.clientSettings(ClientSettings.builder()
    .requireProofKey(true)
    .requireAuthorizationConsent(true)
    .build())
```

The user may be asked to approve the requested permissions.

Keep these ideas distinct:

-   **Registered client configuration** says what the client is allowed
    to request.
-   **User consent** records what the user approved for that client.
-   **Granted scopes** are the permissions actually granted for the
    authorization.

Consent is associated with a client and a principal; one user's approval
is not automatically another user's approval.

The project uses Spring Authorization Server's authorization and consent
services. The current client repository is explicitly in-memory. Check
the application's service beans/dependencies before assuming a
particular production persistence implementation.

### Step 6 --- Authorization code is returned

After successful authentication and authorization, the Identity Server
redirects the browser to the registered AI Host callback:

``` http
GET http://localhost:8080/login/oauth2/code/identity-server
    ?code=...
    &state=...
```

The authorization code is short-lived and single-use. It is not itself
an access token.

The code travels through the browser, but the token exchange happens
directly between the AI Host and Identity Server.

------------------------------------------------------------------------

## 3. PKCE and client authentication during code exchange

### PKCE

The AI Host creates a high-entropy `code_verifier` and derives a
`code_challenge` from it using S256.

-   The authorization request carries the `code_challenge`.
-   The token request carries the original `code_verifier`.
-   The Identity Server derives the challenge from the received verifier
    and compares it with the challenge associated with the authorization
    code.

An interceptor who sees the challenge cannot feasibly reverse it to
obtain the verifier. PKCE helps prevent an intercepted authorization
code from being redeemed by an attacker who does not possess the
verifier.

### Client authentication

Our registered client uses:

``` java
.clientAuthenticationMethod(
    ClientAuthenticationMethod.CLIENT_SECRET_BASIC
)
```

When redeeming the authorization code, the AI Host authenticates itself
using its client ID and client secret, sent using HTTP Basic client
authentication.

The Identity Server therefore checks different things:

1.  **Client authentication:** Is the caller the registered AI Host?
2.  **Authorization code validation:** Is this code valid and associated
    with the correct client and redirect URI?
3.  **PKCE validation:** Does the verifier match the challenge recorded
    for this code?
4.  **Grant and scope rules:** Is this grant permitted, and what scopes
    were granted?

The authorization code represents the user's authorization grant. It
does not replace client authentication.

Conceptual token request:

``` http
POST /oauth2/token
Authorization: Basic <client-credentials>
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&code=...
&redirect_uri=http://localhost:8080/login/oauth2/code/identity-server
&code_verifier=...
```

------------------------------------------------------------------------

## 4. Tokens and their purposes

The Identity Server returns tokens after a successful code exchange.

  -----------------------------------------------------------------------
  Token                   Main purpose            Used by
  ----------------------- ----------------------- -----------------------
  ID Token                Communicates the        AI Host
                          authenticated user's    
                          identity to the OIDC    
                          client                  

  Access Token            Grants access to a      AI Host sends it to MCP
                          protected resource      Server

  Refresh Token           Allows the client to    AI Host sends it to
                          request a replacement   Identity Server
                          access token, subject   
                          to server policy        
  -----------------------------------------------------------------------

### ID Token validation

The AI Host validates the ID Token as part of OIDC login. Important
checks include:

-   Signature
-   Issuer (`iss`)
-   Audience (`aud`)
-   Expiration (`exp`)
-   Nonce, when applicable

The Identity Server signs JWTs using its private signing key. The AI
Host validates the signature using the corresponding public key.

A JWT is signed, not encrypted by default. Its payload can generally be
decoded by anyone who has the token; the signature protects integrity
and proves that it was signed by the holder of the private key.

After successful OIDC processing, Spring Security establishes an
authenticated principal in the AI Host.

### Custom `user_id` claim

The Identity Server's `JwtTokenCustomizerConfig` adds a custom `user_id`
claim:

-   To access tokens for `authorization_code` and `refresh_token`
    grants.
-   To ID Tokens for the authorization-code grant.
-   Client-credentials access tokens receive `token_type=application`
    instead of a user ID.

The Resource Server does not inherently know what the custom `user_id`
claim means. It exposes the claim; our application interprets it.

------------------------------------------------------------------------

## 5. AI Host session and authorized-client storage

### SecurityContext and browser cookie

After successful OIDC login, Spring Security establishes an
`Authentication` and stores the `SecurityContext` through its
security-context persistence mechanism, normally backed by the HTTP
session in this servlet application.

The browser receives a session cookie:

``` text
AIHOSTSESSION=<session-id>
```

Important distinction:

**The cookie contains the session identifier, not the SecurityContext or
the OAuth tokens themselves.**

On a later browser request:

1.  The browser sends the session cookie.
2.  The AI Host uses the session identifier to locate the HTTP session.
3.  Spring Security restores the SecurityContext.
4.  The authenticated principal is available to the request.

The session cookie and the OAuth2 access token serve different purposes:

-   Session cookie: identifies the browser's session with the AI Host.
-   Access token: authorizes the AI Host to call the MCP Resource
    Server.

The browser does not need to receive the MCP access token in this
server-side client architecture.

### What is `OAuth2AuthorizedClient`?

An `OAuth2AuthorizedClient` represents an authorization of an OAuth2
client for a particular principal. It contains:

-   `ClientRegistration`
-   Principal name
-   Access token
-   Refresh token, if issued

It is not the user's complete profile and does not mean "the
authenticated user object."

The `ClientRegistration` describes the OAuth2 client configuration. In
this project:

``` text
registrationId = identity-server
clientId       = secure-order-assistant
```

The registration ID is the AI Host's local identifier for the
configuration. The client ID is the identifier known to the Identity
Server.

Different users share the same client registration, but their
authorized-client records are associated with their respective principal
names.

### OAuth2AuthorizedClientManager

`OAuth2ClientConfig` creates an `OAuth2AuthorizedClientManager` and
configures providers for:

``` java
.authorizationCode()
.refreshToken()
```

Conceptually, when the AI Host needs an authorized client, the manager
uses the client registration ID and authenticated principal to obtain
the correct authorized-client record.

The manager coordinates authorization and, when appropriate,
refresh-token processing.

### Refresh flow

If the access token is expired and a usable refresh token is available,
the AI Host can request a new access token:

``` http
POST /oauth2/token
Authorization: Basic <client-credentials>
Content-Type: application/x-www-form-urlencoded

grant_type=refresh_token
&refresh_token=...
```

On the Identity Server:

-   The request is handled by the token endpoint infrastructure.
-   The refresh-token grant provider validates the refresh token and
    associated authorization.
-   If valid, a new access token is issued.
-   The AI Host's authorized-client management updates the stored
    authorized client.

If the refresh token is expired, invalid or otherwise unusable, the
grant fails, typically with an OAuth2 `invalid_grant` error. This is not
the same as an unauthenticated browser authorization request and does
not mean the token endpoint should redirect to the HTML login page.

The Identity Server's token customizer also adds `user_id` to access
tokens issued through the refresh-token grant.

------------------------------------------------------------------------

## 6. AI Host sends the access token to the MCP Server

The relevant AI Host configuration is in:

-   `OAuth2ClientConfig`
-   `McpOAuth2ClientConfig`

The AI Host connects to the remote MCP server through the modern Spring
AI MCP client integration. The active connection is named `order-server`
and targets `http://localhost:8081`.

The current `McpOAuth2ClientConfig` uses the modern MCP client APIs:

- `McpClientCustomizer<McpClient.SyncBuilder>` customizes the synchronous
  MCP client builder for the `order-server` connection.
- The authenticated Spring Security `Authentication` is placed in an
  `McpTransportContext` and made available to the transport through its
  context provider.
- `McpHttpRequestCustomizer.fromSync(...)` customizes outgoing HTTP
  requests.
- Inside that request customization, the authentication is read from
  the transport context. The `OAuth2AuthorizedClientManager` is called
  with registration ID `identity-server` and that authenticated
  principal.
- The returned `OAuth2AuthorizedClient` supplies the access token. The
  request customizer adds it as the HTTP Bearer credential.

The important relationship is that the OAuth2 manager is given both the
client registration ID and the authenticated principal. This allows the
AI Host to obtain the authorized client associated with the current user,
rather than treating the access token as a global application token.

The outgoing request includes the access token as a Bearer token:

``` http
POST http://localhost:8081/mcp
Authorization: Bearer <access-token>
```

The AI Host's browser session cookie is not the credential used by the
MCP Server. The MCP Server receives and validates the access token
independently. It is a separate security boundary and cannot simply trust
that the AI Host authenticated the browser.

### Modern MCP protocol configuration

Both sides explicitly select the modern protocol. The AI Host connection
uses:

``` properties
spring.ai.mcp.client.streamable-http.connections.order-server.protocol=MODERN
```

The Order MCP Server uses:

``` properties
spring.ai.mcp.server.protocol=MODERN
```

The AI Host connection remains synchronous (`spring.ai.mcp.client.type=SYNC`).
The explicit client protocol setting is important: during the migration,
leaving it unset caused the client to select the legacy transport by
default, even though the server had already been switched to the modern
protocol.

### Restart behaviour and MCP sessions

The MCP server maintains protocol/session state separately from the
AI Host's browser session and OAuth2 authorized-client state. Restarting
the Order MCP Server clears its in-memory MCP session state. The modern
client was tested with the AI Host and Identity Server left running while
only the Order MCP Server was restarted; a subsequent chat request
successfully invoked the remote tools again. A new conversation ID was
also tested successfully.

This verifies recovery for the current local development setup. It does
not mean MCP session state is durable across server restarts; durable
server-side session persistence has not been implemented.

The modern server also reported that `HmacRequestStateCodec` generated a
random per-process key because no key was configured. This is acceptable
for the current single-instance local setup. Revisit the key configuration
if deploying multiple server instances or requiring stable state across
process restarts.

### Cross-user verification

The end-to-end flow was tested with both `user101` and `user102`. Each
user received only their own orders. This validates the current delegated
token flow and the server-side identity/ownership enforcement for those
test cases. The MCP tool does not accept a user ID from the LLM; the
Order MCP Server derives it from the validated access token as described
in the following sections.

------------------------------------------------------------------------

## 7. MCP Resource Server: JWT authentication and scope authorization

### Stateless security

The MCP Server's `SecurityConfig` includes:

``` java
.sessionManagement(session ->
    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
)
```

It does not rely on a browser HTTP session. Each request must carry its
own bearer token.

The configuration also includes:

``` java
.oauth2ResourceServer(oauth2 ->
    oauth2.jwt(Customizer.withDefaults())
)
```

This configures JWT-based Bearer Token authentication.

### JWT validation

The MCP Server properties specify:

``` properties
spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:9000
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:9000/oauth2/jwks
spring.security.oauth2.resourceserver.jwt.audiences=order-mcp-server
```

At a high level, the request processing is:

``` text
HTTP request with Authorization: Bearer <JWT>
                 |
                 v
       Extract Bearer token
                 |
                 v
          Decode JWT
                 |
                 v
       Verify JWT signature
       using Identity Server's
       public key from JWK Set
                 |
                 v
       Validate configured claims
       - issuer
       - expiration/time validity
       - audience
                 |
                 v
       Create authenticated JWT principal
                 |
                 v
       Convert scopes to authorities
                 |
                 v
       Authorization decision
```

The JWK Set can be cached by the JWT infrastructure; the Resource Server
does not necessarily fetch public keys from the Identity Server on every
request.

### Authentication vs authorization

The MCP Server requires:

``` java
.requestMatchers("/mcp")
.hasAuthority("SCOPE_orders.read")
```

Spring Security's default JWT authority conversion maps the
`orders.read` scope to:

``` text
SCOPE_orders.read
```

So:

-   A valid token with `orders.read` can satisfy the configured
    authority requirement.
-   A valid token without `orders.read` can authenticate successfully
    but fail authorization.
-   Authentication failure is normally a `401 Unauthorized`.
-   Authorization failure for an authenticated principal is normally a
    `403 Forbidden`.

A valid signature alone does not grant permission to call every
endpoint.

------------------------------------------------------------------------

## 8. Trusted user identity and order isolation

The MCP Server's `SecurityCurrentUserProvider` obtains the authenticated
principal from the `SecurityContextHolder`.

It expects the principal to be a `Jwt`, then reads the custom claim:

``` java
Object userId = jwt.getClaim("user_id");
```

It verifies that the claim is numeric and returns it as a `Long`.

Conceptually:

``` text
Validated access token
        |
        v
Authenticated JWT principal
        |
        v
SecurityCurrentUserProvider
        |
        v
user_id = 101
        |
        v
Order tool / service
        |
        v
Query restricted to user 101
```

For example, `OrderTools.getMyOrders()` obtains the current user ID from
the trusted security context and passes it to the order service.

The LLM must not supply or override the identity used for data access.

If user101 asks the LLM to retrieve user202's orders, the tool still
derives user101 from the authenticated token. The service should query
only records belonging to user101.

For an order-number lookup, ownership must also be checked. A query
should conceptually constrain both the requested order identifier and
the authenticated user ID:

``` sql
SELECT *
FROM orders
WHERE order_number = ?
  AND user_id = ?;
```

This helps prevent insecure direct object reference (IDOR)
vulnerabilities.

**Security principle:** The LLM can choose a tool and provide business
inputs, but it cannot choose the authenticated user's identity.

------------------------------------------------------------------------

## 9. Authorization Server configuration: what each part does

### Two filter chains

`AuthorizationServerConfig` defines:

**Chain 1 --- Authorization Server endpoints**

-   Ordered first.
-   Matches Authorization Server endpoints using
    `getEndpointsMatcher()`.
-   Configures OAuth2 Authorization Server support.
-   Enables OIDC support.
-   Requires authentication for matched endpoints.
-   Uses an HTML-oriented authentication entry point to redirect
    unauthenticated browser requests to `/login`.

**Chain 2 --- Normal application requests**

-   Ordered second.
-   Acts as the fallback chain.
-   Requires authentication.
-   Enables form login.

The same request is handled by the first matching chain only.

### AuthorizationServerSettings

`AuthorizationServerSettingsConfig` sets:

``` java
.issuer("http://localhost:9000")
```

It defines the issuer identity and Authorization Server endpoint
settings. The issuer is also placed in tokens as the `iss` claim and is
validated by clients/resource servers.

Issuer values must be consistent. If the Identity Server starts issuing
tokens with a different issuer, clients and Resource Servers configured
for the old issuer can reject them.

### RegisteredClient

`RegisteredClientConfig` defines the trusted OAuth2 client:

``` java
RegisteredClient.withId(UUID.randomUUID().toString())
    .clientId("secure-order-assistant")
    .clientSecret(passwordEncoder.encode("dev-secret"))
    .clientAuthenticationMethod(
        ClientAuthenticationMethod.CLIENT_SECRET_BASIC
    )
    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
    .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
    .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
    .redirectUri("http://localhost:8080/login/oauth2/code/identity-server")
    .scope("orders.read")
    .scope(OidcScopes.OPENID)
    .clientSettings(ClientSettings.builder()
        .requireProofKey(true)
        .requireAuthorizationConsent(true)
        .build())
    .build();
```

Two identifiers:

-   `withId(...)`: internal identifier for the registered-client record.
-   `clientId(...)`: OAuth2 client identifier presented by the AI Host.

The registered grant types describe which OAuth2 grant types the client
may use.

The current interactive user login uses Authorization Code with PKCE.
`CLIENT_CREDENTIALS` is also registered, but registration alone does not
mean the project has implemented a separate application-to-application
order workflow.

### Token customization

`JwtTokenCustomizerConfig` customizes token claims:

  -----------------------------------------------------------------------
  Token/grant                         Project customization
  ----------------------------------- -----------------------------------
  Access token --- authorization code `aud=order-mcp-server`, `user_id`

  Access token --- refresh token      `aud=order-mcp-server`, `user_id`

  Access token --- client credentials `aud=order-mcp-server`,
                                      `token_type=application`; no user
                                      ID

  ID Token --- authorization code     `user_id`
  -----------------------------------------------------------------------

The Resource Server validates the audience `order-mcp-server`.

------------------------------------------------------------------------

## 10. Logout, revocation and token expiry

These concepts must not be treated as interchangeable.

### AI Host logout

Ending the AI Host's browser session prevents further use of that
session. It does not automatically guarantee that an already-issued
access token or refresh token has been revoked at the Identity Server.

### Refresh-token revocation

The Identity Server supports an OAuth2 token revocation endpoint.
Revoking a refresh token prevents it from being used to obtain new
access tokens, subject to the server's revocation semantics.

### Existing JWT access token

A self-contained JWT access token may remain acceptable to a Resource
Server until it expires. The Resource Server can validate its signature
and claims locally without checking the Identity Server's current token
state on every request.

Therefore, refresh-token revocation does not necessarily invalidate an
already-issued JWT access token immediately.

Possible strategies include:

-   Short-lived access tokens.
-   Refresh-token revocation.
-   Token introspection where appropriate.
-   A denylist or other online revocation check when immediate
    invalidation is required.

The current project walkthrough did not establish a complete
logout-and-revocation workflow.

------------------------------------------------------------------------

## 11. Production considerations

The current project is a learning implementation. The following areas
need attention before production.

### 11.1 Signing key persistence and rotation

`JwkConfig` currently generates a new RSA key pair at application
startup:

``` java
KeyPair keyPair = generateRsaKey();
```

This is suitable for experimentation, but not stable production
signing-key management.

If the Identity Server restarts and generates a new key pair:

-   New tokens are signed with the new private key.
-   The JWK Set publishes the new public key.
-   Previously issued tokens signed with the old private key may fail
    signature validation if the old public key is no longer available.

Production should use persistent, protected signing keys, such as a
secure keystore or managed KMS/HSM. Key rotation should publish the
necessary old and new public keys during the overlap period so valid
tokens can continue to be verified until they expire.

### 11.2 Client secret management

The current development secret is configured in application
configuration and in the registered client setup:

``` text
dev-secret
```

Do not commit real production secrets to source control or bake them
into application artifacts.

Use a secret manager or protected deployment configuration. Password
encoding protects a stored representation; it is not a substitute for
secure secret distribution and access control.

### 11.3 Persistent authorization data

The current registered-client repository is explicitly:

``` java
new InMemoryRegisteredClientRepository(registeredClient)
```

In-memory authorization and consent services also lose their state when
the process restarts, if those in-memory implementations are used.

Spring Authorization Server provides JDBC-backed implementations for:

-   `RegisteredClientRepository`
-   `OAuth2AuthorizationService`
-   `OAuth2AuthorizationConsentService`

A production deployment should use persistent storage and appropriate
database protection, backups and operational controls.

### 11.4 HTTPS and cookies

Use HTTPS between browser, AI Host, Identity Server and MCP Server in
production.

TLS provides confidentiality, integrity and server authentication for
data in transit, including authorization codes, client credentials,
tokens and session cookies.

Also configure session cookies appropriately, including:

-   `Secure`
-   `HttpOnly`
-   An appropriate `SameSite` policy

Cookie settings must be compatible with the actual browser redirect and
deployment topology.

### 11.5 Other production checks

-   Avoid logging access tokens, refresh tokens, authorization codes or
    client secrets.
-   Keep access-token lifetimes appropriately short and define
    refresh-token policies.
-   Protect administrative and operational endpoints.
-   Use least-privilege scopes and authorities.
-   Validate ownership in the service/data-access layer, not only in the
    LLM prompt or tool description.
-   Use durable user, authorization, consent and signing-key storage.
-   Review CSRF settings in the context of each application's actual
    authentication and browser interaction model. Do not disable CSRF
    indiscriminately in a browser-facing session application.

------------------------------------------------------------------------

## 12. Important Spring components to recognise

You do not need to memorise every class. Recognise these names and their
responsibilities so you can find them when debugging.

  ------------------------------------------------------------------------------------
  Component                            Application             Responsibility
  ------------------------------------ ----------------------- -----------------------
  `SecurityFilterChain`                All three               Defines security
                                                               filters and request
                                                               security rules

  `FilterChainProxy`                   Spring Security         Selects the first
                                                               matching filter chain

  `LoginUrlAuthenticationEntryPoint`   Identity Server         Redirects an
                                                               unauthenticated browser
                                                               request to the login
                                                               page

  `RegisteredClient`                   Identity Server         Describes a trusted
                                                               OAuth2 client and its
                                                               permitted settings

  `AuthorizationServerSettings`        Identity Server         Defines issuer and
                                                               Authorization Server
                                                               endpoint settings

  `OAuth2TokenEndpointFilter`          Identity Server         Processes token
                                                               endpoint requests

  Refresh-token authentication         Identity Server         Validates refresh-token
  provider                                                     grants and issues
                                                               tokens

  `OAuth2AuthorizedClient`             AI Host                 Holds client
                                                               registration, principal
                                                               association and tokens

  `OAuth2AuthorizedClientManager`      AI Host                 Coordinates
                                                               authorized-client
                                                               acquisition and refresh

  `ClientRegistrationRepository`       AI Host                 Supplies OAuth2 client
                                                               registration
                                                               configuration

  `OAuth2AuthorizedClientService`      AI Host                 Loads and saves
                                                               authorized clients

  `BearerTokenAuthenticationFilter`    MCP Server              Extracts Bearer token
                                                               authentication from
                                                               requests

  `JwtDecoder`                         MCP Server              Decodes and validates
                                                               JWTs

  `JwtAuthenticationToken`             MCP Server              Represents
                                                               authenticated JWT-based
                                                               authentication

  `SecurityContextHolder`              AI Host / MCP Server    Makes the current
                                                               request's security
                                                               context available

  `McpClientCustomizer`                AI Host                 Customizes the modern
                                                               MCP client builder

  `McpTransportContext`                AI Host                 Carries transport
                                                               context, including the
                                                               authenticated principal

  `McpHttpRequestCustomizer`           AI Host                 Adds the delegated
                                                               Bearer token to outgoing
                                                               MCP HTTP requests

  `SecurityCurrentUserProvider`        MCP Server              Extracts the
                                                               application's user ID
                                                               from the authenticated
                                                               JWT
  ------------------------------------------------------------------------------------

------------------------------------------------------------------------

## 13. End-to-end flow: one-page revision

``` text
1. Browser opens AI Host
   |
   v
2. AI Host requires authentication
   |
   v
3. Browser is redirected to Identity Server /oauth2/authorize
   |  - client_id
   |  - requested scopes
   |  - redirect_uri
   |  - state
   |  - PKCE code_challenge
   v
4. Identity Server checks its Authorization Server filter chain
   |
   +--> User not authenticated
   |       |
   |       v
   |    Redirect to /login
   |       |
   |       v
   |    Form login through fallback filter chain
   |
   v
5. User approves consent, if required
   |
   v
6. Identity Server redirects with authorization code
   |
   v
7. AI Host sends token request
   |  - authorization code
   |  - code_verifier
   |  - client authentication
   v
8. Identity Server validates request and issues tokens
   |
   +--> ID Token
   +--> Access Token
   +--> Refresh Token
   |
   v
9. AI Host validates ID Token and establishes authenticated principal
   |
   v
10. AI Host saves SecurityContext in HTTP session
    Browser receives AIHOSTSESSION cookie
   |
   v
11. User asks for orders
   |
   v
12. AI Host restores session and identifies principal
   |
   v
13. Authorized-client manager obtains the correct user's authorized client
    |
    +--> Access token usable: use it
    |
    +--> Access token expired and refresh token usable:
           request a new access token from Identity Server
   |
   v
14. AI Host sends Bearer access token to MCP Server
   |
   v
15. MCP Server validates JWT signature and claims
   |
   v
16. MCP Server checks SCOPE_orders.read
   |
   v
17. SecurityCurrentUserProvider extracts user_id from JWT
   |
   v
18. Order tool passes trusted user ID to service
   |
   v
19. Service restricts database query to that user
```

------------------------------------------------------------------------

## 14. Self-check questions

Use these to test understanding without looking at the earlier sections.

1.  Why does the AI Host redirect the browser to the Identity Server?
2.  Why are there two filter chains in the Identity Server?
3.  What is the difference between the authorization code and the access
    token?
4.  What does PKCE protect, and why is the verifier not sent in the
    initial authorization request?
5.  Why does the AI Host authenticate itself during code exchange?
6.  What is the difference between an ID Token and an access token?
7.  What does the browser's `AIHOSTSESSION` cookie contain?
8.  What information does an `OAuth2AuthorizedClient` hold?
9.  How does the AI Host obtain a new access token when the current one
    expires?
10. Why does the MCP Server validate the access token independently?
11. How does `orders.read` become `SCOPE_orders.read`?
12. Why can a valid JWT still receive a 403 response?
13. Why should the LLM not provide the user ID used for order retrieval?
14. Why can a newly generated signing key cause old JWTs to fail
    validation?
15. Why are logout, refresh-token revocation and access-token
    invalidation different?

------------------------------------------------------------------------

## Final mental model

Remember the responsibilities, not just the class names:

-   **Identity Server:** Authenticates the human user, obtains consent
    and issues tokens.
-   **AI Host:** Maintains the browser session, manages the user's
    OAuth2 authorization and sends access tokens to the MCP Server.
-   **MCP Server:** Validates each access token, checks permissions and
    establishes the authenticated JWT principal.
-   **Application service layer:** Uses the trusted user identity to
    restrict access to that user's data.
-   **LLM:** Chooses tools and supplies business inputs; it is not the
    authority for user identity or data ownership.

The central security rule of this project is:

**The user's identity comes from the validated security context, never
from an instruction or identifier supplied by the LLM.**
