# React Learning Notes

These notes capture the React and browser concepts used while building the Secure Order Assistant. They focus on understanding and explaining decisions, not reproducing the application line by line.

## How to use these notes

For each topic, record:
1. The problem the application needed to solve.
2. The underlying concept.
3. How the concept works at runtime.
4. A small example from this project.
5. Common misunderstandings and trade-offs.
6. A revision question to answer without looking at the notes.

Update these notes as implementation is verified. If behaviour has not yet been tested, label it as an expectation rather than a verified result.

## Topic index

- [Component architecture and composition](#1-component-architecture-and-composition)
- [Props and one-way data flow](#2-props-and-one-way-data-flow)

## 1. Component architecture and composition

### Problem

The initial assistant page was implemented in one `App.jsx` file. As the interface grows, keeping navigation, chat content, message rendering and shared UI elements together would make the file harder to understand and change.

### Concept

A React component is a JavaScript function (or class) that describes a part of the user interface. Components can be composed: a parent component renders smaller child components to form a larger interface.

The component tree describes the UI hierarchy. It is not the same thing as the DOM tree, although React uses the component descriptions to update the DOM.

### Current project example

The first extraction creates these reusable units:

```text
App
├── Sidebar
│   └── Icon
└── Chat workspace
    ├── Icon
    ├── WelcomePanel
    │   └── SuggestionCard
    └── MessageComposer
```

- `App` owns the overall page composition.
- `Sidebar` owns the navigation and account area.
- `Icon` centralises the inline SVG rendering used by multiple parts of the UI.
- The sidebar receives no props yet; its content is currently static.

### JSX, React elements and DOM elements

JSX is a JavaScript syntax extension that lets us describe UI using HTML-like syntax. It is not HTML: browsers do not execute JSX directly. The build tool transforms JSX into JavaScript using the React JSX runtime.

For example:

```jsx
const element = <h1>Hello React</h1>
```

Conceptually, the transformed code creates a React element describing an `h1` with text content. With the modern automatic JSX runtime, the generated call is typically to a function such as `jsx` from React's JSX runtime; older/classic JSX transformation used `React.createElement`.

A React element is a lightweight JavaScript description of what should be rendered. It is not an actual browser DOM node. A DOM element is an object in the browser's Document Object Model and exposes browser APIs such as `classList`, `getAttribute` and event-listener methods.

| React element | DOM element |
|---|---|
| JavaScript description of UI | Actual browser DOM object |
| Produced from JSX/React APIs | Managed in the browser document |
| Does not itself appear on screen | Represents a node in the document |

### How rendering works

1. The browser loads `index.html`, including the root DOM container.
2. `main.jsx` calls `createRoot(document.getElementById('root'))` to create a React root.
3. The root's `render()` call gives React the application element, `<App />`.
4. React processes the component tree. Component functions return React elements describing the next UI.
5. React reconciles the new description with the previous tree to determine what needs to change.
6. During the commit phase, React applies the required changes to the browser DOM.

### Render phase and commit phase

React's update work can be understood in two broad phases:

| Phase | Responsibility |
|---|---|
| Render phase | Calls components as needed and calculates the next UI; reconciliation determines how it relates to the previous tree. |
| Commit phase | Applies the completed update to the host environment, such as making the necessary DOM changes. |

Rendering does not necessarily mean that the DOM changes. React may calculate the next UI and find that no DOM mutation is needed. Render work may also be repeated or abandoned, so component rendering should be kept pure: do not perform side effects such as network requests or manual DOM mutations during render.

### Reconciliation

When props or state change, React calculates a new description of the UI and reconciles it with the previous one. It uses information such as element type, position in the tree and keys for list items to decide whether to preserve, update, or replace parts of the tree.

React does not simply compare two complete HTML strings, nor does every update rebuild the entire webpage. The commit phase applies the changes React determined were necessary.

### Why extract the Sidebar?

- It gives navigation a clear responsibility and boundary.
- It keeps the top-level `App` focused on composing the page.
- It creates a natural place to add conversation-list behaviour later.
- It makes the component easier to inspect and test independently.

### Alternatives and trade-offs

- **Keep everything in App:** simplest for a tiny prototype, but the top-level file grows as features are added.
- **Split every small element into a file immediately:** can create needless indirection before responsibilities are clear.
- **Current approach:** extract meaningful areas such as the sidebar and chat workspace, and extract smaller components when reuse or complexity justifies it.

### Common confusion

A component is not automatically a separate page, process, or DOM node. It is a unit of UI composition. A component can return one element, several elements via a fragment, or `null`.

A component function is not permanently converted into a DOM element. React may call it again when it needs to calculate a new UI description.

### Interview-ready explanation: How React renders a component

> React components are JavaScript functions that describe the UI using JSX. JSX is transformed into JavaScript that creates React elements. These elements describe the expected UI but are not actual DOM elements. React processes the component tree and calculates the next UI. During reconciliation, it determines what changes are necessary. During the commit phase, it applies those changes to the actual DOM.

### Revision questions

1. Why is JSX not HTML, even though it looks similar?
2. What is the difference between a React element and a DOM element?
3. What happens when `createRoot(...).render(<App />)` is called?
4. What is the difference between the render and commit phases?
5. Why doesn't React recreate the entire webpage after every state update?
6. Why should component rendering be kept pure?

## 2. Props and one-way data flow

### Problem

A component often needs information from the component that renders it. For example, each suggestion card needs its own title, description and icon. Passing those values as inputs allows one component implementation to display different data.

### Concept

Props (short for properties) are inputs passed from a parent component to a child component. They allow a parent to configure a child without the child needing to know where the data originated.

Data flow in ordinary React component composition is top-down: parents pass values to children through props. A child should treat props as read-only and should not mutate the props object or the values it receives.

### Current project examples

**1. SuggestionCard receives a suggestion object**

In `App.jsx`, `WelcomePanel` maps over the suggestions and renders a card:

```jsx
{suggestions.map((suggestion) => (
  <SuggestionCard
    key={suggestion.title}
    suggestion={suggestion}
  />
))}
```

The child receives that object:

```jsx
function SuggestionCard({ suggestion }) {
  return <strong>{suggestion.title}</strong>
}
```

The JSX attribute `suggestion={suggestion}` passes the value as a prop. The child parameter destructuring `{ suggestion }` extracts that property from the props object. The right-hand `suggestion` is the variable in the parent scope; the left-hand `suggestion` is the prop name.

**2. Icon receives configuration props**

`Sidebar.jsx` uses:

```jsx
<Icon name="package" size={21} />
```

The `Icon` component receives `name` and `size`. Its default parameter value, `size = 20`, is used when the parent does not provide a size.

### Props and JavaScript function arguments

A useful analogy is a Java method receiving parameters:

```java
displayMessages(messages);
```

In React, the parent supplies component inputs through JSX attributes:

```jsx
<MessageList messages={messages} />
```

This is an analogy for passing data, not a claim that React components and Java methods have identical runtime behaviour.

### One-way data flow

The parent passes data down to the child:

```text
Parent component
      |
      | props
      v
Child component
```

The child can use those props to render UI. If the child needs to communicate an event back to the parent, a common pattern is for the parent to pass a callback function as a prop. The child calls the callback; the parent remains responsible for updating its own state. We will study this with state and event handling later.

### Props versus state

- **Props:** inputs provided by a parent; the receiving component treats them as read-only.
- **State:** data a component (or a state-owning component) manages over time; updating state can trigger a render.

Do not change a prop directly to try to update the parent. Use an event callback or an appropriate shared-state design.

### Common confusion

- Destructuring `({ suggestion })` is JavaScript syntax, not a special React feature.
- The prop name is `suggestion`; the value comes from the parent expression on the right side of the JSX attribute.
- Props are read-only from the child's perspective. A child should not mutate an object or array received through props.
- Passing a callback as a prop is still data flowing from parent to child; invoking it lets the child notify the parent that an event occurred.

### Revision questions

1. How does a parent pass a value to a child?
2. In `<Icon name="package" size={21} />`, which props are supplied?
3. What does `function SuggestionCard({ suggestion })` mean in JavaScript?
4. Why are props treated as read-only?
5. How can a child notify its parent that a user clicked a button?
6. What is the difference between props and state?


### Learning checkpoint: learner explanations

The following explanations were reviewed and are correct:

1. **Passing a prop:** `<SuggestionCard suggestion={suggestion} />` passes the value held by the parent's `suggestion` variable as a prop named `suggestion`.
2. **Destructuring:** `function SuggestionCard({ suggestion })` destructures the props object and assigns its `suggestion` property to a local parameter variable.
3. **Why not mutate props:** Props are read-only inputs. Mutating them would undermine predictable, top-down data flow. If a child needs to request a change, it can invoke a callback supplied by the parent; the owner of the state performs the update.
4. **Child-to-parent notification:** The parent can pass a function such as `onConversationSelect` to `Sidebar`. The sidebar invokes it when a conversation is selected. The function is passed down; the event notification travels back by invoking that callback.
5. **Default parameter:** In `function Icon({ name, size = 20 })`, JavaScript uses `20` when the `size` property is `undefined`. A supplied value such as `21` is used instead.

**Important precision:** One-way data flow does not mean that a child can never communicate with a parent. It means data and state ownership flow down through props; callbacks provide a controlled way for children to notify parents about events.


## 3. State and the useState Hook

### Problem

The message composer needs to remember what the user has typed. A normal JavaScript variable is not enough: changing it does not tell React that the UI needs to be recalculated.

### Concept

State is data that React preserves between renders for a component. When state is updated through its setter, React schedules an update and may render the component again.

A component's local variables are recreated whenever its function runs. State is different: React stores it as part of the component's identity in the rendered tree and makes the current state value available to the component on each render.

### useState return value

`useState(initialValue)` returns an array containing two values:

1. The current state value for this render.
2. A setter function used to request an update to that state.

JavaScript array destructuring commonly extracts these values:

```jsx
const [message, setMessage] = useState('');
```

Here, `message` is the state snapshot for the current render, and `setMessage` is the function used to request a new value.

### What happens when state is updated?

```jsx
import { useState } from 'react';

function MessageComposer() {
  const [message, setMessage] = useState('');

  return (
    <input
      value={message}
      onChange={(event) => setMessage(event.target.value)}
    />
  );
}
```

1. The first render receives the initial state, an empty string.
2. The input's `onChange` handler runs when the user types.
3. `event.target.value` reads the input's current text.
4. `setMessage(...)` asks React to update the state.
5. React schedules a render. When the component runs again, it receives the updated state value.
6. React reconciles the resulting UI and commits any required DOM changes.

Calling the setter does not immediately change the `message` variable in the currently executing function. That variable belongs to the current render's snapshot. The next render receives the new state value.

### Why ordinary variables are different

A local variable is created again when the component function executes. Changing it neither informs React nor schedules a render:

```jsx
function Example() {
  let count = 0;

  function increment() {
    count += 1;
  }

  return <button onClick={increment}>Count: {count}</button>;
}
```

This is not a working state implementation. React does not monitor every JavaScript variable. Use state when a value must persist between renders and changes to it should update the UI.

### State identity and persistence

React associates hook state with a component's identity and position in the rendered tree. During a later render of that same component identity, React retrieves the state associated with its hook call rather than reinitialising it from the initial value.

This is why the state survives repeated calls to the component function. Component identity, tree position, keys and consistent Hook call order matter; changing component identity can cause its state to be reset.

### State is a snapshot

Each render receives its own state snapshot. For example:

```jsx
function handleClick() {
  setCount(count + 1);
  console.log(count);
}
```

The log reads the `count` value from the currently executing render. Calling the setter requests a future render; it does not rewrite that render's local binding.

### Updating arrays and objects immutably

Treat objects and arrays stored in state as read-only. Do not mutate the existing value and pass the same reference back:

```jsx
// Avoid: mutates the existing array
messages.push(newMessage);
setMessages(messages);
```

Instead, create a new array:

```jsx
setMessages([...messages, newMessage]);
```

The spread syntax copies the existing array's elements into a new array and adds the new message. The new reference makes the state update explicit and supports React's change detection and predictable rendering.

### Direct value versus functional updater

These two forms are both valid, but they solve slightly different situations:

```jsx
setCount(count + 1);
```

This calculates the next value using the `count` snapshot from the current render.

```jsx
setCount(previousCount => previousCount + 1);
```

This passes an updater function. React supplies the pending previous state value when it processes the update. Prefer this form when the next state depends on the previous state, especially when multiple updates may be queued:

```jsx
setCount(previousCount => previousCount + 1);
setCount(previousCount => previousCount + 1);
setCount(previousCount => previousCount + 1);
```

Each updater is applied to the pending result of the previous update. By contrast, writing `setCount(count + 1)` repeatedly in one event handler can calculate the same value multiple times from the same render snapshot.

### Props versus state: recap

- Props are inputs received from a parent and should be treated as read-only.
- State is data React preserves for a component between renders.
- Updating state through its setter schedules a render.
- A parent can own state and pass its current value and callbacks to children through props.

### Learner checkpoint

The learner's explanations were reviewed:

1. **Ordinary variables:** Correct. React does not track arbitrary JavaScript variables, so changing one does not schedule a React render. Use state when a changing value must drive the UI.
2. **Return value:** Correct. `useState` returns an array containing the current state value and a setter function.
3. **Setter timing:** Correct. Calling the setter does not mutate the variable in the currently executing render. React schedules an update; a subsequent render receives the updated value.
4. **Persistence:** Correct at a high level. More precisely, React stores hook state against the component's identity in the tree and restores it for subsequent renders. Ordinary local variables are recreated each time the component function runs.
5. **Immutability:** Correct. Do not mutate the existing state array or object. Create a new value and pass it to the setter. Calling a setter with the same already-mutated reference is not a reliable way to tell React about the change.
6. **Functional updater:** Correct. `setCount(count + 1)` computes a value from the current render's `count` snapshot. `setCount(previousCount => previousCount + 1)` computes from the pending previous state supplied by React. Use the functional form when the next value depends on the previous one.

### Revision questions

1. Why doesn't changing an ordinary JavaScript variable automatically update the React UI?
2. What exactly does `useState()` return?
3. Does calling a state setter immediately change the state variable in the currently executing component function?
4. How does React preserve state between renders?
5. Why should we avoid mutating an array or object stored in state?
6. When should we use the functional updater form of a state setter?


### Learning checkpoint: state ownership and message composer

The learner's explanations were reviewed:

1. **State ownership:** Correct. Both the composer and message display need access to the messages, so the state is owned by their common parent, `App`. This is called lifting state up. More precisely, the composer needs the draft `message` value and setter callback, while the message display needs the submitted `messages` collection.
2. **Callback props:** Correct. `App` passes `setMessage` as the `onMessageChange` prop. The composer calls it from the input's `onChange` handler with `event.target.value`. The child does not need to own the state to request an update.
3. **Immutable updates:** Correct. We create a new array rather than mutating the existing state array. This keeps state updates predictable and gives React a new reference to work with.

**Important distinction: direct value versus functional updater**

This is also a valid update:

```jsx
setMessages([...messages, { id: crypto.randomUUID(), content }]);
```

It creates a new array using the `messages` snapshot from the current render. For a simple single update in this submit handler, it would normally work.

The implemented version is:

```jsx
setMessages(previousMessages => [
  ...previousMessages,
  { id: crypto.randomUUID(), content },
]);
```

Here React supplies the pending previous state to the updater. This is the safer and more robust choice whenever the next state depends on the previous state, particularly when multiple updates may be queued before another render. It avoids calculating from a potentially stale render snapshot.

**Key takeaway:** Both forms are immutable. The difference is not immutability; it is where the previous value comes from. The direct form uses the current render's `messages` snapshot, while the functional form receives the pending previous state from React.


## 4. Side Effects and the useEffect Hook

### Why effects are separate from rendering

A component render should calculate and return a description of the UI from its current props and state. Rendering should be kept pure: it should not directly perform operations that interact with external systems.

A side effect is an operation outside the component's rendering calculation, such as:
- Fetching data from a backend.
- Starting a timer.
- Registering a browser event listener.
- Subscribing to an external data source or opening a WebSocket.

If a component starts a fetch directly in its function body, every render can start another request. If the response updates state, that update causes another render, which can start yet another request. This can lead to repeated requests or a loop.

Not every API request must automatically be placed in an effect. Effects are appropriate when synchronizing with an external system as a consequence of the component being rendered or of reactive values changing. A request caused directly by a user action can often be initiated in that event handler instead.

### What useEffect does

`useEffect` lets a component synchronize with an external system. It accepts a setup function and, optionally, a dependency array:

```jsx
useEffect(() => {
  // setup / synchronization work
  return () => {
    // optional cleanup
  };
}, [dependency]);
```

The setup function runs after React commits the render. It may return a cleanup function. It should not itself be declared `async`, because an async function returns a Promise, whereas React expects either no return value or a cleanup function.

### Dependency array behaviour

| Form | Behaviour |
|---|---|
| `useEffect(setup)` | Runs after every commit of this component. |
| `useEffect(setup, [])` | Runs after the initial mount. In development Strict Mode, React may perform an extra setup-and-cleanup cycle to help find bugs. |
| `useEffect(setup, [value])` | Runs after the initial mount and again after commits where `value` changed. |

React compares dependency values with `Object.is`. If a dependency has not changed, the effect is not re-run because of that dependency.

### Cleanup lifecycle

An effect may return a cleanup function:

```jsx
useEffect(() => {
  const timer = setInterval(() => {
    console.log('Timer running');
  }, 1000);

  return () => {
    clearInterval(timer);
  };
}, []);
```

React runs cleanup:
1. Before running the effect setup again after a dependency change.
2. When the component is removed (unmounted).

For an effect with an empty dependency array, cleanup normally runs when the component unmounts; in development Strict Mode, React also runs an extra cleanup as part of its additional setup-and-cleanup check.

Cleanup is used to release resources or undo the setup, such as clearing timers, removing event listeners, or closing subscriptions.

### Fetching data from an effect

An effect callback should not be declared `async`. Instead, define and invoke an async function inside it:

```jsx
useEffect(() => {
  async function loadConversations() {
    const response = await fetch('/api/conversations');
    const data = await response.json();
    setConversations(data);
  }

  loadConversations();
}, []);
```

The async function returns a Promise, but it is not the effect callback's return value. The effect callback itself returns nothing here.

This is a basic illustration, not production-ready request handling. A real implementation should handle HTTP errors, loading and error states, and stale or in-flight requests when the component unmounts or dependencies change.

### Common mistakes and precision

- **Do not fetch directly in the component body** when the request is intended to synchronize with component rendering; doing so can repeat on every render.
- **Do not say every API request must use useEffect.** Requests initiated by a specific user event can belong in that event handler.
- **Do not declare the effect callback async.** React expects an optional cleanup function, not a Promise.
- **Do not use an effect for every derived value.** If a value can be calculated from current props or state during render, calculate it there rather than storing a duplicate value and synchronizing it with an effect.
- **Do not assume an empty dependency array means exactly one setup in every development environment.** Strict Mode can run an extra setup/cleanup cycle in development.

### Learner checkpoint

The learner's explanations were reviewed:

1. **Side effect:** Correct. It is an operation outside the component's render calculation. API calls and timers are examples.
2. **API request in component body:** The core idea is correct: an effect is appropriate for a request that should happen as part of synchronizing the component with an external system. Precision: not every request must be in an effect; a request caused by a user event can be started from that event handler.
3. **No dependency array versus empty array:** Correct. Without a dependency array, the effect runs after every commit. With an empty array, it runs after the initial mount, with the development Strict Mode caveat above.
4. **Dependency change:** Correct. If a dependency changes, React runs the previous cleanup (if supplied) and then the new setup after the commit.
5. **Cleanup:** Partially correct. Cleanup does stop or release resources, but it is not only for unmount. React also runs the previous cleanup before re-running the effect when dependencies change.
6. **Async effect callback:** The main reason is that an async function always returns a Promise, while React expects the effect callback to return either nothing or a cleanup function. Not using the fetched data is not the underlying issue; the data can be used to update state. Define an async function inside the effect and call it.

### Revision questions

1. What makes an operation a side effect?
2. Why can a request in the component body be repeated?
3. What is the difference between no dependency array, an empty array, and a populated dependency array?
4. When does React run an effect's cleanup?
5. Why must the effect callback itself not be async?
6. When might a request belong in an event handler rather than an effect?


## 5. Fetching conversations with useEffect

### Project task

Load the authenticated user's existing conversations when the application opens and display them in the sidebar.

### Backend contract

The AI Host exposes:

```http
GET /api/conversations
```

It returns a JSON array corresponding to this Java record:

```java
public record ConversationResponse(
    String conversationId,
    String title,
    Instant createdAt,
    Instant expiresAt
) {}
```

The frontend therefore receives objects with `conversationId`, `title`, `createdAt`, and `expiresAt`. The frontend must use the actual backend contract rather than inventing property names.

### Keep API communication outside UI components

The request is isolated in `src/api/conversations.js`:

```javascript
export async function getConversations(signal) {
  const response = await fetch('/api/conversations', { signal })

  if (!response.ok) {
    throw new Error(`Unable to load conversations (HTTP ${response.status})`)
  }

  const contentType = response.headers.get('content-type') ?? ''

  if (!contentType.includes('application/json')) {
    throw new Error('The server returned an unexpected response. You may need to sign in.')
  }

  return response.json()
}
```

This separation gives the API function responsibility for HTTP communication and response validation. The React component decides when to call it and what to do with the returned data.

The function accepts an optional `AbortSignal`. The caller creates and owns the controller; the API function simply passes the signal to `fetch`.

### Vite development proxy

The frontend calls the relative path `/api/conversations`. Vite's development server proxies requests beginning with `/api` to `http://localhost:8080`.

The browser sends the request to the Vite origin. Vite forwards it to the AI Host. This avoids a cross-origin browser request during local development; it is not a production reverse proxy or an authentication mechanism.

### State ownership and effect

`App` owns the conversation list and its loading/error state because the data may later be needed by both the sidebar and chat workspace:

```jsx
const [conversations, setConversations] = useState([])
const [conversationsLoading, setConversationsLoading] = useState(true)
const [conversationsError, setConversationsError] = useState('')
```

The effect loads the list when `App` mounts:

```jsx
useEffect(() => {
  const controller = new AbortController()

  async function loadConversations() {
    try {
      setConversationsLoading(true)
      setConversationsError('')

      const data = await getConversations(controller.signal)
      setConversations(data)
    } catch (error) {
      if (error.name !== 'AbortError') {
        setConversationsError(error.message)
      }
    } finally {
      if (!controller.signal.aborted) {
        setConversationsLoading(false)
      }
    }
  }

  loadConversations()

  return () => controller.abort()
}, [])
```

Key runtime details:

1. React commits the initial UI, then runs the effect setup.
2. The setup creates an `AbortController`; its signal is passed through the API function to `fetch`.
3. The async function awaits the HTTP response processing and then updates React state with the parsed conversations.
4. State updates schedule renders. The sidebar receives the current list and loading/error values as props.
5. If the component unmounts, cleanup aborts the in-flight request. The `AbortError` is expected cancellation, not an application failure.
6. The `finally` block avoids changing loading state after the request has been aborted.

The empty dependency array is appropriate for this initial list-loading effect because it does not depend on the selected conversation. A separate effect will later load messages when the selected conversation changes.

### Sidebar rendering

The parent passes data down:

```jsx
<Sidebar
  conversations={conversations}
  isLoading={conversationsLoading}
  error={conversationsError}
/>
```

The sidebar renders one of four states:
- Loading message while the request is in progress.
- Error message if the request fails.
- Empty state when the request succeeds but returns an empty array.
- Conversation list when data is available.

Each list item uses `conversation.conversationId` as its React key. The key gives React a stable identity for each item when the list changes.

### Why use AbortController?

Aborting a fetch rejects its Promise with an `AbortError`. Cleanup prevents an obsolete request from continuing after the component no longer needs it. This also makes the effect resilient to React Strict Mode's development-only extra setup/cleanup cycle: the first request can be aborted before the second setup starts.

Cancellation is not the same as undoing work already completed on the server. It tells the browser to stop waiting for or processing that client-side request; it cannot guarantee that a server operation already received has been rolled back.

### Important boundaries and pending verification

- The Vite proxy currently covers `/api` requests. OAuth2 login initiation and callback paths are not yet configured through the proxy; authentication integration remains a separate task.
- The AI Host protects API endpoints with authentication. A valid AI Host session is required for the conversation list to load.
- The current code has been committed to the feature branch, but local build, lint and authenticated browser behaviour must still be verified by running the application.
- React Strict Mode may produce an extra setup/cleanup cycle in development. The abort cleanup is intentional; do not remove it merely to hide a duplicate request in the Network panel.

### Revision questions

1. Why does `App` own the conversations state instead of `Sidebar`?
2. Why is the API call in `useEffect`, while a future chat submission should be initiated by the submit event handler?
3. What does `response.json()` return, and why do we check `response.ok` first?
4. Why does the API function accept an `AbortSignal`?
5. What happens when the effect cleanup calls `controller.abort()`?
6. Why should the selected conversation not be a dependency of the initial conversation-list effect?
7. Why is a Vite proxy not a substitute for authentication or a production reverse proxy?


## 6. Selecting a conversation and loading its messages

### Backend contract

The AI Host exposes:

```http
GET /api/conversations/{conversationId}/messages
```

It returns a JSON array based on:

```java
public record ConversationMessageResponse(
    String eventId,
    String role,
    String content,
    Instant timestamp
) {}
```

The backend checks that the requested session exists and that its principal metadata matches the authenticated user. A missing session or a session owned by another user returns 404. The frontend must not treat a conversation ID as proof of ownership; the backend remains the security boundary.

### API module

The frontend API module now exports `getConversationMessages(conversationId, signal)`. It URL-encodes the conversation ID, sends the request to the relative API path, handles HTTP errors and validates the JSON content type. It accepts an AbortSignal so the component can cancel an obsolete request.

### Selection state and data flow

`App` owns `selectedConversationId` because the selection determines both the active sidebar item and the messages displayed in the workspace. It passes the selected ID and a selection callback to `Sidebar`.

When a user clicks a history item, the sidebar calls `onSelectConversation(conversation.conversationId)`. This asks the parent to update its state. React renders again with the new selected ID.

### Effect lifecycle and request cancellation

A separate effect depends on `selectedConversationId`:

- If no conversation is selected, it clears the displayed conversation messages.
- When an ID is selected or changes, it creates an AbortController and requests that conversation's messages.
- Before the effect runs again for a different ID, React runs the previous cleanup, which aborts the old request.
- The cleanup also runs when App unmounts.
- The effect ignores AbortError because cancellation is expected when switching conversations quickly.
- The finally block only clears the loading state if the request was not aborted.

This prevents a slower response for an earlier selection from overwriting the currently selected conversation's UI.

### Rendering roles

The API returns roles as `USER` or `ASSISTANT`. The UI uses the role to distinguish the message author and apply different row styling. The React list key is the backend-provided `eventId`, which is stable for each stored event.

### Authentication behaviour

If the API returns 401, the frontend initiates a full-page navigation to `/oauth2/authorization/identity-server`. It does not handle OAuth access or ID tokens. The AI Host session cookie remains the browser's authentication mechanism.

### Learner checkpoint

1. Why does the parent App own the selected conversation ID instead of the Sidebar?
2. Why is the selected conversation ID a dependency of the message-loading effect?
3. What happens to the previous request when the user selects another conversation?
4. Why does the frontend still need the backend ownership check?
5. Why do we use `eventId` as the React key?
6. Why are `USER` and `ASSISTANT` rendered differently?


## 7. Sending messages to the AI Host

### Backend chat contract

The AI Host exposes:

```http
POST /api/ai/chat
Content-Type: application/json
```

Request body:

```json
{
  "query": "Show me my recent orders.",
  "conversationId": "a-client-generated-uuid"
}
```

The controller returns the assistant response as a plain string, so the frontend reads it with `response.text()`, not `response.json()`.

### Public conversation ID versus internal session ID

The browser uses a conversation ID that is independent of the authenticated user. For example:

```text
Frontend conversationId: 550e8400-e29b-41d4-a716-446655440000
Authenticated userId:    101
Spring AI sessionId:      101:550e8400-e29b-41d4-a716-446655440000
```

The AI Host constructs the internal session ID using the authenticated user ID and the client-provided conversation ID. The frontend must send only the public conversation ID; it must never construct or send the user ID.

The conversation list API now removes the authenticated user's `userId:` prefix before returning `conversationId`. The message retrieval and deletion endpoints reconstruct the internal ID from the authenticated user ID and public conversation ID, then verify ownership. This keeps the ID contract consistent across listing, selecting, sending messages, retrieving history, and deleting a conversation.

### API layer

`sendChatMessage({ query, conversationId, signal })` sends a JSON POST request to `/api/ai/chat`. It:
- Sets the JSON content type.
- Serializes the request body with `JSON.stringify`.
- Includes same-origin session credentials.
- Handles 401 as an authentication-required error.
- Checks other non-success HTTP statuses.
- Reads the successful response as text because the controller returns a Java String.

### New versus existing conversations

- Existing conversation: reuse `selectedConversationId`.
- New conversation: generate a UUID in the browser with `crypto.randomUUID()` when the first message is submitted.
- The frontend does not call a separate create-conversation endpoint. The first successful chat request causes Spring AI session memory to create the session.
- After the first response, the frontend selects the new conversation and refreshes the conversation list.

A draft conversation ID is retained while a new conversation's request is pending, so a failed request does not immediately discard the identifier.

### UI state and optimistic rendering

The submit event handler initiates the POST because the request is a direct consequence of the user's action. It does not need an effect.

The UI adds the user's message immediately, sets the sending state, and displays a temporary assistant “Thinking...” indicator. When the response arrives, it adds the assistant message and refreshes the sidebar list.

For a new conversation, draft messages are held separately until the backend successfully creates the session. Then the new conversation becomes selected and the existing message-loading effect retrieves the persisted message history.

For an existing conversation, the user and assistant messages are appended to the currently displayed messages. The backend remains the durable source of truth; switching away and selecting the conversation again retrieves persisted history.

### Error and loading behaviour

- The send button and textarea are disabled while a request is in progress.
- A 401 initiates the existing full-page OAuth2 login flow.
- Other HTTP/network errors are shown in the chat workspace.
- The temporary loading indicator is removed when the request finishes.
- A request error does not prove that the server performed no work: a network failure can happen after the server has received or processed a request. Avoid blindly retrying non-idempotent chat requests without considering that possibility.

### Learner checkpoint

1. Why does the browser send a public conversation ID rather than the internal Spring AI session ID?
2. How does the backend prevent one user from accessing another user's session?
3. Why do we call `response.text()` instead of `response.json()` for the chat response?
4. Why is the POST request started in the submit event handler rather than a `useEffect`?
5. Why do we generate the UUID on the frontend for a new conversation?
6. What is optimistic rendering, and why do we show the user's message before the AI response arrives?
7. Why do we refresh the conversation list after the first successful message?


## 8. Restoring the selected conversation and constraining the chat layout

### Why selection disappeared on refresh

React component state is held in memory. A full browser refresh loads the application again and creates a new component instance, so this state initialiser runs again:

```jsx
const [selectedConversationId, setSelectedConversationId] = useState(null)
```

The backend conversation history was still persisted; only the frontend's selected ID was lost. This was confirmed by selecting the conversation again after refresh and successfully loading its messages.

### Store navigation state in the URL

The selected conversation is now represented by a query parameter:

```text
http://localhost:5173/?conversationId=<conversation-id>
```

When the initial conversation-list request completes, the app reads the query parameter and restores the selection only if that ID exists in the authenticated user's returned conversation list. If the ID is absent or not in that list, the parameter is removed.

Selecting a conversation updates the URL with `history.pushState`. Starting a new chat removes the parameter. The URL therefore represents navigable UI state, while the backend remains the source of truth for conversation data and ownership.

This is not the same as storing authentication data in the URL. Only the public conversation identifier is included; OAuth tokens and user identifiers must never be placed there.

### Viewport-constrained layout and independent scrolling

The application shell now uses `height: 100dvh` and `overflow: hidden`. The chat workspace is a flex column constrained to the shell's height. The message content region uses `flex: 1`, `min-height: 0`, and `overflow-y: auto`.

Important CSS detail: a flex child can have an automatic minimum size based on its content. Without `min-height: 0`, a long message list can force the child or its parent to grow instead of allowing the child to shrink and scroll. The composer remains outside the scrolling message region, so it stays at the bottom while messages scroll independently.

### Verification still required

After pulling the feature branch:
1. Open a conversation and refresh. The same conversation should remain selected and its messages should load.
2. Select another conversation. The URL query parameter should change.
3. Click New Chat. The query parameter should disappear.
4. Send enough messages to exceed the viewport. The overall page should remain fixed-height, the message area should scroll, and the composer should remain visible.
5. Run the frontend build and lint scripts to catch syntax and style issues.

### Learner checkpoint

1. Why does React state reset on a full browser refresh?
2. Why is the conversation ID in the URL, rather than an OAuth token or user ID?
3. Why do we check the restored ID against the conversation list returned for the current user?
4. What is the difference between `pushState` and simply changing React state?
5. Why does the message area need `overflow-y: auto`?
6. Why can `min-height: 0` matter inside a flex layout?


## 9. Automatic scrolling and chat layout refinement

### Scroll to the newest message

The `MessageList` component now owns a ref to a small element at the end of the message list:

```jsx
const bottomRef = useRef(null)

useEffect(() => {
  bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
}, [messages, isSending])
```

The effect runs after the message list has been rendered when its messages or sending state changes. It asks the browser to scroll the bottom marker into view, which moves the enclosing scrollable chat content to the newest message or typing indicator.

The optional chaining (`?.`) avoids calling the method if the element is not mounted yet. The ref points to a DOM element; changing a ref does not itself trigger a React render.

This first implementation always follows new content. A future refinement could detect whether the user has manually scrolled upward and avoid pulling them back to the bottom until they return to the latest messages.

### Layout refinements

- The conversation header was reduced from 65px to 54px on desktop and 50px on narrow screens.
- The chat content's top and bottom padding was reduced.
- The composer area's bottom padding was reduced to bring it closer to the message region.
- The composer remains outside the scrollable message region.

The scrollbar thumb represents the visible portion of the scrollable content. When the conversation is longer than the available message viewport, the thumb will be shorter than the track. This is expected; it does not mean the application itself is only half-height.

### Learner checkpoint

1. What does `useRef` provide that ordinary state does not need to provide here?
2. Why does changing `messages` cause the scrolling effect to run?
3. What does `scrollIntoView({ block: 'end' })` ask the browser to do?
4. Why is the composer outside the scrollable message container?
5. Why might always auto-scrolling become annoying when a user is reading older messages?


## 10. Rendering assistant responses as Markdown

### Why plain text was insufficient

The chat UI originally rendered message content inside a paragraph:

```jsx
<p>{message.content}</p>
```

React escapes and displays the string as text. It does not interpret Markdown markers such as `**bold**`, list syntax, headings, or table separators. This is desirable for ordinary text, but AI responses commonly contain Markdown formatting.

### Dependencies

The frontend now uses:
- `react-markdown`: parses Markdown and renders the resulting structure as React elements.
- `remark-gfm`: extends Markdown parsing with GitHub Flavored Markdown features such as tables, strikethrough, task lists, and autolinks.

Install the dependencies from the `frontend` directory:

```bash
npm install
```

This updates `package-lock.json` to record the exact dependency resolution. Commit the updated lockfile with the dependency changes. On subsequent clean installs, use `npm ci`.

### Component separation and actual implementation

Markdown rendering is isolated in `src/components/common/MarkdownContent.jsx`:

```jsx
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'

export default function MarkdownContent({ content }) {
  return (
    <div className="markdown-content">
      <ReactMarkdown
        remarkPlugins={[remarkGfm]}
        components={{
          a: ({ node, ...props }) => (
            <a {...props} target="_blank" rel="noopener noreferrer" />
          ),
          table: ({ node, ...props }) => (
            <div className="markdown-table-wrapper">
              <table {...props} />
            </div>
          ),
        }}
      >
        {content}
      </ReactMarkdown>
    </div>
  )
}
```

The message list supplies the content string. `MarkdownContent` owns the Markdown-specific rendering rules, keeping that concern reusable and separate from message-list layout.

### What happens inside the Markdown renderer

The processing path can be understood as:

```text
Markdown string
      |
      v
remark parser
      |
      v
mdast (Markdown syntax tree)
      |
      v
remark plugins (remark-gfm)
      |
      v
react-markdown renderer
      |
      v
React elements
      |
      v
React DOM / browser DOM
```

- Markdown is parsed into an mdast (Markdown Abstract Syntax Tree), a structured representation of the document.
- `remark-gfm` extends the Markdown syntax recognised by the parser, including tables, task lists, strikethrough and autolinks.
- `react-markdown` turns the parsed structure into React elements. React then renders those elements into the browser DOM.
- The Unified ecosystem provides a configurable processing pipeline; remark is the Markdown-focused part of that ecosystem.

This is not simply a string replacement operation. The renderer understands the document structure and creates corresponding elements such as headings, paragraphs, lists, links and tables.

### Understanding the `components` prop

The `components` prop maps Markdown element types to custom React components or render functions.

For example:

```jsx
a: ({ node, ...props }) => (
  <a {...props} target="_blank" rel="noopener noreferrer" />
)
```

- The `a` key customises how Markdown links are rendered.
- The function receives properties for the generated link, including `node` metadata.
- `node` is destructured out because this implementation does not need it.
- `...props` collects the remaining properties into an object.
- `<a {...props} />` uses JSX spread syntax to forward those properties to the actual anchor element.
- The explicit `target` and `rel` attributes apply the chosen new-tab behaviour and opener isolation.

The table customisation wraps the generated `<table>` in a `div` with the `markdown-table-wrapper` class. CSS can make this wrapper horizontally scrollable. The wrapper contains the overflow, preventing a wide table from expanding the chat bubble or page.

### Raw HTML and XSS considerations

Raw HTML inside Markdown is not enabled by default in this implementation. The `rehypeRaw` plugin is not configured.

These concepts are related but not interchangeable:

- `rehypeRaw` parses raw HTML embedded in Markdown as part of the Markdown processing pipeline. Enabling it means HTML from the Markdown source can become part of the rendered structure and requires a security review, especially when content comes from an AI model or another untrusted source.
- `dangerouslySetInnerHTML` is a React escape hatch that asks React to assign an HTML string to an element's `innerHTML`. The browser then parses that string as HTML. It bypasses React's normal text-escaping behaviour for that content.

Normal React text rendering treats a string as text rather than interpreting it as HTML. Markdown rendering through `react-markdown` produces React elements and keeps raw HTML disabled by default. This reduces the attack surface, but it does not prove that the entire application is XSS-proof. URL handling, any custom plugins or renderers, dependencies and future changes still need appropriate review.

Authentication, authorisation and CSRF protections address different security concerns; they do not automatically prevent an XSS vulnerability. Keep raw HTML disabled unless there is a clear requirement and a reviewed sanitisation strategy.

### Verification

After installing dependencies:
1. Run `npm run build` and `npm run lint`.
2. Test bold and italic text.
3. Test ordered and unordered lists.
4. Test a Markdown table and confirm it scrolls horizontally when wide.
5. Test inline code and fenced code blocks.
6. Test a normal external link.
7. Confirm ordinary text and existing conversation history still render correctly.

### Learner checkpoint

1. Why did the original JSX paragraph display Markdown markers literally?
2. What does `react-markdown` do with the Markdown string?
3. What additional syntax does `remark-gfm` support?
4. Why is Markdown rendering in a separate reusable component?
5. Why do we keep raw HTML parsing disabled?
6. Why does the table need a horizontally scrollable wrapper?


## 11. Handling chat request failures safely

### Distinguishing failure types

The API module centralises HTTP and network handling in `fetchResponse`. This keeps the three API functions consistent and prevents each endpoint function from duplicating the same response checks.

The implementation defines custom error types:

- `ApiError` extends JavaScript's built-in `Error` and stores the HTTP status in a `status` property.
- `NetworkError` also extends `Error` and supplies a stable, user-facing connection message.
- The 401 branch creates an ordinary `Error`, assigns it the name `AuthenticationRequiredError`, and throws it. It is identified by its `name` in the calling code.

In a custom error constructor, `super(message)` invokes the parent `Error` constructor and initialises the inherited error message. It must run before the subclass accesses `this`. For example, `this.status = status` adds a status property to the particular `ApiError` instance; it is not a built-in `Error` property.

The shared response helper handles outcomes as follows:

- A rejected `fetch` with `AbortError` is rethrown unchanged. Cancellation is expected control flow when an obsolete request is aborted.
- A rejected `fetch` with `TypeError` is converted into `NetworkError`.
- A received HTTP 401 response becomes `AuthenticationRequiredError`.
- Other non-success HTTP responses become `ApiError` instances. A 5xx response gets a general server-error message, 429 gets a rate-limit message, and other statuses use the endpoint's fallback message and include the status.
- A successful response is returned to the endpoint function, which reads JSON or text according to that endpoint's response contract.

A key browser detail: `fetch()` normally resolves with a `Response` for HTTP error statuses such as 400 or 500. It does not reject merely because the status is non-2xx. That is why the code explicitly checks `response.ok`. A network-level failure, by contrast, can reject the fetch promise before a usable response is received.

The API module does not attempt to parse arbitrary server error bodies. Those bodies may be plain text, JSON, or an HTML error page, so the frontend uses stable, user-facing messages instead of displaying potentially confusing implementation details.

### Error propagation through the layers

The chat request follows this path:

```text
App.jsx: handleSubmit()
        |
        | await sendChatMessage(...)
        v
conversations.js: sendChatMessage()
        |
        | await fetchResponse(...)
        v
conversations.js: fetchResponse()
        |
        | throws NetworkError / ApiError /
        | AuthenticationRequiredError
        v
sendChatMessage() promise rejects
        |
        v
handleSubmit() catch(error)
        |
        v
UI-specific recovery
```

`sendChatMessage` does not catch errors from `fetchResponse`, so they propagate through its rejected promise. The `await sendChatMessage(...)` expression in `handleSubmit` throws the rejection inside the surrounding `try`, where the error is caught.

An error does not need to be caught at every function boundary. It can propagate until it reaches a `try-catch` that can handle it.

### Separation of responsibilities

The API layer understands HTTP and browser request failures and converts them into meaningful error objects. The UI layer decides what action to take.

For example, `handleSubmit` does not need to distinguish `NetworkError` from `ApiError` for its normal failed-send recovery. Both lead to removing the unconfirmed optimistic message, restoring the user's text and displaying an error. It treats `AuthenticationRequiredError` differently because that case requires navigation to the login flow.

This separation means the UI can respond to categories of failure without duplicating low-level HTTP handling.

### Authentication failure and browser navigation

The 401 branch in `fetchResponse` does not itself navigate. It throws an `AuthenticationRequiredError`. The relevant catch block in `App.jsx` performs the navigation:

```javascript
if (error.name === 'AuthenticationRequiredError') {
  window.location.assign('/oauth2/authorization/identity-server')
  return
}
```

This starts the application's OAuth2 login flow through a full-page browser navigation. `location.assign(url)` and assigning to `location.href` both navigate and leave the current page in the browser's history. `location.replace(url)` navigates without retaining the current page as a history entry.

A 401 means the request was not accepted as authenticated. An expired session or token may be the underlying reason, but the status alone does not tell the frontend exactly why authentication failed. The frontend relies on the server's authentication flow rather than trying to manage OAuth tokens itself.

### Preserve the user's message after a failed send

The chat handler adds a user message optimistically before the server responds. If the request fails, the app removes that unconfirmed message from the visible transcript and restores its text to the composer:

- For a new conversation, it removes the optimistic item from `draftMessages`.
- For an existing conversation, it removes the item from `conversationMessages`.
- It restores the original trimmed query with `setMessage(query)`, allowing the user to review or edit it.
- It sets `sendError`, which causes the error message to render.
- The `finally` block calls `setIsSending(false)` regardless of success or failure, so the composer is no longer stuck in its sending state.

The optimistic item is identified by its locally generated `eventId`. The filter removes only that item rather than clearing the whole message collection.

The handler also treats refreshing the sidebar as a separate operation after a successful chat response. If that refresh fails, it reports that the reply was received but the conversation list could not be refreshed. It does not incorrectly turn a successful chat submission into a failed one.

### Why there is no automatic retry

A network failure does not prove that the server did not process the POST request. For example, the AI Host might finish processing the message and persist conversation events, but the response could be lost before it reaches the browser.

Automatically retrying could therefore create a second chat turn. The UI warns the user that the request may have reached the server and recommends checking conversation history before sending again. This is a cautious user experience, not a guarantee of exactly-once processing.

### Idempotency keys: the possible future improvement

An idempotency key is a unique identifier for one logical operation. The frontend would generate a key for the original submission and retain it when retrying that same submission. It must not generate a new key for each retry: a new key would make the retry look like a different operation.

The backend would need to store or otherwise track processed keys and associate them with the operation's result. When it receives the same key again, it can recognise the retry and avoid performing the operation a second time, typically returning the stored result.

React does not automatically identify duplicate HTTP requests. The application code would retain and resend the same key, while the backend would enforce the idempotency rule. This mechanism is not currently implemented in the Secure Order Assistant; it is a possible future enhancement.

### Accessible error announcements

The send-error UI uses:

```jsx
{sendError && (
  <p className="error-message" role="alert">
    {sendError}
  </p>
)}
```

`role="alert"` is an ARIA role that identifies an important, dynamically updated message that assistive technologies such as screen readers should announce. This helps communicate an error when it appears without requiring the user to locate it visually.

A related role is `role="status"`, which is intended for advisory information or status updates that generally should not interrupt the user's current activity. An error that needs prompt attention may use `alert`; a non-urgent update such as a successful save message may be better represented as a status. These roles communicate semantics to assistive technology; they do not themselves implement the application's error state or styling.

### Learner checkpoint

1. Why does `fetch` resolving with an HTTP 500 response differ from `fetch` rejecting because of a network failure?
2. Why should an `AbortError` not be displayed as a normal failure?
3. What does `super(message)` do in a custom error constructor?
4. Why does `this.status = status` add a property to the custom error instance?
5. Why can `sendChatMessage` allow an error to propagate instead of catching it?
6. Why does `handleSubmit` handle `AuthenticationRequiredError` differently from other errors?
7. Why can a failed browser request still have been processed by the server?
8. Why must the same idempotency key be reused for a retry of the same logical operation?
9. Does React itself detect duplicate requests?
10. What does `role="alert"` communicate to assistive technologies?
