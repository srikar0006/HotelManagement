import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { searchFreeRooms } from '../api/rooms.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import PageHeader from '../components/PageHeader.jsx'
import RoomCard from '../components/RoomCard.jsx'
import { daysFromToday } from '../dates.js'
import { buttonClass, inputClass, labelClass } from '../ui.js'
import DateInput from '../components/DateInput.jsx'

export default function RoomSearch() {
  const navigate = useNavigate()
  const [checkIn, setCheckIn] = useState(daysFromToday(1))
  const [checkOut, setCheckOut] = useState(daysFromToday(3))
  const [guests, setGuests] = useState(2)
  const [type, setType] = useState('')
  const [extraBed, setExtraBed] = useState(false)
  const [rooms, setRooms] = useState(null)
  const [error, setError] = useState(null)

  async function handleSearch(event) {
    event.preventDefault()
    setError(null)
    try {
      setRooms(await searchFreeRooms({ checkIn, checkOut, guests, type, extraBed }))
    } catch (e) {
      setError(e)
      setRooms(null)
    }
  }

  function bookRoom(room) {
    const params = new URLSearchParams({ checkIn, checkOut, roomType: room.type, adults: guests })
    navigate('/bookings/new?' + params.toString())
  }

  return (
    <div className="space-y-4">
      <PageHeader title="Find a room" subtitle="See what is free for any dates and party size" />
      <form onSubmit={handleSearch} className="grid items-end gap-3 sm:grid-cols-6">
        <div>
          <label className={labelClass}>Check-in</label>
          <DateInput value={checkIn} onChange={setCheckIn} />
        </div>
        <div>
          <label className={labelClass}>Check-out</label>
          <DateInput value={checkOut} onChange={setCheckOut} />
        </div>
        <div>
          <label className={labelClass}>Guests</label>
          <input type="number" min="1" className={inputClass} value={guests} onChange={(e) => setGuests(e.target.value)} />
        </div>
        <div>
          <label className={labelClass}>Type</label>
          <select className={inputClass} value={type} onChange={(e) => setType(e.target.value)}>
            <option value="">Any</option>
            <option>SINGLE</option>
            <option>DOUBLE</option>
            <option>SUITE</option>
          </select>
        </div>
        <label className="flex items-center gap-2 pb-2 text-sm">
          <input type="checkbox" checked={extraBed} onChange={(e) => setExtraBed(e.target.checked)} /> Extra bed
        </label>
        <button className={buttonClass}>Search</button>
      </form>

      <ErrorBanner error={error} onClose={() => setError(null)} />

      {rooms !== null && (
        <p className="text-sm text-slate-600">{rooms.length} room(s) free. Click a room to book that type.</p>
      )}
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {rooms !== null && rooms.map((room) => <RoomCard key={room.id} room={room} onSelect={bookRoom} />)}
      </div>
    </div>
  )
}
