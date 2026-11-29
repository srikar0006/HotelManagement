import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import { getGuests } from '../api/guests.js'
import { getQuote } from '../api/quotes.js'
import { createBooking } from '../api/bookings.js'
import { newIdempotencyKey } from '../api/client.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import PageHeader from '../components/PageHeader.jsx'
import PriceBreakdown from '../components/PriceBreakdown.jsx'
import { daysFromToday } from '../dates.js'
import { buttonClass, cardClass, inputClass, labelClass } from '../ui.js'
import DateInput from '../components/DateInput.jsx'
import WeekendNights from '../components/WeekendNights.jsx'

// Turns "4, 9" into [4, 9]; anything that is not a number is ignored.
function parseAges(text) {
  return text.split(',').map((part) => part.trim()).filter((part) => part !== '').map(Number).filter((n) => !isNaN(n))
}

export default function NewBooking() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const { can } = useAuth()

  const [form, setForm] = useState({
    guestId: 'G-1001',
    checkIn: params.get('checkIn') || daysFromToday(1),
    checkOut: params.get('checkOut') || daysFromToday(3),
    roomType: params.get('roomType') || 'DOUBLE',
    adults: Number(params.get('adults') || 2),
    childAges: '',
    extraBed: false,
    ratePlan: 'FLEXIBLE',
    couponCode: '',
    depositMethod: 'UPI',
  })
  const [guests, setGuests] = useState([])
  const [quote, setQuote] = useState(null)
  const [quoteError, setQuoteError] = useState(null)
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)
  // One key per version of the form: clicking "Book" twice sends the same key, so only one booking is made.
  const [idempotencyKey, setIdempotencyKey] = useState(newIdempotencyKey())

  useEffect(() => {
    if (can('VIEW_BOOKINGS')) {
      getGuests().then(setGuests).catch(setError)
    }
  }, [])

  // Live price: ask the server for a new quote 400 ms after the user stops typing.
  useEffect(() => {
    const timer = setTimeout(() => {
      getQuote(toRequest(form))
        .then((result) => {
          setQuote(result)
          setQuoteError(null)
        })
        .catch((e) => {
          setQuote(null)
          setQuoteError(e)
        })
    }, 400)
    return () => clearTimeout(timer)
  }, [form])

  function update(field, value) {
    setForm({ ...form, [field]: value })
    setIdempotencyKey(newIdempotencyKey())
  }

  function toRequest(f) {
    return {
      guestId: f.guestId,
      checkIn: f.checkIn,
      checkOut: f.checkOut,
      roomType: f.roomType === '' ? null : f.roomType,
      adults: Number(f.adults),
      childAges: parseAges(f.childAges),
      extraBed: f.extraBed,
      ratePlan: f.ratePlan,
      couponCode: f.couponCode,
      depositMethod: f.depositMethod,
    }
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setSaving(true)
    setError(null)
    try {
      const booking = await createBooking(toRequest(form), idempotencyKey)
      navigate('/bookings/' + booking.id)
    } catch (e) {
      setError(e)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="space-y-4">
      <PageHeader title="New booking" subtitle="The price updates live as you fill in the form" />
      <ErrorBanner error={error} onClose={() => setError(null)} />

      <div className="grid gap-6 lg:grid-cols-2">
        <form onSubmit={handleSubmit} className={cardClass + ' grid gap-3 sm:grid-cols-2'}>
          <div className="sm:col-span-2">
            <label className={labelClass}>Guest</label>
            {guests.length > 0 ? (
              <select className={inputClass} value={form.guestId} onChange={(e) => update('guestId', e.target.value)}>
                {guests.map((g) => (
                  <option key={g.id} value={g.id}>
                    {g.name} ({g.id}, {g.tier}){g.blacklisted ? ' – BLACKLISTED' : ''}
                  </option>
                ))}
              </select>
            ) : (
              <input className={inputClass} value={form.guestId} onChange={(e) => update('guestId', e.target.value)} />
            )}
          </div>
          <div>
            <label className={labelClass}>Check-in</label>
            <DateInput value={form.checkIn} onChange={(value) => update('checkIn', value)} />
          </div>
          <div>
            <label className={labelClass}>Check-out</label>
            <DateInput value={form.checkOut} onChange={(value) => update('checkOut', value)} />
          </div>
          <div className="sm:col-span-2">
            <WeekendNights checkIn={form.checkIn} checkOut={form.checkOut} />
          </div>
          <div>
            <label className={labelClass}>Room type</label>
            <select className={inputClass} value={form.roomType} onChange={(e) => update('roomType', e.target.value)}>
              <option value="">Any (cheapest)</option>
              <option>SINGLE</option>
              <option>DOUBLE</option>
              <option>SUITE</option>
            </select>
          </div>
          <div>
            <label className={labelClass}>Adults</label>
            <input type="number" min="1" className={inputClass} value={form.adults} onChange={(e) => update('adults', e.target.value)} />
          </div>
          <div>
            <label className={labelClass}>Children's ages (e.g. 4, 9)</label>
            <input className={inputClass} value={form.childAges} onChange={(e) => update('childAges', e.target.value)} />
          </div>
          <label className="flex items-center gap-2 pt-6 text-sm">
            <input type="checkbox" checked={form.extraBed} onChange={(e) => update('extraBed', e.target.checked)} />
            Extra bed (DOUBLE/SUITE only)
          </label>
          <div>
            <label className={labelClass}>Rate plan</label>
            <select className={inputClass} value={form.ratePlan} onChange={(e) => update('ratePlan', e.target.value)}>
              <option value="FLEXIBLE">Flexible (free cancellation &gt; 48h)</option>
              <option value="NON_REFUNDABLE">Non-refundable</option>
            </select>
          </div>
          <div>
            <label className={labelClass}>Coupon code</label>
            <input className={inputClass} value={form.couponCode} placeholder="WELCOME500"
                   onChange={(e) => update('couponCode', e.target.value)} />
          </div>
          <div>
            <label className={labelClass}>Pay deposit with</label>
            <select className={inputClass} value={form.depositMethod} onChange={(e) => update('depositMethod', e.target.value)}>
              <option>UPI</option>
              <option>CARD</option>
              <option>NET_BANKING</option>
              <option>WALLET</option>
              <option>CASH</option>
            </select>
          </div>
          <div className="sm:col-span-2">
            <button className={buttonClass + ' w-full'} disabled={saving || quote === null}>
              {saving ? 'Booking…' : quote ? 'Book and pay deposit of ' + quote.deposit.formatted : 'Book'}
            </button>
          </div>
        </form>

        <div>
          {quoteError && <ErrorBanner error={quoteError} />}
          <PriceBreakdown quote={quote} />
        </div>
      </div>
    </div>
  )
}
