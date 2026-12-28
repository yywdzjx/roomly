<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import dayjs from 'dayjs'
import { listRooms } from '../api/rooms'
import { listRoomBookings } from '../api/bookings'
import RoomTimeline from '../components/RoomTimeline.vue'

const selectedDate = ref(dayjs().format('YYYY-MM-DD'))
const rooms = ref([])
const bookingsByRoom = reactive({})

async function loadTimeline() {
  const { data } = await listRooms()
  rooms.value = data
  await Promise.all(
    rooms.value.map(async (room) => {
      const response = await listRoomBookings(room.id, selectedDate.value)
      bookingsByRoom[room.id] = response.data
    })
  )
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

    <div
      v-for="room in rooms"
      :key="room.id"
      class="room-schedule"
      :data-testid="`room-schedule-${room.id}`"
    >
      <div class="room-schedule-header">
        <span class="room-name">{{ room.name }}</span>
        <span class="room-meta">容量 {{ room.capacity }} 人 · {{ room.location }}</span>
      </div>
      <RoomTimeline :bookings="bookingsByRoom[room.id] || []" />
    </div>
  </a-card>
</template>

<style scoped>
.room-schedule + .room-schedule {
  margin-top: 16px;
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
</style>
