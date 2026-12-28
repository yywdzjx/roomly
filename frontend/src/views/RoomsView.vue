<script setup>
import { onMounted, reactive, ref } from 'vue'
import { activateRoom, createRoom, deactivateRoom, listRooms, updateRoom } from '../api/rooms'

const rooms = ref([])
const loading = ref(false)
const loadError = ref('')

const modalOpen = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formError = ref('')
const fieldErrors = ref({})
const form = reactive({ name: '', capacity: null, location: '', description: '' })

const columns = [
  { title: '名称', dataIndex: 'name', key: 'name' },
  { title: '容量', dataIndex: 'capacity', key: 'capacity' },
  { title: '位置', dataIndex: 'location', key: 'location' },
  { title: '描述', dataIndex: 'description', key: 'description' },
  { title: '状态', key: 'active' },
  { title: '操作', key: 'actions' }
]

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const { data } = await listRooms(true)
    rooms.value = data
  } catch (error) {
    loadError.value = error?.detail || '加载会议室失败'
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { name: '', capacity: null, location: '', description: '' })
  formError.value = ''
  fieldErrors.value = {}
  modalOpen.value = true
}

function openEdit(room) {
  editingId.value = room.id
  Object.assign(form, {
    name: room.name,
    capacity: room.capacity,
    location: room.location,
    description: room.description ?? ''
  })
  formError.value = ''
  fieldErrors.value = {}
  modalOpen.value = true
}

function closeModal() {
  modalOpen.value = false
}

async function submit() {
  saving.value = true
  formError.value = ''
  fieldErrors.value = {}
  const payload = {
    name: form.name,
    capacity: form.capacity,
    location: form.location,
    description: form.description === '' ? null : form.description
  }
  try {
    if (editingId.value == null) {
      await createRoom(payload)
    } else {
      await updateRoom(editingId.value, payload)
    }
    modalOpen.value = false
    await load()
  } catch (error) {
    formError.value = error?.detail || '保存会议室失败'
    fieldErrors.value = error?.fields || {}
  } finally {
    saving.value = false
  }
}

async function deactivate(room) {
  try {
    await deactivateRoom(room.id)
    await load()
  } catch (error) {
    loadError.value = error?.detail || '停用会议室失败'
  }
}

async function activate(room) {
  try {
    await activateRoom(room.id)
    await load()
  } catch (error) {
    loadError.value = error?.detail || '启用会议室失败'
  }
}

onMounted(load)
</script>

<template>
  <a-card title="会议室管理">
    <template #extra>
      <a-button type="primary" data-testid="new-room" @click="openCreate">新建会议室</a-button>
    </template>

    <a-alert v-if="loadError" type="error" :message="loadError" show-icon class="load-error" />

    <a-table
      row-key="id"
      :columns="columns"
      :data-source="rooms"
      :loading="loading"
      :pagination="false"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'active'">
          <a-tag :color="record.active ? 'green' : 'default'">
            {{ record.active ? '启用' : '已停用' }}
          </a-tag>
        </template>
        <template v-else-if="column.key === 'actions'">
          <a-space>
            <a-button size="small" data-testid="edit-room" @click="openEdit(record)">编辑</a-button>
            <a-button
              v-if="record.active"
              size="small"
              danger
              data-testid="deactivate-room"
              @click="deactivate(record)"
            >停用</a-button>
            <a-button
              v-else
              size="small"
              data-testid="activate-room"
              @click="activate(record)"
            >启用</a-button>
          </a-space>
        </template>
        <template v-else>{{ record[column.dataIndex] }}</template>
      </template>
    </a-table>

    <a-modal
      v-if="modalOpen"
      :open="modalOpen"
      :title="editingId == null ? '新建会议室' : '编辑会议室'"
      :get-container="false"
      :confirm-loading="saving"
      ok-text="保存"
      cancel-text="取消"
      @ok="submit"
      @cancel="closeModal"
    >
      <a-alert v-if="formError" type="error" :message="formError" show-icon class="form-error" />
      <a-form layout="vertical">
        <a-form-item
          label="名称"
          :validate-status="fieldErrors.name ? 'error' : undefined"
          :help="fieldErrors.name"
        >
          <a-input id="room-name" v-model:value="form.name" />
        </a-form-item>
        <a-form-item
          label="容量"
          :validate-status="fieldErrors.capacity ? 'error' : undefined"
          :help="fieldErrors.capacity"
        >
          <a-input-number id="room-capacity" v-model:value="form.capacity" style="width: 100%" />
        </a-form-item>
        <a-form-item
          label="位置"
          :validate-status="fieldErrors.location ? 'error' : undefined"
          :help="fieldErrors.location"
        >
          <a-input id="room-location" v-model:value="form.location" />
        </a-form-item>
        <a-form-item
          label="描述"
          :validate-status="fieldErrors.description ? 'error' : undefined"
          :help="fieldErrors.description"
        >
          <a-input id="room-description" v-model:value="form.description" />
        </a-form-item>
      </a-form>
    </a-modal>
  </a-card>
</template>
