import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getBookings } from '../api/bookings.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import PageHeader from '../components/PageHeader.jsx'
import StatusBadge from '../components/StatusBadge.jsx'
import { cardClass, inputClass } from '../ui.js'
import { formatDate, isWeekendNight, nightsOf } from '../dates.js'

const STATUSES = ['', 'PENDING', 'CONFIRMED', 'CHECKED_IN', 'CHECKED_OUT', 'CANCELLED', 'NO_SHOW']

export default function BookingList() {
  const [status, setStatus] = useState('')
  const [bookings, setBookings] = useState([])
  const [error, setError] = useState(null)

  useEffect(() => {
    getBookings(status).then(setBookings).catch(setError)
  }, [status])

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <PageHeader title="Bookings" subtitle="Every reservation in the hotel" />
        <select className={inputClass + ' max-w-48'} value={status} onChange={(e) => setStatus(e.target.value)}>
          {STATUSES.map((s) => (
            <option key={s} value={s}>{s === '' ? 'All statuses' : s}</option>
          ))}
        </select>
      </div>
      <ErrorBanner error={error} onClose={() => setError(null)} />

      <div className={cardClass + ' overflow-x-auto p-0'}>
        <table className="w-full text-sm">
          <thead className="bg-slate-50/80">
            <tr>
              <th>Booking</th>
              <th>Guest</th>
              <th>Room</th>
              <th>Dates</th>
              <th>Status</th>
              <th className="text-right">Total</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((b) => (
              <tr key={b.id} className="border-t border-slate-100 hover:bg-slate-50">
                <td>
                  <Link to={'/bookings/' + b.id} className="font-mono font-medium text-gold-600 hover:text-gold-500 hover:underline">{b.id}</Link>
                </td>
                <td>{b.guestId}</td>
                <td>{b.roomNumber} ({b.roomType})</td>
                <td>
                  {formatDate(b.checkIn)} → {formatDate(b.checkOut)}
                  {nightsOf(b.checkIn, b.checkOut).some(isWeekendNight) && (
                    <span className="ml-2 rounded-full bg-violet-100 px-2 py-0.5 text-[0.7rem] font-semibold text-violet-700">weekend</span>
                  )}
                </td>
                <td><StatusBadge status={b.status} /></td>
                <td className="text-right">{b.total.formatted}</td>
              </tr>
            ))}
            {bookings.length === 0 && (
              <tr><td colSpan="6" className="p-4 text-center text-slate-500">No bookings.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  )
}
