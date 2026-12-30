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
