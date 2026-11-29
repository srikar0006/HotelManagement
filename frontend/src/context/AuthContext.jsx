import { createContext, useContext, useEffect, useState } from 'react'
import * as authApi from '../api/auth.js'
import { getToken } from '../api/client.js'

// Shares "who is logged in" with every page, without passing it through props.
const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [checking, setChecking] = useState(true)

  // On start-up: if a token is saved, ask the server who it belongs to.
  useEffect(() => {
    if (!getToken()) {
      setChecking(false)
      return
    }
    authApi.me()
      .then(setUser)
      .catch(() => setUser(null))
      .finally(() => setChecking(false))
  }, [])

  // The API client fires this event when the server says 401 (token expired).
  useEffect(() => {
    const onLoggedOut = () => setUser(null)
    window.addEventListener('hotel-logged-out', onLoggedOut)
    return () => window.removeEventListener('hotel-logged-out', onLoggedOut)
  }, [])

  async function login(username, password) {
    const staff = await authApi.login(username, password)
    setUser(staff)
  }

  async function logout() {
    await authApi.logout().catch(() => {})
    setUser(null)
  }

  // True if the logged-in user's role has this permission, e.g. can('BOOK').
  function can(permission) {
    return user !== null && user.permissions.includes(permission)
  }

  return (
    <AuthContext.Provider value={{ user, checking, login, logout, can }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  return useContext(AuthContext)
}
