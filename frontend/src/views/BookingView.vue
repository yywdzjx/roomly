<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import dayjs from 'dayjs'
import { listRooms } from '../api/rooms'
import { listRoomBookings, queryAvailability } from '../api/bookings'
import BookingCreateModal from '../components/BookingCreateModal.vue'
import RoomTimeline from '../components/RoomTimeline.vue'

const selectedDate = ref(dayjs().format('YYYY-MM-DD'))
const rooms = ref([])
const bookingsByRoom = reactive({})
const timelineLoading = ref(false)
const roomsError = ref('')
const bookingErrors = reactive({})

const query = reactive({ start: undefined, end: undefined, minCapacity: null })
const querying = ref(false)
const queryError = ref('')
const availability = ref(null)
const lastAvailabilityQuery = ref(null)

const bookingModalOpen = ref(false)
const bookingRoom = ref(null)

const timeOptions = []
for (let minutes = 8 * 60; minutes <= 20 * 60; minutes += 15) {
  timeOptions.push({ value: formatClock(minutes), label: formatClock(minutes) })
}

function formatClock(totalMinutes) {
  const hours = String(Math.floor(totalMinutes / 60)).padStart(2, '0')
  const minutes = String(totalMinutes % 60).padStart(2, '0')
  return `${hours}:${minutes}`
}

function formatRange(slot) {
  return `${slot.startTime.slice(11, 16)}–${slot.endTime.slice(11, 16)}`
}

async function loadTimeline() {
  timelineLoading.value = true
  roomsError.value = ''
  Object.keys(bookingErrors).forEach((key) => delete bookingErrors[key])
  try {
    const { data } = await listRooms()
    rooms.value = data
    await Promise.all(
      rooms.value.map(async (room) => {
        try {
          const response = await listRoomBookings(room.id, selectedDate.value)
          bookingsByRoom[room.id] = response.data
        } catch (error) {
          bookingsByRoom[room.id] = []
          bookingErrors[room.id] = error?.detail || '加载当日预约失败'
        }
      })
    )
  } catch (error) {
    rooms.value = []
    roomsError.value = error?.detail || '加载会议室失败'
  } finally {
    timelineLoading.value = false
  }
}

async function submitQuery() {
  queryError.value = ''
  if (!query.start || !query.end) {
    queryError.value = '请选择开始时间和结束时间'
    availability.value = null
    lastAvailabilityQuery.value = null
    return
  }
  const params = {
    start: `${selectedDate.value}T${query.start}:00`,
    end: `${selectedDate.value}T${query.end}:00`,
    minCapacity: query.minCapacity
  }
  lastAvailabilityQuery.value = params
  await runAvailabilityQuery(params)
}

async function runAvailabilityQuery(params) {
  querying.value = true
  queryError.value = ''
  try {
    const { data } = await queryAvailability(params)
    availability.value = data
  } catch (error) {
    availability.value = null
    queryError.value = error?.detail || '查询可用会议室失败'
  } finally {
    querying.value = false
  }
}

function openBooking(room) {
  bookingRoom.value = room
  bookingModalOpen.value = true
}

function closeBookingModal() {
  bookingModalOpen.value = false
}

async function handleBookingCreated() {
  bookingModalOpen.value = false
  await loadTimeline()
  if (lastAvailabilityQuery.value) {
    await runAvailabilityQuery(lastAvailabilityQuery.value)
  }
}

onMounted(loadTimeline)
watch(selectedDate, loadTimeline)
</script>

<template>
  <a-card title="预订" class="booking-card">
    <template #extra>
      <a-date-picker
        ref="datePicker"
        v-model:value="selectedDate"
        value-format="YYYY-MM-DD"
        :allow-clear="false"
        data-testid="booking-date"
      />
    </template>

    <a-alert
      v-if="roomsError"
      type="error"
      :message="roomsError"
      show-icon
      class="rooms-error"
    />

    <div v-if="timelineLoading" class="timeline-loading" data-testid="timeline-loading">
      <a-spin size="small" />
      <span>加载中…</span>
    </div>
    <a-empty
      v-else-if="!roomsError && rooms.length === 0"
      description="暂无启用会议室"
    />
    <template v-else>
      <div
        v-for="room in rooms"
        :key="room.id"
        class="room-schedule"
        :data-testid="`room-schedule-${room.id}`"
      >
        <div class="room-schedule-header">
          <span class="room-name">{{ room.name }}</span>
          <span class="room-meta">容量 {{ room.capacity }} 人 · {{ room.location }}</span>
          <a-button
            size="small"
            type="primary"
            data-testid="open-booking"
            @click="openBooking(room)"
          >预订</a-button>
        </div>
        <RoomTimeline :bookings="bookingsByRoom[room.id] || []" />
        <div v-if="bookingErrors[room.id]" class="timeline-error">
          {{ bookingErrors[room.id] }}
        </div>
      </div>
    </template>
  </a-card>

  <a-card title="查询可用会议室" class="availability-card">
    <a-form layout="inline" class="query-form" @submit.prevent>
      <a-form-item label="开始时间">
        <a-select
          ref="startSelect"
          v-model:value="query.start"
          :options="timeOptions"
          placeholder="开始时间"
          style="width: 120px"
        />
      </a-form-item>
      <a-form-item label="结束时间">
        <a-select
          ref="endSelect"
          v-model:value="query.end"
          :options="timeOptions"
          placeholder="结束时间"
          style="width: 120px"
        />
      </a-form-item>
      <a-form-item label="最低参会人数">
        <a-input-number
          id="min-capacity"
          v-model:value="query.minCapacity"
          :min="1"
          placeholder="不限"
          style="width: 110px"
        />
      </a-form-item>
      <a-form-item>
        <a-button
          type="primary"
          data-testid="query-availability"
          :loading="querying"
          @click="submitQuery"
        >
          查询可用会议室
        </a-button>
      </a-form-item>
    </a-form>

    <a-alert
      v-if="queryError"
      type="error"
      :message="queryError"
      show-icon
      class="query-error"
    />

    <div v-if="availability" class="availability-results">
      <a-empty
        v-if="availability.rooms.length === 0"
        description="没有满足条件的会议室"
      />
      <div v-else class="availability-list">
        <div
          v-for="item in availability.rooms"
          :key="item.room.id"
          class="availability-item"
          data-testid="availability-room"
        >
          <div class="availability-header">
            <span class="room-name">{{ item.room.name }}</span>
            <span class="room-meta">容量 {{ item.room.capacity }} 人 · {{ item.room.location }}</span>
            <a-tag :color="item.available ? 'green' : 'red'" data-testid="availability-status">
              {{ item.available ? '可用' : '不可用' }}
            </a-tag>
          </div>
          <div v-if="!item.available" class="conflicts">
            <span class="conflicts-label">冲突时段：</span>
            <a-tag
              v-for="(slot, index) in item.conflicts"
              :key="index"
              color="orange"
              data-testid="conflict-slot"
            >
              {{ formatRange(slot) }}
            </a-tag>
          </div>
        </div>
      </div>
    </div>
  </a-card>

  <BookingCreateModal
    v-if="bookingModalOpen"
    :open="bookingModalOpen"
    :room="bookingRoom"
    :date="selectedDate"
    @cancel="closeBookingModal"
    @created="handleBookingCreated"
  />
</template>

<style scoped>
.availability-card {
  margin-top: 16px;
}

.rooms-error {
  margin-bottom: 12px;
}

.timeline-loading {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 24px 0;
  color: #8c8c8c;
  justify-content: center;
}

.room-schedule + .room-schedule {
  margin-top: 16px;
}

.timeline-error {
  margin-top: 6px;
  color: #ff4d4f;
  font-size: 12px;
}

.room-schedule-header {
  display: flex;
  gap: 12px;
  align-items: baseline;
  margin-bottom: 8px;
}

.room-name {
  font-size: 15px;
  font-weight: 600;
}

.room-meta {
  color: #8c8c8c;
  font-size: 13px;
}

.query-form {
  row-gap: 8px;
  margin-bottom: 8px;
}

.query-error {
  margin-bottom: 12px;
}

.availability-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 12px;
}

.availability-item {
  padding: 12px;
  border: 1px solid #f0f0f0;
  border-radius: 6px;
}

.availability-header {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: baseline;
}

.conflicts {
  margin-top: 8px;
  font-size: 13px;
}

.conflicts-label {
  color: #8c8c8c;
}
</style>
