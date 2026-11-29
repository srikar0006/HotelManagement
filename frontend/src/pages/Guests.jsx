import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import { getGuestBookings, getGuests, registerGuest } from '../api/guests.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import PageHeader from '../components/PageHeader.jsx'
import StatusBadge from '../components/StatusBadge.jsx'
import { buttonClass, cardClass, inputClass, labelClass } from '../ui.js'
import DateInput from '../components/DateInput.jsx'
import { formatDate } from '../dates.js'

const EMPTY_GUEST = { name: '', email: '', phone: '', dateOfBirth: '', idProofType: 'AADHAAR', idProofNumber: '' }

export default function Guests() {
  const { can } = useAuth()
  const [guests, setGuests] = useState([])
  const [selected, setSelected] = useState(null)
  const [bookings, setBookings] = useState([])
  const [form, setForm] = useState(EMPTY_GUEST)
  const [error, setError] = useState(null)
  const [message, setMessage] = useState('')

  function load() {
    getGuests().then(setGuests).catch(setError)
  }

  useEffect(load, [])

  useEffect(() => {
    if (selected) {
      getGuestBookings(selected.id).then(setBookings).catch(setError)
    }
  }, [selected])

  async function handleRegister(event) {
    event.preventDefault()
    setError(null)
    try {
      const guest = await registerGuest(form)
      setMessage('Registered ' + guest.name + ' as ' + guest.id)
      setForm(EMPTY_GUEST)
      load()
    } catch (e) {
      setError(e)
    }
  }

  return (
    <div className="space-y-4">
      <PageHeader title="Guests" subtitle="Click a guest to see their stays" />
      <ErrorBanner error={error} onClose={() => setError(null)} />
      {message && <p className="rounded bg-green-50 p-2 text-green-800">{message}</p>}

      <div className="grid gap-4 lg:grid-cols-3">
        <div className={cardClass + ' overflow-x-auto p-0 lg:col-span-2'}>
          <table className="w-full text-sm">
            <thead className="bg-slate-50/80">
              <tr><th>Name</th><th>Contact</th><th>Tier</th><th>ID</th></tr>
            </thead>
            <tbody>
              {guests.map((g) => (
                <tr key={g.id} onClick={() => setSelected(g)}
                    className={'cursor-pointer border-t border-slate-100 hover:bg-slate-50 ' + (selected?.id === g.id ? 'bg-gold-200/40' : '')}>
                  <td>
                    {g.name}
                    {g.blacklisted && <span className="ml-2 rounded bg-red-100 px-1 text-xs text-red-700">blacklisted</span>}
                  </td>
                  <td>{g.email}<br /><span className="text-slate-500">{g.phone}</span></td>
                  <td>{g.tier}</td>
                  <td className="p-2 font-mono text-xs">{g.id}<br />{g.idProof}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        {can('MANAGE_GUESTS') && (
          <form onSubmit={handleRegister} className={cardClass + ' space-y-2'}>
            <h2 className="font-display text-xl font-bold">Register a guest</h2>
            {[['name', 'Full name'], ['email', 'Email'], ['phone', 'Mobile number']].map(([field, label]) => (
              <div key={field}>
                <label className={labelClass}>{label}</label>
                <input className={inputClass} value={form[field]} onChange={(e) => setForm({ ...form, [field]: e.target.value })} />
              </div>
            ))}
            <div>
              <label className={labelClass}>Date of birth (must be 18+)</label>
              <DateInput value={form.dateOfBirth} onChange={(value) => setForm({ ...form, dateOfBirth: value })} />
            </div>
            <div className="grid grid-cols-2 gap-2">
              <div>
                <label className={labelClass}>ID type</label>
                <select className={inputClass} value={form.idProofType} onChange={(e) => setForm({ ...form, idProofType: e.target.value })}>
                  <option>AADHAAR</option><option>PASSPORT</option><option>DRIVING_LICENCE</option><option>VOTER_ID</option>
                </select>
              </div>
              <div>
                <label className={labelClass}>ID number</label>
                <input className={inputClass} value={form.idProofNumber} onChange={(e) => setForm({ ...form, idProofNumber: e.target.value })} />
              </div>
            </div>
            <button className={buttonClass + ' w-full'}>Register</button>
          </form>
        )}
      </div>

      {selected && (
        <div className={cardClass}>
          <h2 className="mb-3 font-display text-xl font-bold">Bookings of {selected.name}</h2>
          {bookings.length === 0 && <p className="text-sm text-slate-500">No bookings yet.</p>}
          <ul className="space-y-1 text-sm">
            {bookings.map((b) => (
              <li key={b.id} className="flex items-center gap-2">
                <Link to={'/bookings/' + b.id} className="font-mono font-medium text-gold-600 hover:text-gold-500 hover:underline">{b.id}</Link>
                <StatusBadge status={b.status} /> room {b.roomNumber}, {formatDate(b.checkIn)} → {formatDate(b.checkOut)}, {b.total.formatted}
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  )
}
