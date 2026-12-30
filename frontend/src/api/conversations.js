export async function getConversations(signal) {
  const response = await fetch('/api/conversations', {
    signal,
  })

  if (!response.ok) {
    throw new Error(`Unable to load conversations (HTTP ${response.status})`)
  }

  const contentType = response.headers.get('content-type') ?? ''

  if (!contentType.includes('application/json')) {
    throw new Error('The server returned an unexpected response. You may need to sign in.')
  }

  return response.json()
}
