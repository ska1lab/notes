const TOKEN_KEY = 'notes_satoken'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token)
  } else {
    localStorage.removeItem(TOKEN_KEY)
  }
}

export async function apiRequest(url, options = {}) {
  const headers = new Headers(options.headers || {})
  if (!headers.has('Content-Type') && options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }
  const token = getToken()
  if (token) {
    headers.set('satoken', token)
  }

  const res = await fetch(url, {
    ...options,
    headers
  })

  const payload = await res.json().catch(() => ({
    code: res.status,
    message: '响应解析失败',
    data: null
  }))

  if (res.status === 401) {
    setToken('')
    const err = new Error(payload.message || '请先登录')
    err.status = 401
    throw err
  }

  if (!res.ok || payload.code !== 200) {
    const err = new Error(payload.message || '请求失败')
    err.status = res.status
    throw err
  }

  return payload.data
}

/**
 * 流式调用后端 SSE 接口（POST + satoken 请求头）。
 */
export async function streamAiChat(body, { onToken, onTool, onError, onDone, signal } = {}) {
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'text/event-stream'
  }
  const token = getToken()
  if (token) {
    headers.satoken = token
  }

  const res = await fetch('/api/ai/chat/stream', {
    method: 'POST',
    headers,
    body: JSON.stringify(body),
    signal
  })

  if (res.status === 401) {
    setToken('')
    const err = new Error('登录已失效，请重新登录')
    err.status = 401
    throw err
  }

  if (!res.ok || !res.body) {
    const payload = await res.json().catch(() => null)
    throw new Error(payload?.message || `AI 请求失败 (${res.status})`)
  }

  const reader = res.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  const processFrame = (rawFrame) => {
    const lines = rawFrame.split(/\r?\n/)
    const dataLines = []
    for (const line of lines) {
      if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trimStart())
      }
    }
    if (dataLines.length === 0) return

    const jsonText = dataLines.join('\n')
    try {
      const event = JSON.parse(jsonText)
      if (event.type === 'token' && event.content) {
        onToken?.(event.content)
      } else if (event.type === 'tool') {
        onTool?.(event)
      } else if (event.type === 'error') {
        onError?.(event.content || 'AI 响应异常')
      } else if (event.type === 'done') {
        onDone?.()
      }
    } catch {
      // 忽略非 JSON 心跳或片段
    }
  }

  while (true) {
    const { done, value } = await reader.read()
    if (done) break

    buffer += decoder.decode(value, { stream: true })
    const frames = buffer.split(/\r?\n\r?\n/)
    buffer = frames.pop() ?? ''
    for (const frame of frames) {
      if (frame.trim()) {
        processFrame(frame)
      }
    }
  }

  if (buffer.trim()) {
    processFrame(buffer)
  }
  onDone?.()
}
