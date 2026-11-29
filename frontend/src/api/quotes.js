import { api } from './client.js'

// request has the same shape as a booking request (guestId, checkIn, checkOut, roomType, adults, ...)
export function getQuote(request) {
  return api('/api/quotes', { method: 'POST', body: request })
}
