import { api, setToken } from './client.js'

export async function login(username, password) {
  const result = await api('/api/auth/login', { method: 'POST', body: { username, password } })
  setToken(result.token)
  return result.staff
}

export function me() {
  return api('/api/auth/me')
}

export async function logout() {
  try {
    await api('/api/auth/logout', { method: 'POST' })
  } finally {
    setToken(null)
  }
}
