import { api, newIdempotencyKey } from './client.js'

export function getFolio(bookingId) {
  return api('/api/bookings/' + bookingId + '/folio')
}

export function getInvoice(bookingId) {
  return api('/api/bookings/' + bookingId + '/invoice')
}

// parts: [{ method: 'UPI', paise: 150000 }, ...]
export function pay(bookingId, parts, idempotencyKey = newIdempotencyKey()) {
  return api('/api/bookings/' + bookingId + '/payments', {
    method: 'POST',
    body: { parts },
    headers: { 'Idempotency-Key': idempotencyKey },
  })
}

export function orderService(bookingId, type, quantity) {
  return api('/api/bookings/' + bookingId + '/services', { method: 'POST', body: { type, quantity } })
}

export function getServices(bookingId) {
  return api('/api/bookings/' + bookingId + '/services')
}

export function getServiceTypes() {
  return api('/api/service-types')
}
