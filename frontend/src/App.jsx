import './App.css'

const suggestions = [
  {
    title: 'Track an order',
    description: 'Check the latest status of an order.',
    prompt: 'What is the status of my latest order?',
    icon: 'package',
  },
  {
    title: 'Recent purchases',
    description: 'See what you have ordered recently.',
    prompt: 'Show me my recent orders.',
    icon: 'clock',
  },
  {
    title: 'Order summary',
    description: 'Get a quick overview of your orders.',
    prompt: 'Give me a summary of my orders.',
    icon: 'chart',
  },
]

function Icon({ name, size = 20 }) {
  const paths = {
    plus: <><path d="M12 5v14M5 12h14" /></>,
    message: <><path d="M21 11.5a8.4 8.4 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.4 8.4 0 0 1-3.8-.9L3 21l1.9-5.7a8.4 8.4 0 0 1-.9-3.8A8.5 8.5 0 0 1 8.7 3.9a8.4 8.4 0 0 1 3.8-.9h.5a8.5 8.5 0 0 1 8 8z" /></>,
    search: <><circle cx="11" cy="11" r="7" /><path d="m20 20-4-4" /></>,
    chevron: <path d="m9 18 6-6-6-6" />,
    package: <><path d="m12 3 9 5-9 5-9-5 9-5Z" /><path d="M3 8v8l9 5 9-5V8M12 13v8" /></>,
    clock: <><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>,
    chart: <><path d="M4 19V5M4 19h16" /><path d="m7 15 4-4 3 2 5-6" /></>,
    send: <><path d="m22 2-7 20-4-9-9-4 20-7Z" /><path d="M22 2 11 13" /></>,
    paperclip: <path d="m21.4 11.6-8.9 8.9a6 6 0 0 1-8.5-8.5l9.2-9.2a4 4 0 0 1 5.7 5.7l-9.2 9.2a2 2 0 0 1-2.8-2.8l8.5-8.5" />,
    menu: <><path d="M4 6h16M4 12h16M4 18h16" /></>,
    sparkle: <><path d="m12 3 1.9 5.8L20 11l-6.1 2.2L12 19l-1.9-5.8L4 11l6.1-2.2L12 3Z" /><path d="m19 14 1.1 2.9L23 18l-2.9 1.1L19 22l-1.1-2.9L15 18l2.9-1.1L19 14Z" /></>,
  }

  return (
    <svg
      aria-hidden="true"
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      {paths[name]}
    </svg>
  )
}

function Sidebar() {
  return (
    <aside className="sidebar">
      <div className="sidebar-brand">
        <div className="brand-mark"><Icon name="package" size={21} /></div>
        <span>Orderly</span>
        <button className="icon-button sidebar-toggle" aria-label="Toggle sidebar">
          <Icon name="menu" />
        </button>
      </div>

      <button className="new-chat-button">
        <Icon name="plus" size={18} />
        <span>New chat</span>
        <span className="shortcut">⌘ K</span>
      </button>

      <button className="search-button">
        <Icon name="search" size={18} />
        <span>Search conversations</span>
      </button>

      <div className="history-section">
        <p className="section-label">YOUR WORKSPACE</p>
        <div className="history-empty">
          <Icon name="message" size={19} />
          <span>Your conversations will appear here.</span>
        </div>
      </div>

      <div className="sidebar-bottom">
        <div className="user-avatar">YU</div>
        <div className="user-details">
          <strong>Your account</strong>
          <span>Personal workspace</span>
        </div>
        <button className="icon-button" aria-label="Account options">···</button>
      </div>
    </aside>
  )
}

function SuggestionCard({ suggestion }) {
  return (
    <button className="suggestion-card">
      <span className="suggestion-icon"><Icon name={suggestion.icon} size={19} /></span>
      <span className="suggestion-copy">
        <strong>{suggestion.title}</strong>
        <span>{suggestion.description}</span>
      </span>
      <Icon name="chevron" size={17} />
    </button>
  )
}

function WelcomePanel() {
  return (
    <div className="welcome-panel">
      <div className="welcome-icon"><Icon name="sparkle" size={25} /></div>
      <p className="eyebrow">YOUR PERSONAL ORDER ASSISTANT</p>
      <h1>How can I help<br />with your orders?</h1>
      <p className="welcome-description">
        Ask me about your purchases, track an order, or get a summary of your order history.
      </p>
      <div className="suggestion-list">
        {suggestions.map((suggestion) => (
          <SuggestionCard key={suggestion.title} suggestion={suggestion} />
        ))}
      </div>
    </div>
  )
}

function MessageComposer() {
  return (
    <div className="composer-area">
      <form className="message-composer" onSubmit={(event) => event.preventDefault()}>
        <textarea
          aria-label="Message"
          placeholder="Ask anything about your orders..."
          rows={1}
        />
        <div className="composer-toolbar">
          <button type="button" className="icon-button attach-button" aria-label="Attach a file">
            <Icon name="paperclip" size={19} />
          </button>
          <span className="composer-hint">Enter to send · Shift + Enter for a new line</span>
          <button type="submit" className="send-button" aria-label="Send message" disabled>
            <Icon name="send" size={17} />
          </button>
        </div>
      </form>
      <p className="disclaimer">Orderly can make mistakes. Check important order details in your account.</p>
    </div>
  )
}

function App() {
  return (
    <div className="app-shell">
      <Sidebar />
      <main className="chat-workspace">
        <header className="workspace-header">
          <div className="mobile-brand"><span className="brand-mark"><Icon name="package" size={19} /></span> Orderly</div>
          <span className="workspace-title">New conversation</span>
          <div className="connection-status"><span /> Assistant</div>
        </header>
        <section className="chat-content" aria-label="Conversation">
          <WelcomePanel />
        </section>
        <MessageComposer />
      </main>
    </div>
  )
}

export default App
