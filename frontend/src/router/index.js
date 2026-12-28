import { createRouter, createWebHistory } from 'vue-router'
import PlaceholderView from '../views/PlaceholderView.vue'
import RoomsView from '../views/RoomsView.vue'
import BookingView from '../views/BookingView.vue'

export const routes = [
  { path: '/', name: 'overview', component: PlaceholderView, meta: { title: '概览' } },
  { path: '/booking', name: 'booking', component: BookingView, meta: { title: '预订' } },
  { path: '/bookings', name: 'my-bookings', component: PlaceholderView, meta: { title: '我的预约' } },
  { path: '/rooms', name: 'rooms', component: RoomsView },
  { path: '/stats', name: 'stats', component: PlaceholderView, meta: { title: '统计' } }
]

export function createAppRouter(history = createWebHistory()) {
  return createRouter({ history, routes })
}

export default createAppRouter()
