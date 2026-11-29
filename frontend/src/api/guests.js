import { api } from './client.js'

export function getGuests() {
  return api('/api/guests')
}

export function getGuestBookings(id) {
  return api('/api/guests/' + id + '/bookings')
}

export function registerGuest(guest) {
  return api('/api/guests', { method: 'POST', body: guest })
}
