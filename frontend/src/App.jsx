import { useEffect, useState } from 'react'
import './App.css'
import { getConversationMessages, getConversations } from './api/conversations'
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
      {messages.map((message) => {
        const isUser = message.role === 'USER'

        return (
          <div className={`message-row ${isUser ? 'message-row-user' : 'message-row-assistant'}`} key={message.eventId}>
            <div className="message-avatar">{isUser ? 'YU' : 'AI'}</div>
            <div className="message-bubble">
              <span className="message-author">{isUser ? 'You' : 'Orderly'}</span>
              <p>{message.content}</p>
            </div>
          </div>
        )
      })}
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
  const [selectedConversationId, setSelectedConversationId] = useState(null)
  const [conversationMessages, setConversationMessages] = useState([])
  const [messagesLoading, setMessagesLoading] = useState(false)
  const [messagesError, setMessagesError] = useState('')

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

  useEffect(() => {
    if (!selectedConversationId) {
      setConversationMessages([])
      setMessagesError('')
      setMessagesLoading(false)
      return
    }

    const controller = new AbortController()

    async function loadConversationMessages() {
      try {
        setMessagesLoading(true)
        setMessagesError('')
        setConversationMessages([])

        const data = await getConversationMessages(selectedConversationId, controller.signal)
        setConversationMessages(data)
      } catch (error) {
        if (error.name === 'AuthenticationRequiredError') {
          window.location.assign('/oauth2/authorization/identity-server')
          return
        }

        if (error.name !== 'AbortError') {
          setMessagesError(error.message)
        }
      } finally {
        if (!controller.signal.aborted) {
          setMessagesLoading(false)
        }
      }
    }

    loadConversationMessages()

    return () => controller.abort()
  }, [selectedConversationId])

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
        selectedConversationId={selectedConversationId}
        onSelectConversation={setSelectedConversationId}
      />
      <main className="chat-workspace">
        <header className="workspace-header">
          <div className="mobile-brand"><span className="brand-mark"><Icon name="package" size={19} /></span> Orderly</div>
          <span className="workspace-title">
            {conversations.find((conversation) => conversation.conversationId === selectedConversationId)?.title || 'New conversation'}
          </span>
          <div className="connection-status"><span /> API connected</div>
        </header>
        <section className="chat-content" aria-label="Conversation">
          {selectedConversationId ? (
            messagesLoading ? (
              <div className="conversation-feedback">Loading messages...</div>
            ) : messagesError ? (
              <div className="conversation-feedback conversation-feedback-error" role="alert">{messagesError}</div>
            ) : conversationMessages.length > 0 ? (
              <MessageList messages={conversationMessages} />
            ) : (
              <div className="conversation-feedback">This conversation has no messages yet.</div>
            )
          ) : messages.length === 0 ? (
            <WelcomePanel />
          ) : (
            <MessageList messages={messages.map((item) => ({ ...item, eventId: item.id, role: 'USER' }))} />
          )}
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
