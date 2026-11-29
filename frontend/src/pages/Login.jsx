import { useState } from 'react'
import { useAuth } from '../context/AuthContext.jsx'
import ErrorBanner from '../components/ErrorBanner.jsx'
import { buttonClass, inputClass, labelClass } from '../ui.js'

const DEMO_ACCOUNTS = [
  { username: 'priya', password: 'priya123', role: 'Receptionist' },
  { username: 'meena', password: 'meena123', role: 'Housekeeper' },
  { username: 'arjun', password: 'arjun123', role: 'Manager' },
]

export default function Login() {
  const { login } = useAuth()
  const [username, setUsername] = useState('priya')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(username, password)
    } catch (e) {
      setError(e)
    } finally {
      setBusy(false)
    }
  }

  function useDemo(account) {
    setUsername(account.username)
    setPassword(account.password)
  }

  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      {/* Left: decorative welcome panel */}
      <div className="relative hidden overflow-hidden bg-linear-to-br from-ink-950 via-ink-900 to-ink-700 p-12 text-white lg:flex lg:flex-col lg:justify-between">
        <div className="animate-float absolute -right-24 -top-24 h-96 w-96 rounded-full bg-gold-500/20 blur-3xl" />
        <div className="animate-float absolute -bottom-32 -left-20 h-96 w-96 rounded-full bg-indigo-500/20 blur-3xl [animation-delay:-3s]" />
        <div className="absolute inset-0 opacity-[0.07] [background-image:radial-gradient(white_1px,transparent_1px)] [background-size:24px_24px]" />

        <div className="relative flex items-center gap-3">
          <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-linear-to-br from-gold-300 to-gold-600 font-display text-2xl font-bold text-ink-900">A</div>
          <div className="font-display text-2xl font-bold">The Aurora</div>
        </div>
        <div className="relative">
          <p className="text-sm uppercase tracking-[0.3em] text-gold-400">Staff portal</p>
          <h1 className="mt-3 font-display text-5xl font-bold leading-tight">
            Every stay,<br />
            <span className="bg-linear-to-r from-gold-200 to-gold-500 bg-clip-text text-transparent">perfectly managed.</span>
          </h1>
          <p className="mt-4 max-w-md text-slate-300">
            Bookings, billing, housekeeping and reports for all thirty-six rooms, in one place.
          </p>
        </div>
        <p className="relative text-xs text-slate-500">Advanced OOP course project</p>
      </div>

      {/* Right: the login form */}
      <div className="flex items-center justify-center p-6">
        <form onSubmit={handleSubmit} className="card animate-fade-up w-full max-w-md space-y-5 p-8">
          <div>
            <h2 className="font-display text-3xl font-bold">Welcome back</h2>
            <p className="mt-1 text-slate-500">Sign in to continue to your desk.</p>
          </div>
          <ErrorBanner error={error} />
          <div>
            <label className={labelClass}>Username</label>
            <input className={inputClass} value={username} onChange={(e) => setUsername(e.target.value)} autoFocus />
          </div>
          <div>
            <label className={labelClass}>Password</label>
            <input type="password" className={inputClass} value={password} onChange={(e) => setPassword(e.target.value)} />
          </div>
          <button className={buttonClass + ' w-full'} disabled={busy}>
            {busy ? 'Signing in…' : 'Sign in'}
          </button>

          <div className="border-t border-slate-100 pt-4">
            <p className="label">Demo accounts (click to fill in)</p>
            <div className="grid grid-cols-3 gap-2">
              {DEMO_ACCOUNTS.map((account) => (
                <button type="button" key={account.username} onClick={() => useDemo(account)}
                        className="cursor-pointer rounded-xl border border-slate-200 bg-white px-2 py-2 text-center transition hover:border-gold-400 hover:bg-gold-200/30">
                  <div className="text-sm font-semibold capitalize">{account.username}</div>
                  <div className="text-[0.7rem] text-slate-500">{account.role}</div>
                </button>
              ))}
            </div>
          </div>
        </form>
      </div>
    </div>
  )
}
