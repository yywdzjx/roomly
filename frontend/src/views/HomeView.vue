<script setup>
import { onMounted, ref } from 'vue'
import http from '../api/http'

const status = ref('checking')
const detail = ref('')

onMounted(async () => {
  try {
    const { data } = await http.get('/health')
    status.value = data.status === 'UP' ? 'ok' : 'down'
    detail.value = `${data.service} · ${data.status}`
  } catch {
    status.value = 'down'
    detail.value = '后端未启动或不可达'
  }
})
</script>

<template>
  <a-card title="欢迎使用 Roomly">
    <p>会议室预约系统骨架已就绪，后续迭代将在此实现会议室查询与预约。</p>
    <a-space>
      <span>后端健康状态：</span>
      <a-tag :color="status === 'ok' ? 'green' : status === 'down' ? 'red' : 'default'">
        {{ status }}
      </a-tag>
      <span>{{ detail }}</span>
    </a-space>
  </a-card>
</template>
