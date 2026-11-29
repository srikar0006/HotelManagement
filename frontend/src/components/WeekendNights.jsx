import { dayName, formatDate, isWeekendNight, nightsOf } from '../dates.js'

// One chip per night of a stay; Friday and Saturday nights are highlighted as weekend (+20%).
export default function WeekendNights({ checkIn, checkOut }) {
  const nights = nightsOf(checkIn, checkOut)
  const weekendCount = nights.filter(isWeekendNight).length
  if (nights.length === 0) {
    return null
  }
  return (
    <div>
      <div className="flex flex-wrap gap-1.5">
        {nights.map((night) => (
          <span
            key={night}
            title={formatDate(night)}
            className={
              'rounded-lg px-2 py-1 text-xs font-medium ' +
              (isWeekendNight(night) ? 'bg-violet-100 text-violet-800 ring-1 ring-violet-200' : 'bg-slate-100 text-slate-600')
            }
          >
            {dayName(night)} {formatDate(night).slice(0, 5)}
          </span>
        ))}
      </div>
      <p className="mt-1.5 text-xs text-slate-500">
        {weekendCount === 0
          ? 'Weekday stay - no weekend surcharge.'
          : weekendCount + ' weekend night' + (weekendCount === 1 ? '' : 's') + ' (Fri/Sat, +20%).'}
      </p>
    </div>
  )
}
