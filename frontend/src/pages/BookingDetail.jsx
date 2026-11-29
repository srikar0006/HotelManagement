import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import * as bookingsApi from '../api/bookings.js'
import * as billingApi from '../api/billing.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import StatusBadge from '../components/StatusBadge.jsx'
import { buttonClass, cardClass, inputClass, labelClass, secondaryButtonClass } from '../ui.js'
import WeekendNights from '../components/WeekendNights.jsx'
import { formatDate } from '../dates.js'

// Turns "1234.50" into 123450 paise using only whole numbers (no floating-point surprises).
function toPaise(text) {
  const [rupees, paise = ''] = text.trim().split('.')
  return Number(rupees || 0) * 100 + Number((paise + '00').slice(0, 2))
}

export default function BookingDetail() {
  const { id } = useParams()
  const { can } = useAuth()
  const [booking, setBooking] = useState(null)
  const [folio, setFolio] = useState(null)
  const [invoice, setInvoice] = useState(null)
  const [serviceTypes, setServiceTypes] = useState([])
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [payMethod, setPayMethod] = useState('CASH')
  const [payAmount, setPayAmount] = useState('')
  const [serviceType, setServiceType] = useState('BREAKFAST')
  const [quantity, setQuantity] = useState(1)

  async function load() {
    try {
      const b = await bookingsApi.getBooking(id)
      setBooking(b)
      const f = await billingApi.getFolio(id)
      setFolio(f)
      setPayAmount((f.balanceDue.paise / 100).toFixed(2))
      setInvoice(b.status === 'CHECKED_OUT' ? await billingApi.getInvoice(id) : null)
    } catch (e) {
      setError(e)
    }
  }

  useEffect(() => {
    load()
    billingApi.getServiceTypes().then(setServiceTypes).catch(() => {})
  }, [id])

  // Runs an action, shows the backend's error if it fails, and reloads the page data.
  async function run(action) {
    setBusy(true)
    setError(null)
    try {
      await action()
      await load()
    } catch (e) {
      setError(e)
    } finally {
      setBusy(false)
    }
  }

  function cancel() {
    const reason = window.prompt('Why is the booking cancelled?', 'Guest changed plans')
    if (reason !== null) {
      run(() => bookingsApi.cancelBooking(id, reason))
    }
  }

  if (!booking) {
    return <ErrorBanner error={error} />
  }

  // A button is enabled only if the state machine allows the action AND the user's role may do it.
  const allowed = (action, permission) => booking.allowedActions.includes(action) && can(permission) && !busy

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="font-display text-3xl font-bold tracking-tight sm:text-4xl">Booking <span className="font-mono text-gold-600">{booking.id}</span></h1>
        <StatusBadge status={booking.status} />
      </div>
      <ErrorBanner error={error} onClose={() => setError(null)} />

      <div className="grid gap-4 lg:grid-cols-2">
        <div className={cardClass}>
          <h2 className="mb-3 font-display text-xl font-bold">Stay</h2>
          <dl className="grid grid-cols-[8rem_1fr] gap-x-4 gap-y-2 text-sm">
            <dt className="text-slate-500">Guest</dt><dd>{booking.guestId}</dd>
            <dt className="text-slate-500">Room</dt><dd>{booking.roomNumber} ({booking.roomType})</dd>
            <dt className="text-slate-500">Dates</dt><dd>{formatDate(booking.checkIn)} → {formatDate(booking.checkOut)} ({booking.nights} nights)</dd>
            <dt className="text-slate-500">Nights</dt><dd><WeekendNights checkIn={booking.checkIn} checkOut={booking.checkOut} /></dd>
            <dt className="text-slate-500">Guests</dt>
            <dd>
              {booking.adults} adult(s)
              {booking.childAges.length > 0 ? ', children aged ' + booking.childAges.join(', ') : ''}
              {booking.extraBed ? ', extra bed' : ''}
            </dd>
            <dt className="text-slate-500">Rate plan</dt><dd>{booking.ratePlan}</dd>
            <dt className="text-slate-500">Room charge</dt><dd>{booking.roomCharge.formatted}</dd>
            <dt className="text-slate-500">GST</dt><dd>{booking.tax.formatted}</dd>
            <dt className="text-slate-500">Total</dt><dd className="font-semibold">{booking.total.formatted}</dd>
            {booking.cancellationReason && (
              <>
                <dt className="text-slate-500">Cancelled because</dt><dd>{booking.cancellationReason}</dd>
              </>
            )}
          </dl>

          <div className="mt-4 flex flex-wrap gap-2">
            <button className={secondaryButtonClass} disabled={!allowed('check-in', 'CHECK_IN_OUT')}
                    onClick={() => run(() => bookingsApi.checkIn(id))}>Check in</button>
            <button className={secondaryButtonClass} disabled={!allowed('check-out', 'CHECK_IN_OUT')}
                    onClick={() => run(() => bookingsApi.checkOut(id))}>Check out</button>
            <button className={secondaryButtonClass} disabled={!allowed('cancel', 'CANCEL')}
                    onClick={cancel}>Cancel</button>
            <button className={secondaryButtonClass} disabled={!allowed('no-show', 'MARK_NO_SHOW')}
                    onClick={() => run(() => bookingsApi.markNoShow(id))}>Mark no-show</button>
          </div>
        </div>

        {folio && (
          <div className={cardClass}>
            <h2 className="mb-3 font-display text-xl font-bold">Bill</h2>
            <table className="w-full text-sm">
              <tbody>
                {folio.charges.map((c, i) => (
                  <tr key={i} className="border-t border-slate-100">
                    <td className="py-1">{c.description}</td>
                    <td className="py-1 text-right">{c.amount.formatted}</td>
                  </tr>
                ))}
                {folio.payments.map((p) => (
                  <tr key={p.transactionId} className="border-t border-slate-100 text-green-700">
                    <td className="py-1">Paid by {p.method} ({p.transactionId})</td>
                    <td className="py-1 text-right">− {p.amount.formatted}</td>
                  </tr>
                ))}
                {folio.refunds.map((r) => (
                  <tr key={r.transactionId} className="border-t border-slate-100 text-purple-700">
                    <td className="py-1">Refunded ({r.transactionId})</td>
                    <td className="py-1 text-right">+ {r.amount.formatted}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="mt-2 flex justify-between border-t border-slate-200 pt-2 font-semibold">
              <span>Balance due</span><span>{folio.balanceDue.formatted}</span>
            </div>

            {!folio.closed && folio.balanceDue.paise > 0 && can('TAKE_PAYMENT') && (
              <div className="mt-4 flex items-end gap-2">
                <div>
                  <label className={labelClass}>Amount (₹)</label>
                  <input className={inputClass} value={payAmount} onChange={(e) => setPayAmount(e.target.value)} />
                </div>
                <div>
                  <label className={labelClass}>Method</label>
                  <select className={inputClass} value={payMethod} onChange={(e) => setPayMethod(e.target.value)}>
                    <option>CASH</option><option>CARD</option><option>UPI</option>
                    <option>NET_BANKING</option><option>WALLET</option>
                  </select>
                </div>
                <button className={buttonClass} disabled={busy}
                        onClick={() => run(() => billingApi.pay(id, [{ method: payMethod, paise: toPaise(payAmount) }]))}>
                  Pay
                </button>
              </div>
            )}
          </div>
        )}
      </div>

      {booking.status === 'CHECKED_IN' && can('ADD_SERVICE') && (
        <div className={cardClass + ' flex flex-wrap items-end gap-2'}>
          <div>
            <label className={labelClass}>Order a service</label>
            <select className={inputClass} value={serviceType} onChange={(e) => setServiceType(e.target.value)}>
              {serviceTypes.map((t) => (
                <option key={t.name} value={t.name}>{t.description} ({t.unitPrice.formatted})</option>
              ))}
            </select>
          </div>
          <div className="w-24">
            <label className={labelClass}>Quantity</label>
            <input type="number" min="1" className={inputClass} value={quantity} onChange={(e) => setQuantity(e.target.value)} />
          </div>
          <button className={buttonClass} disabled={busy}
                  onClick={() => run(() => billingApi.orderService(id, serviceType, Number(quantity)))}>
            Add to bill
          </button>
        </div>
      )}

      {invoice && (
        <div className={cardClass}>
          <h2 className="mb-3 font-display text-xl font-bold">Invoice {invoice.number} ({invoice.status})</h2>
          <ul className="text-sm">
            {invoice.lines.map((line, i) => (
              <li key={i} className="flex justify-between"><span>{line.description}</span><span>{line.amount.formatted}</span></li>
            ))}
          </ul>
          <div className="mt-2 flex justify-between border-t border-slate-200 pt-2 font-semibold">
            <span>Total</span><span>{invoice.total.formatted}</span>
          </div>
        </div>
      )}
    </div>
  )
}
