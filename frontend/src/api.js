const BASE = import.meta.env.VITE_API_URL || 'http://localhost:8080'

export async function api(path, method = 'GET', body) {
  const token = sessionStorage.getItem('token')
  let res
  try {
    res = await fetch(BASE + path, {
      method,
      headers: {
        ...(body && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: `Bearer ${token}` }),
      },
      body: body && JSON.stringify(body),
    })
  } catch {
    throw new Error('Cannot reach the server. Is the backend running?')
  }
  if (res.status === 401 && token) {
    sessionStorage.clear()
    location.reload()
  }
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.error || `Request failed (${res.status})`)
  return data
}
