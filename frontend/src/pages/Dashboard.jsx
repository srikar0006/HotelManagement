import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts'
import { useAuth } from '../context/AuthContext.jsx'
import { getRooms } from '../api/rooms.js'
import { getBookings } from '../api/bookings.js'
import { getTasks } from '../api/housekeeping.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import Icon from '../components/Icon.jsx'
import PageHeader from '../components/PageHeader.jsx'
import StatusBadge from '../components/StatusBadge.jsx'
import { today } from '../dates.js'

// Colours of the room-status donut (same family as the room board).
const STATUS_COLOURS = {
  AVAILABLE: '#10b981',
  OCCUPIED: '#6366f1',
  DIRTY: '#f43f5e',
  CLEANING: '#f59e0b',
  MAINTENANCE: '#64748b',
}

function greeting() {
  const hour = new Date().getHours()
  if (hour < 12) return 'Good morning'
  if (hour < 17) return 'Good afternoon'
  return 'Good evening'
}

export default function Dashboard() {
  const { user, can } = useAuth()
  const [rooms, setRooms] = useState([])
  const [bookings, setBookings] = useState([])
  const [tasks, setTasks] = useState([])
  const [error, setError] = useState(null)

  useEffect(() => {
    getRooms().then(setRooms).catch(setError)
    if (can('VIEW_BOOKINGS')) {
      getBookings().then(setBookings).catch(setError)
    }
    getTasks().then(setTasks).catch(setError)
  }, [])

  const day = today()
  const arrivals = bookings.filter((b) => b.status === 'CONFIRMED' && b.checkIn === day)
  const inHouse = bookings.filter((b) => b.status === 'CHECKED_IN')
  const departures = inHouse.filter((b) => b.checkOut === day)

  const counts = {}
  rooms.forEach((room) => {
    counts[room.status] = (counts[room.status] || 0) + 1
  })
  const donut = Object.entries(counts).map(([status, value]) => ({ status, value }))
  const occupied = counts.OCCUPIED || 0
  const longDate = new Date().toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })

  return (
    <>
      <PageHeader title={greeting() + ', ' + user.name.split(' ')[0]} subtitle={longDate}>
        {can('BOOK') && (
          <Link to="/bookings/new" className="btn">
            <Icon name="plus" /> New booking
          </Link>
        )}
      </PageHeader>
      <ErrorBanner error={error} onClose={() => setError(null)} />

      {can('VIEW_BOOKINGS') && (
        <div className="grid gap-5 sm:grid-cols-3">
          <Stat label="Arrivals today" value={arrivals.length} icon="arrowIn" colours="from-sky-500 to-indigo-600" />
          <Stat label="Guests in house" value={inHouse.length} icon="key" colours="from-gold-400 to-amber-600" />
          <Stat label="Departures today" value={departures.length} icon="arrowOut" colours="from-fuchsia-500 to-rose-500" />
        </div>
      )}

      <div className="grid gap-5 lg:grid-cols-5">
        <div className="card lg:col-span-2">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-xl font-bold">Rooms right now</h2>
            <Link to="/rooms" className="text-sm font-semibold text-gold-600 hover:text-gold-500">Board →</Link>
          </div>
          <div className="relative h-56">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie data={donut} dataKey="value" nameKey="status" innerRadius="62%" outerRadius="90%"
                     paddingAngle={3} cornerRadius={6} stroke="none">
                  {donut.map((slice) => <Cell key={slice.status} fill={STATUS_COLOURS[slice.status]} />)}
                </Pie>
                <Tooltip />
              </PieChart>
            </ResponsiveContainer>
            <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
              <span className="font-display text-4xl font-bold">{rooms.length ? Math.round((occupied * 100) / rooms.length) : 0}%</span>
              <span className="text-xs uppercase tracking-wider text-slate-500">occupied</span>
            </div>
          </div>
          <div className="flex flex-wrap justify-center gap-2">
            {Object.entries(counts).map(([status, count]) => (
              <span key={status} className="flex items-center gap-1.5">
                <StatusBadge status={status} /> <span className="text-sm font-semibold">{count}</span>
              </span>
            ))}
          </div>
        </div>

        <div className="card lg:col-span-3">
          <h2 className="font-display text-xl font-bold">Today's arrivals</h2>
          {arrivals.length === 0 ? (
            <div className="flex h-48 flex-col items-center justify-center text-slate-400">
              <Icon name="calendar" className="mb-2 h-10 w-10" />
              No arrivals expected today.
            </div>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100">
              {arrivals.map((b) => (
                <li key={b.id}>
                  <Link to={'/bookings/' + b.id} className="flex items-center justify-between rounded-xl px-2 py-3 transition hover:bg-slate-50">
                    <span>
                      <span className="font-semibold">Room {b.roomNumber}</span>
                      <span className="ml-2 text-sm text-slate-500">{b.guestId} · {b.nights} night(s)</span>
                    </span>
                    <span className="font-mono text-xs text-slate-400">{b.id}</span>
                  </Link>
                </li>
              ))}
            </ul>
          )}

          {tasks.length > 0 && (
            <div className="mt-4 flex items-center gap-3 rounded-xl bg-amber-50 p-3 text-amber-800">
              <Icon name="sparkles" className="h-6 w-6 text-amber-500" />
              <span className="text-sm">
                <b>{tasks.length}</b> room(s) waiting for housekeeping: {tasks.map((task) => task.roomNumber).join(', ')}
              </span>
            </div>
          )}
        </div>
      </div>
    </>
  )
}

function Stat({ label, value, icon, colours }) {
  return (
    <div className="card card-hover relative overflow-hidden">
      <div className={'absolute -right-6 -top-6 h-24 w-24 rounded-full bg-linear-to-br opacity-15 ' + colours} />
      <div className={'mb-3 inline-flex h-11 w-11 items-center justify-center rounded-xl bg-linear-to-br text-white shadow-lg ' + colours}>
        <Icon name={icon} />
      </div>
      <div className="font-display text-4xl font-bold">{value}</div>
      <div className="text-sm text-slate-500">{label}</div>
    </div>
  )
}
