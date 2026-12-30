import { useEffect, useState } from 'react'
import './App.css'
import { getConversations } from './api/conversations'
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
    <button className="suggestion-card" type="button">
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

function MessageList({ messages }) {
  return (
    <div className="message-list" aria-live="polite">
      {messages.map((message) => (
        <div className="message-row" key={message.id}>
          <div className="message-avatar">YU</div>
          <div className="message-bubble">
            <span className="message-author">You</span>
            <p>{message.content}</p>
          </div>
        </div>
      ))}
    </div>
  )
}

function MessageComposer({ message, onMessageChange, onSubmit }) {
  function handleKeyDown(event) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      event.currentTarget.form.requestSubmit()
    }
  }

  return (
    <div className="composer-area">
      <form className="message-composer" onSubmit={onSubmit}>
        <textarea
          aria-label="Message"
          placeholder="Ask anything about your orders..."
          rows={1}
          value={message}
          onChange={(event) => onMessageChange(event.target.value)}
          onKeyDown={handleKeyDown}
        />
        <div className="composer-toolbar">
          <button type="button" className="icon-button attach-button" aria-label="Attach a file">
            <Icon name="paperclip" size={19} />
          </button>
          <span className="composer-hint">Enter to send · Shift + Enter for a new line</span>
          <button type="submit" className="send-button" aria-label="Send message" disabled={!message.trim()}>
            <Icon name="send" size={17} />
          </button>
        </div>
      </form>
      <p className="disclaimer">Orderly can make mistakes. Check important order details in your account.</p>
    </div>
  )
}

function App() {
  const [message, setMessage] = useState('')
  const [messages, setMessages] = useState([])
  const [conversations, setConversations] = useState([])
  const [conversationsLoading, setConversationsLoading] = useState(true)
  const [conversationsError, setConversationsError] = useState('')

  useEffect(() => {
    const controller = new AbortController()

    async function loadConversations() {
      try {
        setConversationsLoading(true)
        setConversationsError('')

        const data = await getConversations(controller.signal)
        setConversations(data)
      } catch (error) {
        if (error.name === 'AuthenticationRequiredError') {
          window.location.assign('/oauth2/authorization/identity-server')
          return
        }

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

  function handleSubmit(event) {
    event.preventDefault()

    const content = message.trim()
    if (!content) return

    setMessages((previousMessages) => [
      ...previousMessages,
      { id: crypto.randomUUID(), content },
    ])
    setMessage('')
  }

  return (
    <div className="app-shell">
      <Sidebar
        conversations={conversations}
        isLoading={conversationsLoading}
        error={conversationsError}
      />
      <main className="chat-workspace">
        <header className="workspace-header">
          <div className="mobile-brand"><span className="brand-mark"><Icon name="package" size={19} /></span> Orderly</div>
          <span className="workspace-title">New conversation</span>
          <div className="connection-status"><span /> API connected</div>
        </header>
        <section className="chat-content" aria-label="Conversation">
          {messages.length === 0 ? <WelcomePanel /> : <MessageList messages={messages} />}
        </section>
        <MessageComposer
          message={message}
          onMessageChange={setMessage}
          onSubmit={handleSubmit}
        />
      </main>
    </div>
  )
}

export default App
