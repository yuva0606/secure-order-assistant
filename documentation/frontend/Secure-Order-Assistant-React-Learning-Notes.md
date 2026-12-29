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

### How rendering works (high level)

1. The browser loads the HTML entry point.
2. `main.jsx` asks React to render the root `App` component into the root DOM element.
3. React calls component functions to obtain descriptions of the UI (React elements).
4. React reconciles those descriptions with the previous render and commits the necessary DOM changes.

A component function should be treated as a description-producing function, not as a place to manually manipulate the DOM. React controls the normal rendering lifecycle.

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

### Revision questions

1. What problem does component composition solve in this application?
2. What is the difference between a React component tree and the browser DOM tree?
3. Why is the Sidebar a reasonable component boundary?
4. What work does React perform after a component function returns React elements?

## 2. Props and one-way data flow

### Concept

Props are inputs passed from a parent component to a child component. They allow a parent to configure a child without the child needing to know where the data originated.

Data flow in ordinary React component composition is top-down: parents pass values to children through props.

### Current project status

The existing `SuggestionCard` receives a `suggestion` prop from `WelcomePanel`. The `Icon` component receives `name` and optional `size` props. The extracted `Sidebar` currently has no props because its content is static.

### Example

```jsx
function SuggestionCard({ suggestion }) {
  return <strong>{suggestion.title}</strong>
}

// Parent:
<SuggestionCard suggestion={suggestion} />
```

The JSX attribute supplies a prop; the child function receives it as part of its props object. Destructuring `{ suggestion }` is JavaScript parameter destructuring.

### Revision questions

1. How does a parent pass a value to a child?
2. Why are props described as read-only inputs?
3. What is the difference between a prop and a local variable?
