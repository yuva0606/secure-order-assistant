class ApiError extends Error {
  constructor(message, status) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

class NetworkError extends Error {
  constructor() {
    super('Unable to reach the server. Check your connection and try again.')
    this.name = 'NetworkError'
  }
}

async function fetchResponse(url, options, fallbackMessage) {
  let response

  try {
    response = await fetch(url, options)
  } catch (error) {
    if (error.name === 'AbortError') {
      throw error
    }

    if (error instanceof TypeError) {
      throw new NetworkError()
    }

    throw error
  }

  if (response.status === 401) {
    const error = new Error('Your session has expired. Sign in again to continue.')
    error.name = 'AuthenticationRequiredError'
    throw error
  }

  if (!response.ok) {
    const message = response.status >= 500
      ? 'The server encountered an error. Please try again later.'
      : response.status === 429
        ? 'Too many requests. Wait a moment before trying again.'
        : `${fallbackMessage} (HTTP ${response.status})`

    throw new ApiError(message, response.status)
  }

  return response
}

async function readJsonResponse(response) {
  const contentType = response.headers.get('content-type') ?? ''
  if (!contentType.includes('application/json')) {
    throw new Error('The server returned an unexpected response.')
  }

  return response.json()
}

export async function getConversations(signal) {
  const response = await fetchResponse(
    '/api/conversations',
    { signal, credentials: 'same-origin' },
    'Unable to load conversations',
  )

  return readJsonResponse(response)
}

export async function getConversationMessages(conversationId, signal) {
  const response = await fetchResponse(
    `/api/conversations/${encodeURIComponent(conversationId)}/messages`,
    { signal, credentials: 'same-origin' },
    'Unable to load conversation messages',
  )

  return readJsonResponse(response)
}

export async function sendChatMessage({ query, conversationId, signal }) {
  const response = await fetchResponse(
    '/api/ai/chat',
    {
      method: 'POST',
      signal,
      credentials: 'same-origin',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ query, conversationId }),
    },
    'Unable to send message',
  )

  return response.text()
}
