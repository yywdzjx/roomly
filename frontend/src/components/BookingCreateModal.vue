<script setup>
import { reactive, ref } from 'vue'
import { createBooking } from '../api/bookings'

const props = defineProps({
  open: { type: Boolean, default: false },
  room: { type: Object, default: null },
  date: { type: String, default: '' }
})

const emit = defineEmits(['cancel', 'created'])

const form = reactive({ booker: '', purpose: '', attendees: null, start: undefined, end: undefined })
const saving = ref(false)
const formError = ref('')
const fieldErrors = ref({})
const conflicts = ref([])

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

function validate() {
  const errors = {}
  if (!form.booker || !form.booker.trim()) {
    errors.booker = '请填写预约人'
  }
  if (!form.purpose || !form.purpose.trim()) {
    errors.purpose = '请填写会议主题'
  }
  if (form.attendees === null || form.attendees === undefined || form.attendees === '') {
    errors.attendees = '请填写参会人数'
  }
  if (!form.start) {
    errors.start = '请选择开始时间和结束时间'
  }
  if (!form.end) {
    errors.end = '请选择开始时间和结束时间'
  }
  return errors
}

async function submit() {
  formError.value = ''
  conflicts.value = []
  fieldErrors.value = validate()
  if (Object.keys(fieldErrors.value).length > 0) {
    return
  }
  saving.value = true
  try {
    const { data } = await createBooking({
      roomId: props.room.id,
      booker: form.booker,
      purpose: form.purpose,
      attendees: form.attendees,
      startTime: `${props.date}T${form.start}:00`,
      endTime: `${props.date}T${form.end}:00`
    })
    emit('created', data)
  } catch (error) {
    formError.value = error?.detail || '提交预约失败'
    fieldErrors.value = error?.fields || {}
    conflicts.value = error?.conflicts || []
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <a-modal
    :open="open"
    :title="`预订 ${room?.name || ''}`"
    :get-container="false"
    :confirm-loading="saving"
    ok-text="提交预约"
    cancel-text="取消"
    @ok="submit"
    @cancel="emit('cancel')"
  >
    <a-alert v-if="formError" type="error" :message="formError" show-icon class="booking-form-error" />
    <div v-if="conflicts.length > 0" class="booking-conflicts">
      <span class="conflicts-label">冲突时段：</span>
      <a-tag
        v-for="(slot, index) in conflicts"
        :key="index"
        color="orange"
        data-testid="booking-conflict-slot"
      >
        {{ formatRange(slot) }}
      </a-tag>
    </div>
    <a-form layout="vertical">
      <a-form-item
        label="预约人"
        :validate-status="fieldErrors.booker ? 'error' : undefined"
        :help="fieldErrors.booker"
      >
        <a-input id="booking-booker" v-model:value="form.booker" placeholder="姓名或工号" />
      </a-form-item>
      <a-form-item
        label="会议主题"
        :validate-status="fieldErrors.purpose ? 'error' : undefined"
        :help="fieldErrors.purpose"
      >
        <a-input id="booking-purpose" v-model:value="form.purpose" placeholder="不超过 100 字" />
      </a-form-item>
      <a-form-item
        label="参会人数"
        :validate-status="fieldErrors.attendees ? 'error' : undefined"
        :help="fieldErrors.attendees"
      >
        <a-input-number id="booking-attendees" v-model:value="form.attendees" :min="1" style="width: 100%" />
      </a-form-item>
      <a-form-item
        label="开始时间"
        :validate-status="fieldErrors.start ? 'error' : undefined"
        :help="fieldErrors.start"
      >
        <a-select ref="startSelect" v-model:value="form.start" :options="timeOptions" placeholder="开始时间" />
      </a-form-item>
      <a-form-item
        label="结束时间"
        :validate-status="fieldErrors.end ? 'error' : undefined"
        :help="fieldErrors.end"
      >
        <a-select ref="endSelect" v-model:value="form.end" :options="timeOptions" placeholder="结束时间" />
      </a-form-item>
    </a-form>
  </a-modal>
</template>

<style scoped>
.booking-form-error {
  margin-bottom: 12px;
}

.booking-conflicts {
  margin-bottom: 12px;
  font-size: 13px;
}

.conflicts-label {
  color: #8c8c8c;
}
</style>
