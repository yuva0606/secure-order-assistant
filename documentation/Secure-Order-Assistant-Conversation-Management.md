# Secure Order Assistant — Conversation Management & Session Memory

**Revision:** 29 December 2026  
**Purpose:** Project-specific learning notes explaining how conversations are represented, stored, continued, compacted, listed and protected in the Secure Order Assistant.

> **Relationship to the other notes:** `Secure-Order-Assistant-Security-Architecture.md` explains authentication and authorization. `Secure-Order-Assistant-Spring-AI.md` explains ChatClient and remote MCP tool calling. This document focuses on the lifecycle and management of conversations.
>
> **Current-state rule:** These notes reflect the behaviour recorded in the project checkpoint as of 29 December 2026. Check the current source before changing exact APIs or configuration.

---

## 1. What does a conversation mean in this project?

A conversation is a sequence of interactions between a user and the assistant.

For example:

```text
User: Show me my recent orders.
Assistant: You have three recent orders...

User: What is the status of the first one?
Assistant: The first order is currently shipped.
```

The second question depends on information retrieved during the first interaction. The assistant therefore needs access to relevant earlier conversation context.

The AI Host uses Spring AI's **Session Memory API** to manage that context.

The project also provides conversation APIs so a user can:

- List their conversations.
- Retrieve messages from a selected conversation.
- Continue a conversation by sending another chat request with the same conversation ID.
- Delete a conversation, subject to ownership validation.

A separate conversation ID creates a separate conversation history.

---

## 2. ChatClient is not the conversation database

The AI Host creates a `ChatClient` as a Spring bean. It is a reusable application component; it should not be treated as a separate in-memory chat history for each user.

Conversation state is managed through the Session Memory API and the configured session storage.

The project uses:

- `SessionService` for session operations.
- `SessionAdvisors` to connect session memory behaviour to ChatClient calls.
- JDBC-backed session storage.
- H2 as the configured database for the current development setup.

Conceptually:

```text
ChatClient
   |
   | asks for the active session context
   v
Session advisors
   |
   v
SessionService
   |
   v
JDBC-backed session storage
   |
   v
Earlier conversation events
```

The important distinction:

- `ChatClient` coordinates the model interaction.
- The session service manages conversation state.
- The database stores the session data.

This separation allows the same ChatClient bean to serve multiple users and conversations without mixing their histories, provided each request supplies the correct session identifier and ownership checks are enforced.

---

## 3. Session ID and conversation ID

The project receives a `conversationId` with a chat request. It does not use that value alone as the internal session ID.

The AI Host obtains the authenticated user's ID and constructs:

```java
String sessionId = userId + ":" + aiChatRequest.conversationId();
```

For example:

```text
Authenticated user ID: 101
Conversation ID:       order-help-001
Session ID:             101:order-help-001
```

For another user:

```text
Authenticated user ID: 102
Conversation ID:       order-help-001
Session ID:             102:order-help-001
```

Even though both users supplied the same conversation ID, the resulting session IDs are different.

### Why namespace the ID?

It reduces accidental collisions between users. A conversation ID is an identifier, not a secret and not proof of ownership.

**Important:** Namespacing is not a replacement for authorization. The conversation APIs must still verify that the requested session belongs to the authenticated user before returning or deleting its data.

---

## 4. How a chat request uses session memory

The AI Host's `AiChatClientController` performs the following high-level steps:

1. Resolve the authenticated user's ID through the AI Host's current-user abstraction.
2. Combine the user ID and request conversation ID to create the internal session ID.
3. Build a ChatClient prompt containing the user's query.
4. Attach the remote MCP tool callback provider.
5. Supply session-related advisor parameters, including the session ID and metadata.
6. Invoke the ChatClient.
7. Return the assistant's response.

The important session parameter is:

```java
SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY
```

The controller also supplies:

```java
SessionMemoryAdvisor.SESSION_METADATA_CONTEXT_KEY
```

The exact controller code includes other request details; this is a conceptual excerpt.

### What happens during the interaction?

At a high level, the session advisor makes the relevant earlier context available to the model and records the new interaction in the session lifecycle.

```text
Incoming chat request
        |
        v
Controller creates user-namespaced session ID
        |
        v
ChatClient call + session advisor parameters
        |
        v
Session advisor obtains relevant session context
        |
        v
Model interaction (possibly including tool calls)
        |
        v
Assistant response and interaction events
        |
        v
Session service records the turn
```

This is why a follow-up question such as “What is the status of the first one?” can be understood in the context of an earlier order lookup.

The session advisor participates in the model/tool interaction lifecycle; it is not merely a one-time prompt prefix added by the controller.

---

## 5. Session metadata

The project attaches metadata when a conversation session is first created.

The metadata includes:

- `SessionAttributes.PRINCIPAL_NAME`: the authenticated user's ID represented as a string.
- `title`: a title derived from the first user query.

Conceptually:

```json
{
  "principalName": "101",
  "title": "Where is my order?"
}
```

Metadata is useful for describing and organising a session. For example, the conversation list can display a title instead of showing only an opaque ID.

### Metadata is not an authorization mechanism

A stored principal name can help identify the intended owner, but metadata should not be treated as a substitute for checking ownership against the authenticated user.

The application must validate access before exposing or deleting conversation data.

The project also records that existing sessions retain their original metadata; supplying metadata on a later chat request does not automatically rename or update the existing session.

---

## 6. Compaction: keeping long conversations manageable

As a conversation grows, retaining every message in the active model context can become inefficient.

The project configures session compaction using:

- `TurnCountTrigger(3)`
- `WindowCompactionStrategy.lastTurns(2)`
- `ChatModelSummarizer`

### What each part means

**`TurnCountTrigger(3)`**

Defines the configured turn-count trigger for compaction. When the trigger condition is reached, the compaction strategy can run.

**`WindowCompactionStrategy.lastTurns(2)`**

Retains the most recent two turns as the recent conversational window.

**`ChatModelSummarizer`**

Summarizes earlier context so that important information can remain available without keeping every older message in the active window.

Conceptually:

```text
Conversation grows
       |
       v
Configured turn-count trigger is reached
       |
       v
Compaction strategy runs
       |
       +------------------------------+
       |                              |
       v                              v
Older conversation context       Most recent 2 turns
       |                              |
       v                              |
ChatModelSummarizer                   |
       |                              |
       v                              |
Summary of earlier context            |
       |                              |
       +---------------+--------------+
                       |
                       v
              Compacted session context
```

Compaction is a session-management operation. It does not mean that the user-visible conversation has simply been deleted. The purpose is to manage the context used for subsequent model interactions.

The exact stored event history and the context assembled for a model request are related, but they are not necessarily the same representation.

---

## 7. Session events are not all chat messages

One important implementation detail emerged while building conversation-history retrieval.

The session event stream can contain different kinds of events. A compaction event, for example, is a session-management event and does not necessarily carry a normal chat message.

The initial `ConversationController` implementation called:

```java
event.getMessage()
```

before checking whether the event actually contained a message.

That caused this runtime exception:

```text
IllegalStateException:
Event '...' is a COMPACTION event and carries no message
```

### The correction

The controller now checks the event before attempting to read its message:

1. Check `event.hasMessage()`.
2. Check `event.isSynthetic()`.
3. Only then access the message where appropriate.
4. Filter to the intended user/assistant message types for the history response.

The key lesson is:

**Do not assume every session event represents a normal user or assistant chat message.**

A session event model can represent lifecycle and memory-management operations as well as conversational messages. Code that converts events into a user-facing message history must handle those event types deliberately.

---

## 8. Conversation APIs

The AI Host exposes conversation operations through `ConversationController`.

The verified capabilities are:

| Capability | Behaviour |
|---|---|
| List conversations | Returns the authenticated user's conversations |
| Retrieve conversation messages | Returns the selected conversation's message history |
| Delete a conversation | Deletes only after ownership validation |
| Continue a conversation | Send another chat request with the same conversation ID |

The conversation list includes information such as:

- Conversation/session identifier.
- Title.
- Creation timestamp.
- Expiry timestamp.

The message-history operation transforms relevant session events into the response expected by the client. It must skip events that do not carry normal chat messages.

### Explicit conversation creation is deferred

There is currently no separate explicit conversation-creation operation.

A session is created implicitly when the user sends the first chat message with a conversation ID.

The explicit **New Chat** interaction and any API design needed for it will be revisited during React frontend integration.

This is intentional; it is not a missing implementation step for the current backend phase.

---

## 9. Conversation ownership and user isolation

A conversation ID must never be treated as an authorization credential.

A user may know or guess another conversation's ID. That must not allow them to retrieve or delete it.

The AI Host therefore validates ownership before:

- Returning conversation messages.
- Deleting a conversation.

The application rejects attempts to access another user's conversation.

There are two related protections:

1. **Session ID namespacing** separates internal session IDs by authenticated user.
2. **Ownership validation** checks whether the authenticated user is allowed to perform the requested operation.

Both are important. The first reduces collisions; the second is the actual access-control check.

The security architecture document covers the broader authentication and authorization model.

---

## 10. Expired-session cleanup

The project includes a global expired-session deletion operation.

This is intentional cleanup functionality. It is different from a user deleting one of their own conversations.

Keep the responsibilities separate:

- User-facing conversation deletion must validate ownership.
- Expired-session cleanup is a global lifecycle/maintenance operation.

Before production use, review how the global cleanup operation is exposed, who can invoke it, and whether it should run through a scheduled maintenance mechanism.

Do not confuse this global cleanup operation with a missing per-user ownership check.

---

## 11. Verified behaviour

The following behaviour was recorded as tested:

- A chat request creates a session implicitly when the user sends the first message.
- Reusing the same conversation ID continues the existing conversation.
- A follow-up question can use earlier order information from that conversation.
- The assistant can summarise earlier questions in the same conversation.
- A different conversation ID produces a separate conversation history.
- Session metadata includes the authenticated principal name and a title.
- The conversation list returns conversation identifiers, titles, creation timestamps and expiry timestamps.
- Conversation message retrieval works after correcting the handling of compaction events.
- Users can list their own conversations and retrieve their messages.
- Ownership is checked before history retrieval and deletion.
- Attempts to access another user's conversation are rejected.
- Conversation-related controller tests were added and exercised.

Explicit conversation creation remains deferred until React integration.

---

## 12. Self-check questions

Try answering these without looking at the earlier sections:

1. Why doesn't the ChatClient itself represent a user's conversation history?
2. Which component manages session state?
3. Why does the project prefix the conversation ID with the authenticated user ID?
4. Why is session ID namespacing not enough to enforce ownership?
5. What is the purpose of session metadata?
6. Why should metadata not be treated as an authorization mechanism?
7. What problem does compaction solve?
8. What are the responsibilities of `TurnCountTrigger`, `WindowCompactionStrategy` and `ChatModelSummarizer`?
9. Why can a compaction event cause `SessionEvent.getMessage()` to throw an exception?
10. Why must the controller check `hasMessage()` before accessing the message?
11. Why is explicit conversation creation deferred?
12. What is the difference between deleting one conversation and global expired-session cleanup?

---

## Final mental model

- **Conversation ID:** The identifier supplied for a conversation.
- **Internal session ID:** The user-namespaced identifier used by the AI Host.
- **SessionService:** Manages session operations.
- **SessionAdvisors:** Connect session context and turn lifecycle to ChatClient interactions.
- **JDBC-backed storage:** Stores session state and events.
- **Compaction:** Manages older context as a conversation grows.
- **ConversationController:** Lists conversations, retrieves message history and handles deletion with ownership checks.
- **Authenticated user:** Determines which conversation data the caller may access.

**A conversation ID tells the application which conversation is being referenced. The authenticated user and ownership checks determine whether that user is allowed to access it.**
