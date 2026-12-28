<script setup>
import { computed } from 'vue'

const props = defineProps({
  bookings: { type: Array, default: () => [] }
})

const DAY_START_MINUTES = 8 * 60
const OPENING_MINUTES = 12 * 60

const hourLabels = Array.from({ length: 13 }, (_, index) =>
  formatMinutes(DAY_START_MINUTES + index * 60)
)

const confirmedBookings = computed(() =>
  props.bookings.filter((booking) => booking.status === 'CONFIRMED')
)

function formatMinutes(totalMinutes) {
  const hours = String(Math.floor(totalMinutes / 60)).padStart(2, '0')
  const minutes = String(totalMinutes % 60).padStart(2, '0')
  return `${hours}:${minutes}`
}

function minutesOfDay(isoDateTime) {
  const timePart = (isoDateTime || '').split('T')[1] || '00:00:00'
  const [hours, minutes] = timePart.split(':').map(Number)
  return hours * 60 + minutes
}

function clamp(value, min, max) {
  return Math.min(Math.max(value, min), max)
}

function blockStyle(booking) {
  const dayEnd = DAY_START_MINUTES + OPENING_MINUTES
  const start = clamp(minutesOfDay(booking.startTime), DAY_START_MINUTES, dayEnd)
  const end = clamp(minutesOfDay(booking.endTime), DAY_START_MINUTES, dayEnd)
  const left = ((start - DAY_START_MINUTES) / OPENING_MINUTES) * 100
  const width = ((end - start) / OPENING_MINUTES) * 100
  return { left: `${left}%`, width: `${width}%` }
}

function timeRange(booking) {
  return `${booking.startTime.slice(11, 16)}–${booking.endTime.slice(11, 16)}`
}
</script>

<template>
  <div class="room-timeline" data-testid="room-timeline">
    <div class="timeline-scale">
      <span v-for="label in hourLabels" :key="label" class="timeline-tick">{{ label }}</span>
    </div>
    <div class="timeline-track">
      <div
        v-for="booking in confirmedBookings"
        :key="booking.id"
        class="timeline-block"
        data-testid="booking-block"
        :style="blockStyle(booking)"
        :title="`${timeRange(booking)} ${booking.purpose}`"
      >
        <span class="timeline-block-label">{{ timeRange(booking) }} {{ booking.purpose }}</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.room-timeline {
  width: 100%;
}

.timeline-scale {
  display: flex;
  justify-content: space-between;
  margin-bottom: 4px;
  font-size: 12px;
  color: #8c8c8c;
}

.timeline-track {
  position: relative;
  height: 40px;
  overflow: hidden;
  background: #f5f5f5;
  border-radius: 4px;
}

.timeline-block {
  position: absolute;
  top: 0;
  bottom: 0;
  display: flex;
  align-items: center;
  box-sizing: border-box;
  padding: 0 4px;
  overflow: hidden;
  color: #fff;
  font-size: 12px;
  white-space: nowrap;
  background: #1677ff;
  border-radius: 2px;
}
</style>
