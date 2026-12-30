export async function getConversations(signal) {
  const response = await fetch('/api/conversations', {
    signal,
    credentials: 'same-origin',
  })

  if (response.status === 401) {
    const error = new Error('Authentication is required to load conversations.')
    error.name = 'AuthenticationRequiredError'
    throw error
  }

  if (!response.ok) {
    throw new Error(`Unable to load conversations (HTTP ${response.status})`)
  }

  const contentType = response.headers.get('content-type') ?? ''

  if (!contentType.includes('application/json')) {
    throw new Error('The server returned an unexpected response.')
  }

  return response.json()
}

export async function getConversationMessages(conversationId, signal) {
  const response = await fetch(
    `/api/conversations/${encodeURIComponent(conversationId)}/messages`,
    {
      signal,
      credentials: 'same-origin',
    },
  )

  if (response.status === 401) {
    const error = new Error('Authentication is required to load this conversation.')
    error.name = 'AuthenticationRequiredError'
    throw error
  }

  if (!response.ok) {
    throw new Error(`Unable to load conversation messages (HTTP ${response.status})`)
  }

  const contentType = response.headers.get('content-type') ?? ''

  if (!contentType.includes('application/json')) {
    throw new Error('The server returned an unexpected response.')
  }

  return response.json()
}
