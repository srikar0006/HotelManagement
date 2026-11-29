// A tiny wrapper around fetch() that every API file uses.
// - adds the login token to each request
// - turns JSON error bodies {code, message} from the backend into a normal JavaScript Error

export const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080'

const TOKEN_KEY = 'hotel-token'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token)
  } else {
    localStorage.removeItem(TOKEN_KEY)
  }
}

// A fresh random key, so that pressing "Book" twice never books (or charges) twice.
export function newIdempotencyKey() {
  return crypto.randomUUID()
}

// Calls the API and returns the parsed JSON (or null for "204 No Content").
// Throws an Error whose message is the backend's own explanation.
export async function api(path, { method = 'GET', body, headers = {} } = {}) {
  const allHeaders = { ...headers }
  const token = getToken()
  if (token) {
    allHeaders['Authorization'] = 'Bearer ' + token
  }
  if (body !== undefined) {
    allHeaders['Content-Type'] = 'application/json'
  }

  let response
  try {
    response = await fetch(API_URL + path, {
      method,
      headers: allHeaders,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new Error('Cannot reach the server at ' + API_URL + '. Is the backend running?')
  }

  if (response.status === 204) {
    return null
  }
  const data = await response.json().catch(() => null)

  if (!response.ok) {
    const error = new Error(data?.message || 'Request failed with status ' + response.status)
    error.status = response.status
    error.code = data?.code
    if (response.status === 401) {
      setToken(null)
      window.dispatchEvent(new Event('hotel-logged-out'))
    }
    throw error
  }
  return data
}

// Builds "?a=1&b=2", leaving out empty values.
export function query(params) {
  const parts = Object.entries(params)
    .filter(([, value]) => value !== undefined && value !== null && value !== '')
    .map(([key, value]) => encodeURIComponent(key) + '=' + encodeURIComponent(value))
  return parts.length ? '?' + parts.join('&') : ''
}
