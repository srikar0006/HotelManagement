import { api, newIdempotencyKey, query } from './client.js'

export function getBookings(status) {
  return api('/api/bookings' + query({ status }))
}

export function getBooking(id) {
  return api('/api/bookings/' + id)
}

// The key is created once per form submit by the caller, so a double click re-sends the SAME key.
export function createBooking(request, idempotencyKey = newIdempotencyKey()) {
  return api('/api/bookings', {
    method: 'POST',
    body: request,
    headers: { 'Idempotency-Key': idempotencyKey },
  })
}

export function cancelBooking(id, reason) {
  return api('/api/bookings/' + id + '/cancel', { method: 'POST', body: { reason } })
}

export function checkIn(id) {
  return api('/api/bookings/' + id + '/check-in', { method: 'POST' })
}

export function checkOut(id) {
  return api('/api/bookings/' + id + '/check-out', { method: 'POST' })
}

export function markNoShow(id) {
  return api('/api/bookings/' + id + '/no-show', { method: 'POST' })
}

export function changeDates(id, checkIn, checkOut) {
  return api('/api/bookings/' + id + '/dates', { method: 'PATCH', body: { checkIn, checkOut } })
}
