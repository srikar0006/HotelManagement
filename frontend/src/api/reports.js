import { api, query } from './client.js'

export function getOccupancy(from, to) {
  return api('/api/reports/occupancy' + query({ from, to }))
}

export function getRevenue(from, to) {
  return api('/api/reports/revenue' + query({ from, to }))
}

export function getDailyOccupancy(from, to) {
  return api('/api/reports/daily-occupancy' + query({ from, to }))
}
