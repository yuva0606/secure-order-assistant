import { useCallback, useEffect, useRef, useState } from 'react'
import './App.css'
import {
  getConversationMessages,
  getConversations,
  sendChatMessage,
} from './api/conversations'
import Icon from './components/common/Icon'
import Sidebar from './components/sidebar/Sidebar'
import MarkdownContent from './components/common/MarkdownContent'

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

function SuggestionCard({ suggestion, onChoose }) {
  return (
    <button className="suggestion-card" type="button" onClick={() => onChoose(suggestion.prompt)}>
      <span className="suggestion-icon"><Icon name={suggestion.icon} size={19} /></span>
      <span className="suggestion-copy">
        <strong>{suggestion.title}</strong>
        <span>{suggestion.description}</span>
      </span>
      <Icon name="chevron" size={17} />
    </button>
  )
}

function WelcomePanel({ onChooseSuggestion }) {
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
          <SuggestionCard
            key={suggestion.title}
            suggestion={suggestion}
            onChoose={onChooseSuggestion}
          />
        ))}
      </div>
    </div>
  )
}

function MessageList({ messages, isSending }) {
  const bottomRef = useRef(null)

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages, isSending])

  return (
    <div className="message-list" aria-live="polite">
      {messages.map((message) => {
        const isUser = message.role === 'USER'

        return (
          <div
            className={`message-row ${isUser ? 'message-row-user' : 'message-row-assistant'}`}
            key={message.eventId}
          >
            <div className="message-avatar">{isUser ? 'YU' : 'AI'}</div>
            <div className="message-bubble">
              <span className="message-author">{isUser ? 'You' : 'Orderly'}</span>
              <MarkdownContent content={message.content} />
            </div>
          </div>
        )
      })}
      {isSending && (
        <div className="message-row message-row-assistant" role="status">
          <div className="message-avatar">AI</div>
          <div className="message-bubble">
            <span className="message-author">Orderly</span>
            <p className="typing-indicator">Thinking...</p>
          </div>
        </div>
      )}
      <div ref={bottomRef} aria-hidden="true" />
    </div>
  )
}

function MessageComposer({ message, onMessageChange, onSubmit, isSending }) {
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
          disabled={isSending}
          onChange={(event) => onMessageChange(event.target.value)}
          onKeyDown={handleKeyDown}
        />
        <div className="composer-toolbar">
          <button type="button" className="icon-button attach-button" aria-label="Attach a file" disabled>
            <Icon name="paperclip" size={19} />
          </button>
          <span className="composer-hint">Enter to send · Shift + Enter for a new line</span>
          <button
            type="submit"
            className="send-button"
            aria-label="Send message"
            disabled={!message.trim() || isSending}
          >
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
  const [conversations, setConversations] = useState([])
  const [conversationsLoading, setConversationsLoading] = useState(true)
  const [conversationsError, setConversationsError] = useState('')
  const [selectedConversationId, setSelectedConversationId] = useState(null)
  const [isRestoringConversation, setIsRestoringConversation] = useState(
    () => Boolean(new URLSearchParams(window.location.search).get('conversationId')),
  )
  const [conversationMessages, setConversationMessages] = useState([])
  const [draftMessages, setDraftMessages] = useState([])
  const [draftConversationId, setDraftConversationId] = useState(null)
  const [messagesLoading, setMessagesLoading] = useState(false)
  const [messagesError, setMessagesError] = useState('')
  const [sendError, setSendError] = useState('')
  const [isSending, setIsSending] = useState(false)

  const refreshConversations = useCallback(async (signal) => {
    const data = await getConversations(signal)
    setConversations(data)
    setConversationsError('')
    return data
  }, [])

  useEffect(() => {
    const controller = new AbortController()

    async function loadConversations() {
      try {
        setConversationsLoading(true)
        const data = await refreshConversations(controller.signal)
        const requestedConversationId = new URLSearchParams(window.location.search).get('conversationId')

        if (requestedConversationId && data.some(
          (conversation) => conversation.conversationId === requestedConversationId,
        )) {
          setSelectedConversationId(requestedConversationId)
        } else if (requestedConversationId) {
          const url = new URL(window.location.href)
          url.searchParams.delete('conversationId')
          window.history.replaceState({}, '', url)
          setIsRestoringConversation(false)
        } else {
          setIsRestoringConversation(false)
        }
      } catch (error) {
        if (error.name === 'AuthenticationRequiredError') {
          window.location.assign('/oauth2/authorization/identity-server')
          return
        }

        if (error.name !== 'AbortError') {
          setConversationsError(error.message)
          setIsRestoringConversation(false)
        }
      } finally {
        if (!controller.signal.aborted) {
          setConversationsLoading(false)
        }
      }
    }

    loadConversations()
    return () => controller.abort()
  }, [refreshConversations])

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
          setIsRestoringConversation(false)
        }
      }
    }

    loadConversationMessages()
    return () => controller.abort()
  }, [selectedConversationId])

  function handleSelectConversation(conversationId) {
    setSelectedConversationId(conversationId)

    const url = new URL(window.location.href)
    url.searchParams.set('conversationId', conversationId)
    window.history.pushState({}, '', url)
  }

  function handleNewChat() {
    setSelectedConversationId(null)
    setIsRestoringConversation(false)

    const url = new URL(window.location.href)
    url.searchParams.delete('conversationId')
    window.history.pushState({}, '', url)
    setConversationMessages([])
    setDraftMessages([])
    setDraftConversationId(null)
    setMessagesError('')
    setSendError('')
    setMessage('')
  }

  function handleSuggestion(prompt) {
    setMessage(prompt)
  }

  async function handleSubmit(event) {
    event.preventDefault()

    const query = message.trim()
    if (!query || isSending) return

    const isNewConversation = !selectedConversationId
    const conversationId = selectedConversationId || draftConversationId || crypto.randomUUID()
    const userMessage = {
      eventId: crypto.randomUUID(),
      role: 'USER',
      content: query,
    }

    if (isNewConversation) {
      setDraftConversationId(conversationId)
      setDraftMessages((previous) => [...previous, userMessage])
    } else {
      setConversationMessages((previous) => [...previous, userMessage])
    }

    setMessage('')
    setSendError('')
    setIsSending(true)

    try {
      const answer = await sendChatMessage({ query, conversationId })
      const assistantMessage = {
        eventId: crypto.randomUUID(),
        role: 'ASSISTANT',
        content: answer,
      }

      if (isNewConversation) {
        setDraftMessages((previous) => [...previous, assistantMessage])
        setSelectedConversationId(conversationId)
        setDraftConversationId(null)
      } else {
        setConversationMessages((previous) => [...previous, assistantMessage])
      }

      // Refreshing the sidebar is a separate operation. If it fails, the
      // successful chat response must not be treated as a failed submission.
      try {
        await refreshConversations()
      } catch (refreshError) {
        if (refreshError.name === 'AuthenticationRequiredError') {
          window.location.assign('/oauth2/authorization/identity-server')
          return
        }

        setConversationsError('Your reply was received, but the conversation list could not be refreshed.')
      }
    } catch (error) {
      if (error.name === 'AuthenticationRequiredError') {
        window.location.assign('/oauth2/authorization/identity-server')
        return
      }

      // Remove the optimistic message because the server response was not confirmed.
      if (isNewConversation) {
        setDraftMessages((previous) => previous.filter(
          (item) => item.eventId !== userMessage.eventId,
        ))
      } else {
        setConversationMessages((previous) => previous.filter(
          (item) => item.eventId !== userMessage.eventId,
        ))
      }

      // Keep the user's text so they can review it before deciding what to do next.
      setMessage(query)
      setSendError(
        `${error.message || 'Unable to send your message.'} ` +
        'The request may have reached the server. Check the conversation history before sending it again.',
      )
    } finally {
      setIsSending(false)
    }
  }

  const activeConversation = conversations.find(
    (conversation) => conversation.conversationId === selectedConversationId,
  )
  const visibleMessages = selectedConversationId ? conversationMessages : draftMessages

  return (
    <div className="app-shell">
      <Sidebar
        conversations={conversations}
        isLoading={conversationsLoading}
        error={conversationsError}
        selectedConversationId={selectedConversationId}
        onSelectConversation={handleSelectConversation}
        onNewChat={handleNewChat}
      />
      <main className="chat-workspace">
        <header className="workspace-header">
          <div className="mobile-brand"><span className="brand-mark"><Icon name="package" size={19} /></span> Orderly</div>
          <span className="workspace-title">{activeConversation?.title || 'New conversation'}</span>
          <div className="connection-status"><span /> API connected</div>
        </header>
        <section className="chat-content" aria-label="Conversation">
          {isRestoringConversation || (selectedConversationId && messagesLoading) ? (
            <div className="conversation-feedback">Loading conversation...</div>
          ) : messagesError ? (
            <div className="conversation-feedback conversation-feedback-error" role="alert">{messagesError}</div>
          ) : visibleMessages.length > 0 ? (
            <MessageList messages={visibleMessages} isSending={isSending} />
          ) : (
            <WelcomePanel onChooseSuggestion={handleSuggestion} />
          )}
          {sendError && <div className="send-error" role="alert">{sendError}</div>}
        </section>
        <MessageComposer
          message={message}
          onMessageChange={setMessage}
          onSubmit={handleSubmit}
          isSending={isSending}
        />
      </main>
    </div>
  )
}

export default App
