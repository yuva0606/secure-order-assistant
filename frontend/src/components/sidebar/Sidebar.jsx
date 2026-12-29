import Icon from '../common/Icon'

export default function Sidebar() {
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
