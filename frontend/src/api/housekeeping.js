import { api } from './client.js'

export function getTasks() {
  return api('/api/housekeeping/tasks')
}

export function startCleaning(roomNumber) {
  return api('/api/housekeeping/rooms/' + roomNumber + '/start', { method: 'POST' })
}

export function finishCleaning(roomNumber) {
  return api('/api/housekeeping/rooms/' + roomNumber + '/complete', { method: 'POST' })
}
