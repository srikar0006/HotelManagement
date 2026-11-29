import { NavLink } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import Icon from './Icon.jsx'

// Each link is shown only if the user's role has the permission it needs.
const LINKS = [
  { to: '/', label: 'Dashboard', icon: 'home', permission: null },
  { to: '/rooms', label: 'Room board', icon: 'grid', permission: null },
  { to: '/search', label: 'Find a room', icon: 'search', permission: 'QUOTE' },
  { to: '/bookings/new', label: 'New booking', icon: 'plus', permission: 'BOOK' },
  { to: '/bookings', label: 'Bookings', icon: 'list', permission: 'VIEW_BOOKINGS' },
  { to: '/guests', label: 'Guests', icon: 'users', permission: 'VIEW_BOOKINGS' },
  { to: '/housekeeping', label: 'Housekeeping', icon: 'sparkles', permission: 'HOUSEKEEPING' },
  { to: '/reports', label: 'Reports', icon: 'chart', permission: 'VIEW_REPORTS' },
]

// A dark sidebar on big screens; on phones it becomes a bar at the top.
export default function Navbar() {
  const { user, logout, can } = useAuth()
  const visibleLinks = LINKS.filter((link) => link.permission === null || can(link.permission))
  const initials = user.name.split(' ').map((part) => part[0]).join('').slice(0, 2)

  return (
    <aside className="relative z-10 flex flex-col bg-linear-to-b from-ink-900 via-ink-900 to-ink-950 text-slate-300
                      lg:fixed lg:inset-y-0 lg:left-0 lg:w-64">
      <div className="flex items-center gap-3 px-6 py-6">
        <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-linear-to-br from-gold-300 to-gold-600
                        font-display text-lg font-bold text-ink-900 shadow-lg shadow-gold-500/30">A</div>
        <div>
          <div className="font-display text-xl font-bold leading-none text-white">The Aurora</div>
          <div className="text-[0.65rem] uppercase tracking-[0.25em] text-gold-400">Hotel & Suites</div>
        </div>
      </div>

      <nav className="flex gap-1 overflow-x-auto px-3 pb-3 lg:flex-1 lg:flex-col lg:overflow-visible">
        {visibleLinks.map((link) => (
          <NavLink
            key={link.to}
            to={link.to}
            end
            className={({ isActive }) =>
              'group relative flex shrink-0 items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition ' +
              (isActive ? 'bg-white/10 text-white' : 'hover:bg-white/5 hover:text-white')
            }
          >
            {({ isActive }) => (
              <>
                <span className={'absolute left-0 top-2 bottom-2 w-1 rounded-r-full bg-gold-400 transition ' +
                                 (isActive ? 'opacity-100' : 'opacity-0')} />
                <Icon name={link.icon} className={'h-5 w-5 ' + (isActive ? 'text-gold-400' : 'text-slate-400 group-hover:text-gold-300')} />
                {link.label}
              </>
            )}
          </NavLink>
        ))}
      </nav>

      <div className="m-3 flex items-center gap-3 rounded-2xl bg-white/5 p-3">
        <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-linear-to-br from-ink-600 to-ink-700
                        text-sm font-bold text-gold-300 ring-2 ring-gold-500/40">{initials}</div>
        <div className="min-w-0 flex-1">
          <div className="truncate text-sm font-semibold text-white">{user.name}</div>
          <div className="text-xs capitalize text-slate-400">{user.role.toLowerCase()}</div>
        </div>
        <button onClick={logout} title="Log out"
                className="cursor-pointer rounded-lg p-2 text-slate-400 transition hover:bg-white/10 hover:text-white">
          <Icon name="logout" />
        </button>
      </div>
    </aside>
  )
}
