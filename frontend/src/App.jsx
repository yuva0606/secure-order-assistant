import './App.css'
import Icon from './components/common/Icon'
import Sidebar from './components/sidebar/Sidebar'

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
