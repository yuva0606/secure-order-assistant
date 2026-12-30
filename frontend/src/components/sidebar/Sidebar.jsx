import Icon from '../common/Icon'

export default function Sidebar({
  conversations,
  isLoading,
  error,
  selectedConversationId,
  onSelectConversation,
  onNewChat,
}) {
  return (
    <aside className="sidebar">
      <div className="sidebar-brand">
        <div className="brand-mark"><Icon name="package" size={21} /></div>
        <span>Orderly</span>
        <button className="icon-button sidebar-toggle" aria-label="Toggle sidebar">
          <Icon name="menu" />
        </button>
      </div>

      <button className="new-chat-button" type="button" onClick={onNewChat}>
        <Icon name="plus" size={18} />
        <span>New chat</span>
        <span className="shortcut">⌘ K</span>
      </button>

      <button className="search-button" type="button">
        <Icon name="search" size={18} />
        <span>Search conversations</span>
      </button>

      <div className="history-section">
        <p className="section-label">YOUR WORKSPACE</p>

        {isLoading && <div className="history-message">Loading conversations...</div>}

        {!isLoading && error && (
          <div className="history-message history-error" role="alert">{error}</div>
        )}

        {!isLoading && !error && conversations.length === 0 && (
          <div className="history-empty">
            <Icon name="message" size={19} />
            <span>Your conversations will appear here.</span>
          </div>
        )}

        {!isLoading && !error && conversations.length > 0 && (
          <ul className="conversation-list">
            {conversations.map((conversation) => (
              <li key={conversation.conversationId}>
                <button
                  className={`conversation-item ${selectedConversationId === conversation.conversationId ? 'conversation-item-active' : ''}`}
                  type="button"
                  onClick={() => onSelectConversation(conversation.conversationId)}
                  aria-current={selectedConversationId === conversation.conversationId ? 'page' : undefined}
                >
                  <Icon name="message" size={17} />
                  <span>{conversation.title || 'New conversation'}</span>
                </button>
              </li>
            ))}
          </ul>
        )}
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
