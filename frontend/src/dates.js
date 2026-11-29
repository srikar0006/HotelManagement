// Small date helpers. Dates are sent to the API as "yyyy-mm-dd" strings.

export function isoDate(date) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return date.getFullYear() + '-' + month + '-' + day
}

export function today() {
  return isoDate(new Date())
}

export function daysFromToday(days) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  return isoDate(date)
}

// Shows paise as rupees, e.g. 123450 -> "₹1,234.50" (the API also sends a ready "formatted" string).
export function rupees(paise) {
  return '₹' + (paise / 100).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

// ---- Showing dates as day/month/year ----------------------------------------------

// Reads "yyyy-mm-dd" as a LOCAL date (new Date("2026-12-24") would be UTC midnight and can shift a day).
export function parseIso(iso) {
  const [year, month, day] = iso.split('-').map(Number)
  return new Date(year, month - 1, day)
}

// "2026-12-24" -> "24/12/2026". Empty input gives an empty string.
export function formatDate(iso) {
  if (!iso) {
    return ''
  }
  const [year, month, day] = iso.split('-')
  return day + '/' + month + '/' + year
}

// An exact moment (e.g. "2026-11-29T04:30:00Z") -> "29/11/2026, 10:00".
export function formatDateTime(instant) {
  const date = new Date(instant)
  const time = date.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })
  return formatDate(isoDate(date)) + ', ' + time
}

// "2026-12-25" -> "Fri"
export function dayName(iso) {
  return parseIso(iso).toLocaleDateString('en-GB', { weekday: 'short' })
}

// Same rule as the backend's WeekendSurcharge: Friday and Saturday NIGHTS cost 20% more.
export function isWeekendNight(iso) {
  const day = parseIso(iso).getDay() // 0 = Sunday ... 5 = Friday, 6 = Saturday
  return day === 5 || day === 6
}

// Every night of a stay: check-in up to (not including) check-out, as "yyyy-mm-dd" strings.
export function nightsOf(checkIn, checkOut) {
  const nights = []
  if (!checkIn || !checkOut) {
    return nights
  }
  const end = parseIso(checkOut)
  for (let night = parseIso(checkIn); night < end && nights.length < 366; night.setDate(night.getDate() + 1)) {
    nights.push(isoDate(night))
  }
  return nights
}
