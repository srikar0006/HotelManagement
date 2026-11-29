import { dayName, formatDate, isWeekendNight } from '../dates.js'

// Shows a price quote from the API like a hotel receipt: each night, then the totals.
export default function PriceBreakdown({ quote }) {
  if (!quote) {
    return (
      <div className="card flex h-full min-h-64 items-center justify-center text-center text-slate-400">
        Fill in the form to see the price…
      </div>
    )
  }
  return (
    <div className="card animate-fade-up relative overflow-hidden">
      <div className="absolute inset-x-0 top-0 h-1 bg-linear-to-r from-gold-300 via-gold-500 to-gold-300" />
      <div className="text-xs font-semibold uppercase tracking-widest text-gold-600">Your stay</div>
      <h3 className="font-display text-2xl font-bold">
        {quote.roomType.toLowerCase()} · {quote.nights.length} night{quote.nights.length === 1 ? '' : 's'}
      </h3>
      <p className="text-sm text-slate-500">{formatDate(quote.checkIn)} → {formatDate(quote.checkOut)}</p>

      <table className="mt-4 w-full text-sm">
        <thead>
          <tr>
            <th className="!px-0">Night</th>
            <th className="text-right">Base</th>
            <th className="text-right">Extras</th>
            <th className="!pr-0 text-right">Total</th>
          </tr>
        </thead>
        <tbody>
          {quote.nights.map((night) => (
            <tr key={night.date} className="border-t border-dashed border-slate-200">
              <td className="whitespace-nowrap !px-0 !py-2">
                <span className="inline-block w-9 text-slate-500">{dayName(night.date)}</span>
                {formatDate(night.date)}
                {isWeekendNight(night.date) && (
                  <span title="Friday and Saturday nights cost 20% more" className="ml-2 whitespace-nowrap rounded-full bg-violet-100 px-1.5 py-0.5 text-[0.65rem] font-semibold text-violet-700">
                    Weekend
                  </span>
                )}
              </td>
              <td className="!py-2 text-right">{night.baseRate.formatted}</td>
              <td className="whitespace-nowrap !py-2 text-right text-slate-500">
                {night.surcharges.paise + night.extraGuests.paise > 0 ? '+ ' + sum(night.surcharges, night.extraGuests) : '—'}
              </td>
              <td className="!py-2 !pr-0 text-right font-medium">{night.total.formatted}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <dl className="mt-3 space-y-1.5 border-t border-dashed border-slate-300 pt-3 text-sm">
        <Row label="Subtotal" value={quote.subtotal.formatted} />
        {quote.discount.paise > 0 && (
          <Row label={quote.discountDescription} value={'− ' + quote.discount.formatted} highlight />
        )}
        <Row label="Before tax" value={quote.preTaxTotal.formatted} />
        <Row label="GST" value={quote.tax.formatted} />
      </dl>
      <div className="mt-3 flex items-baseline justify-between rounded-xl bg-ink-900 px-4 py-3 text-white">
        <span className="text-sm text-slate-300">Total</span>
        <span className="font-display text-2xl font-bold text-gold-300">{quote.total.formatted}</span>
      </div>
      <p className="mt-2 text-right text-xs text-slate-500">
        Deposit due now (30%): <span className="font-semibold text-ink-800">{quote.deposit.formatted}</span>
      </p>
    </div>
  )
}

// Adds two money objects for display.
function sum(a, b) {
  return '₹' + ((a.paise + b.paise) / 100).toLocaleString('en-IN', { minimumFractionDigits: 2 })
}

function Row({ label, value, highlight }) {
  return (
    <div className={'flex justify-between ' + (highlight ? 'font-medium text-emerald-700' : 'text-slate-600')}>
      <dt>{label}</dt>
      <dd>{value}</dd>
    </div>
  )
}
