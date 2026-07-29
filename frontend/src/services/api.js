const BASE = '/api/debate'

export async function fetchHistory() {
  const res = await fetch(`${BASE}/list`)
  return res.json()
}

export async function submitVote(tempId, vote) {
  const res = await fetch(`${BASE}/${tempId}/vote`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ vote })
  })
  return res.json()
}

export function startDebate(topic, rounds, onEvent, onError, onDone) {
  fetch(`${BASE}/start`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ topic, rounds })
  }).then(async response => {
    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })

      while (buffer.includes('\n\n')) {
        const idx = buffer.indexOf('\n\n')
        const eventStr = buffer.substring(0, idx)
        buffer = buffer.substring(idx + 2)
        parseAndDispatch(eventStr, onEvent)
      }
    }

    if (buffer.trim()) {
      parseAndDispatch(buffer, onEvent)
    }
    onDone()
  }).catch(err => {
    onError(err.message)
    onDone()
  })
}

function parseAndDispatch(eventStr, onEvent) {
  if (!eventStr) return

  const eventMatch = eventStr.match(/event:\s*(\S+)/)
  const dataIndex = eventStr.indexOf('data:')
  
  if (eventMatch && dataIndex !== -1) {
    const eventType = eventMatch[1].trim()
    const eventData = eventStr.substring(dataIndex + 5).trim()

    try {
      const data = JSON.parse(eventData)
      onEvent({ type: eventType, ...data })
    } catch {
      onEvent({ type: eventType, content: eventData })
    }
  }
}
