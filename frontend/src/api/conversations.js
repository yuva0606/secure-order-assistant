async function readResponse(response, fallbackMessage) {
  if (response.status === 401) {
    const error = new Error('Authentication is required.')
    error.name = 'AuthenticationRequiredError'
    throw error
  }

  if (!response.ok) {
    throw new Error(`${fallbackMessage} (HTTP ${response.status})`)
  }

  return response
}

export async function getConversations(signal) {
  const response = await fetch('/api/conversations', {
    signal,
    credentials: 'same-origin',
  })

  await readResponse(response, 'Unable to load conversations')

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

  await readResponse(response, 'Unable to load conversation messages')

  const contentType = response.headers.get('content-type') ?? ''
  if (!contentType.includes('application/json')) {
    throw new Error('The server returned an unexpected response.')
  }

  return response.json()
}

export async function sendChatMessage({ query, conversationId, signal }) {
  const response = await fetch('/api/ai/chat', {
    method: 'POST',
    signal,
    credentials: 'same-origin',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ query, conversationId }),
  })

  await readResponse(response, 'Unable to send message')

  return response.text()
}
