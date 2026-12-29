# Secure Order Assistant — React Frontend Plan

**Status:** Active implementation plan — environment, Vite scaffold and initial dark UI completed  
**Created:** 29 December 2026  
**Purpose:** Keep implementation focused while learning React concepts as they become necessary.

## 1. Goal

Build a React frontend for the existing Secure Order Assistant. An authenticated user should be able to sign in/out, start a chat, ask questions about their own orders, browse previous conversations, load a conversation, and continue it.

The initial product scope remains **read-only order retrieval**. Order cancellation and other state-changing order operations are out of scope.

## 2. Architecture and security boundaries

The browser communicates with the **AI Host only**.

| Application | Local address | Responsibility |
|---|---|---|
| React UI | `http://localhost:5173` | Browser interface (Vite development default) |
| AI Host | `http://localhost:8080` | Browser-facing backend, session and chat/conversation APIs |
| Identity Server | `http://localhost:9000` | OIDC login and token issuer |
| Order MCP Server | `http://localhost:8081` | Backend-to-backend MCP server; never called directly by React |

Request path:

```text
React browser -- AI Host session cookie --> AI Host
                                             |
                                             | MCP + delegated user access token
                                             v
                                      Order MCP Server

Identity Server provides OIDC login and tokens used by the AI Host.
```

Security rules:
1. React must never receive, store, or forward MCP access/refresh tokens.
2. Do not trust a frontend-supplied user ID for authorization.
3. The AI Host session cookie authenticates browser requests to the AI Host.
4. The MCP Server continues deriving user identity from its validated access token.
5. Conversation IDs are identifiers, not authorization credentials; backend ownership checks remain authoritative.
6. Review CSRF protection for cookie-authenticated state-changing requests before treating the flow as production-ready.

## 3. Learning approach

Use an AI-assisted implementation workflow: the assistant handles most frontend coding, while the learner focuses on understanding the concepts, architecture, trade-offs, security and runtime behaviour well enough to explain the implementation independently in interviews.

**Learning loop:** Understand the goal and design → AI implements → Review the code and reasoning → Test → Inspect internals → Take notes and practise explaining → Move forward.

Working rules:
- Implement one feature or cohesive milestone at a time; avoid generating the entire application in one pass.
- Before or alongside each implementation, explain what is being built, why the approach is suitable, and how it works internally.
- Explain relevant internals: React rendering, state updates, component/data flow, effects, browser requests, JavaScript runtime behaviour and security boundaries.
- Discuss meaningful alternatives and why they were not selected; avoid unnecessary theoretical detours.
- The learner reviews the changes, runs the application and asks questions. Do not treat generated code as understood merely because it works.
- Test each milestone before moving forward.
- Add concepts, project examples, common confusions and interview revision prompts to `documentation/frontend/Secure-Order-Assistant-React-Learning-Notes.md`.
- Include interview-style questions after significant concepts so the learner can practise explaining them without relying on the code in front of them.
- Investigate rabbit holes immediately only when they block the current task or affect security/correctness. Otherwise, park them.
- Use a Git feature branch for implementation and submit changes for review before merging into `main`.

## 4. Initial technology choices

- React + JavaScript
- Vite
- React Router, introduced when routing is needed
- Fetch API for AI Host requests
- Plain CSS initially

Do not add Redux, Zustand, TypeScript, a component library, or other dependencies at the start. Reassess only when a concrete requirement justifies them.

## 5. Milestones

### Milestone 0 — Environment and setup (completed)
- [x] Check Node.js and npm versions (office laptop: Node.js `v24.24.0`, npm `11.21.3`).
- [x] Inspect the existing monorepo root.
- [x] Create `frontend/` using Vite's React JavaScript template.
- [x] Install the generated dependencies and run the starter application successfully.
- [x] Publish the initial frontend scaffold to `main`.
- [x] Create the initial dark-themed assistant UI on `feature/react-frontend`.

The current scaffold uses React `19.3.1`, React DOM `19.3.1`, Vite `8.4.5` and Oxlint `1.98.0` as recorded in `frontend/package.json`.

**Learn:** Node.js vs npm, Vite, `package.json`, npm scripts, `index.html`, JSX, `main.jsx`, `App.jsx`, React mounting.

**Exit condition:** The app runs locally, and we can explain how the browser loads and mounts it.

### Milestone 1 — Structure and layout (in progress)
- [x] Create the initial assistant page layout and dark visual theme.
- [x] Extract the sidebar and shared icon into separate components.
- [ ] Continue splitting meaningful UI areas into components where it improves clarity.
- [x] Add responsive CSS for the initial layout.

**Learn:** Components, JSX, composition, props, one-way data flow, CSS organisation.

**Exit condition:** A static assistant layout renders and its component tree is understandable.

### Milestone 2 — Local chat interaction
- [ ] Build the message area.
- [ ] Add a message input and send button.
- [ ] Display submitted messages locally before backend integration.

**Learn:** `useState`, render cycles, event handling, controlled inputs, state ownership, lists, keys, conditional rendering.

**Exit condition:** A message can be typed and displayed without a backend call.

### Milestone 3 — Connect chat to AI Host
- [ ] Inspect the current `POST /api/ai/chat` controller and DTOs.
- [ ] Confirm the exact request/response contract and conversation ID behaviour.
- [ ] Send requests with Fetch and the required browser credentials.
- [ ] Render assistant responses.
- [ ] Handle loading, failures and duplicate submissions.

**Learn:** HTTP, Fetch, promises, `async`/`await`, `try`/`catch`, effects where appropriate, CORS, cookies, same-origin policy.

**Exit condition:** React sends a message to the AI Host and displays the response; the browser never handles MCP tokens.

### Milestone 4 — Conversation sidebar
- [ ] Inspect `GET /api/conversations` and its DTOs.
- [ ] Fetch and display the authenticated user's conversations.
- [ ] Handle loading, empty and error states.
- [ ] Refresh the list after a new conversation is created by its first message.

**Learn:** Data fetching, effects, state ownership, rendering collections, stable keys.

**Exit condition:** Sidebar displays conversations returned by the AI Host.

### Milestone 5 — Load and continue conversations
- [ ] Inspect `GET /api/conversations/{conversationId}/messages`.
- [ ] Load messages when a conversation is selected.
- [ ] Send follow-up messages with the selected conversation ID.
- [ ] Prevent stale responses from overwriting the currently selected conversation.

**Learn:** State transitions, effect dependencies, race conditions, component boundaries.

**Exit condition:** Conversations can be switched and continued independently.

### Milestone 6 — New Chat
- [ ] Add a New Chat interaction.
- [ ] Represent a blank, not-yet-created conversation in UI state.
- [ ] Initially use the existing implicit session creation on first message.
- [ ] Update the sidebar after the first message creates the session.

**Learn:** State modelling, identifiers, empty states, coordinating UI state.

**Exit condition:** New Chat starts a clean conversation without mixing histories.

### Milestone 7 — Login and logout
- [ ] Inspect current AI Host login/logout routes and security configuration.
- [ ] Add login/logout UI.
- [ ] Handle unauthenticated responses and OIDC redirects.
- [ ] Verify cookie behaviour between Vite and AI Host origins.
- [ ] Review CSRF requirements for cookie-authenticated state-changing requests.

**Learn:** Redirects, OIDC concepts, session cookies, Fetch credentials, CORS, CSRF, authentication vs authorisation.

**Exit condition:** User can sign in, use the UI under the session, and sign out safely.

### Milestone 8 — Usability and resilience
- [ ] Add Markdown rendering if required.
- [ ] Improve loading indicators and errors.
- [ ] Handle empty conversations and long messages.
- [ ] Add responsive layout and accessibility basics.
- [ ] Verify keyboard and focus behaviour.

**Learn:** Reusable components, accessibility, safe Markdown rendering, UI state design.

**Exit condition:** Main user journey works beyond the happy path.

### Milestone 9 — End-to-end verification
- [ ] Verify login/logout.
- [ ] Verify chat, continuation, listing and history retrieval.
- [ ] Verify user isolation across different users.
- [ ] Verify no MCP access tokens are exposed to browser code or network responses.
- [ ] Test session expiry and relevant error paths.
- [ ] Record known limitations.

**Exit condition:** Frontend works with all three backend applications while preserving their security boundaries.

## 6. Known API integration points

The current project checkpoint confirms:

| Capability | Endpoint | Notes |
|---|---|---|
| Send chat | `POST /api/ai/chat` | Inspect exact DTO contract before use |
| List conversations | `GET /api/conversations` | Populate sidebar |
| Retrieve messages | `GET /api/conversations/{conversationId}/messages` | Load selected history |
| Delete conversation | Route exists in `ConversationController` | Verify exact route and contract in source before adding UI |

Do not guess DTO fields, response shapes, HTTP statuses, error formats, or the delete route. Inspect current backend source before implementing each integration.

**New Chat note:** Explicit conversation creation is not currently implemented. The first chat request creates a session implicitly. Start with that behaviour; add a dedicated endpoint only if the UI or product requirements justify it.

## 7. Rabbit-hole control

- **Blocking:** Investigate now if the current feature cannot be implemented or understood correctly without it.
- **Important but not blocking:** Add it to the parking lot and schedule a focused review.
- **Out of scope:** Record briefly; do not implement during this phase.
- Promote a parked topic immediately if it reveals a real security issue.

### Parking lot

| Topic | Revisit when |
|---|---|
| Deep reconciliation/rendering internals | State/render behaviour becomes confusing |
| Advanced hooks and custom hooks | First chat flow works |
| Context API vs state libraries | Shared state or prop passing becomes cumbersome |
| React performance/memoisation | A real performance issue is measured |
| TypeScript | Reassess after JavaScript version works |
| UI component libraries | Basic layout and CSS are understood |
| Frontend automated testing | Core components and flows stabilise |
| Deployment and hosting | Local end-to-end flow is stable |
| Backend CSRF/logout hardening | Before production-ready authentication |

## 8. React learning notes

Maintain `documentation/frontend/Secure-Order-Assistant-React-Learning-Notes.md`. For each concept, capture:

1. **Problem:** What were we trying to solve?
2. **Concept:** Which React/browser concept applies?
3. **How it works:** Relevant internals.
4. **Implementation:** A small example from this project.
5. **Common confusion:** What is easy to misunderstand?
6. **Revision prompt:** One question to test understanding later.

Keep notes focused on concepts and reasoning, not a line-by-line copy of the application.

## 9. Target repository structure

```text
secure-order-assistant/
├── ai-host/                      # AI Host
├── identity-server/              # Identity Server
├── order-mcp-server/             # Order MCP Server
├── frontend/
│   └── src/
│       ├── components/
│       │   ├── common/
│       │   └── sidebar/
│       └── App.jsx
├── documentation/
│   ├── frontend/
│   │   └── Secure-Order-Assistant-React-Learning-Notes.md
│   ├── Secure-Order-Assistant-Project-Checkpoint.md
│   └── ...backend learning notes
└── README.md
```

This is a target, not an instruction to move existing files. Inspect the actual repository layout first.

## 10. Scope boundaries

**Included:** React fundamentals needed for this product, chat UI, conversation history, AI Host integration, browser login/logout, loading/error/empty states, basic accessibility and security verification.

**Excluded unless separately agreed:** Order cancellation/refunds, direct React-to-MCP calls, browser-visible OAuth tokens, replacing the Spring AI backend, rebuilding working backend features, unnecessary libraries, and production deployment before local integration is stable.

## 11. Session close-out

At the end of each meaningful session:
- Mark completed checklist items.
- Record decisions and unresolved questions.
- Update React learning notes.
- Update the project checkpoint if architecture, API contracts, security behaviour or verified functionality changes.
- State the next single task.

**Starting point:** Milestone 1 — continue extracting the UI into meaningful components, then implement local chat interaction.
