import { useEffect, useState } from 'react'
import { getRooms } from '../api/rooms.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import PageHeader from '../components/PageHeader.jsx'

// Gradient of each room tile by status.
const TILE = {
  AVAILABLE: 'from-emerald-400 to-teal-600 shadow-emerald-500/30',
  OCCUPIED: 'from-indigo-500 to-violet-700 shadow-indigo-500/30',
  DIRTY: 'from-rose-400 to-pink-600 shadow-rose-500/30',
  CLEANING: 'from-amber-300 to-orange-500 shadow-amber-500/30',
  MAINTENANCE: 'from-slate-400 to-slate-600 shadow-slate-500/30',
}

export default function RoomBoard() {
  const [rooms, setRooms] = useState([])
  const [error, setError] = useState(null)

  // Load now, then refresh every 10 seconds so the board stays up to date.
  useEffect(() => {
    const load = () => getRooms().then(setRooms).catch(setError)
    load()
    const timer = setInterval(load, 10_000)
    return () => clearInterval(timer)
  }, [])

  const floors = [...new Set(rooms.map((room) => room.floor))].sort((a, b) => b - a)
  const count = (status) => rooms.filter((room) => room.status === status).length

  return (
    <>
      <PageHeader title="Room board" subtitle="Live view of every room · refreshes every 10 seconds" />
      <ErrorBanner error={error} onClose={() => setError(null)} />

      <div className="flex flex-wrap gap-2">
        {Object.entries(TILE).map(([status, colours]) => (
          <span key={status} className="card flex items-center gap-2 !px-3 !py-1.5 text-sm">
            <span className={'h-3 w-3 rounded-full bg-linear-to-br ' + colours} />
            <span className="capitalize text-slate-600">{status.toLowerCase()}</span>
            <span className="font-semibold">{count(status)}</span>
          </span>
        ))}
      </div>

      {floors.map((floor) => (
        <section key={floor} className="card">
          <h2 className="mb-4 flex items-center gap-3 font-display text-lg font-bold">
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-ink-900 text-sm text-gold-300">{floor}</span>
            Floor {floor}
          </h2>
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4 xl:grid-cols-8">
            {rooms.filter((room) => room.floor === floor).map((room) => (
              <div key={room.id}
                   className={'group relative overflow-hidden rounded-2xl bg-linear-to-br p-4 text-white shadow-lg transition duration-300 hover:-translate-y-1 hover:shadow-xl ' + TILE[room.status]}>
                <div className="absolute -right-4 -top-4 h-16 w-16 rounded-full bg-white/15 transition duration-500 group-hover:scale-150" />
                <div className="relative font-display text-3xl font-bold">{room.number}</div>
                <div className="relative text-xs uppercase tracking-wider opacity-90">{room.type}</div>
                <div className="relative mt-3 inline-block rounded-full bg-white/20 px-2 py-0.5 text-[0.7rem] font-semibold backdrop-blur">
                  {room.status.toLowerCase()}
                </div>
              </div>
            ))}
          </div>
        </section>
      ))}
    </>
  )
}
