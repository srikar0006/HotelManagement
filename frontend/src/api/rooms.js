import { api, query } from './client.js'

export function getRooms() {
  return api('/api/rooms')
}

export function searchFreeRooms({ checkIn, checkOut, guests, type, extraBed }) {
  return api('/api/rooms/available' + query({ checkIn, checkOut, guests, type, extraBed }))
}
