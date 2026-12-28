import http from './http'

export function listRooms(includeInactive = false) {
  return http.get('/rooms', { params: includeInactive ? { includeInactive: true } : {} })
}

export function createRoom(payload) {
  return http.post('/rooms', payload)
}

export function updateRoom(id, payload) {
  return http.put(`/rooms/${id}`, payload)
}

export function deactivateRoom(id) {
  return http.post(`/rooms/${id}/deactivate`)
}

export function activateRoom(id) {
  return http.post(`/rooms/${id}/activate`)
}
