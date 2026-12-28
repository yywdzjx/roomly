import http from './http'

export function listRoomBookings(roomId, date) {
  return http.get(`/rooms/${roomId}/bookings`, { params: { date } })
}

export function queryAvailability({ start, end, minCapacity } = {}) {
  const params = { start, end }
  if (minCapacity !== null && minCapacity !== undefined && minCapacity !== '') {
    params.minCapacity = minCapacity
  }
  return http.get('/rooms/availability', { params })
}

export function createBooking(payload) {
  return http.post('/bookings', payload)
}
