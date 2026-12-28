<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import zhCN from 'ant-design-vue/es/locale/zh_CN'
import AppHeader from './components/AppHeader.vue'

const route = useRoute()
const router = useRouter()

const menuItems = [
  { key: '/', label: '概览' },
  { key: '/booking', label: '预订' },
  { key: '/bookings', label: '我的预约' },
  { key: '/rooms', label: '会议室管理' },
  { key: '/stats', label: '统计' }
]

const selectedKeys = computed(() => {
  const current = route.path
  const matched = menuItems.find(
    (item) => current === item.key || (item.key !== '/' && current.startsWith(`${item.key}/`))
  )
  return [matched ? matched.key : '']
})

function onMenuClick({ key }) {
  router.push(key)
}
</script>

<template>
  <a-config-provider :locale="zhCN">
    <a-layout class="app-shell">
      <a-layout-sider theme="light" :width="200" class="app-sider">
        <div class="app-brand">Roomly</div>
        <a-menu
          mode="inline"
          :selected-keys="selectedKeys"
          @click="onMenuClick"
        >
          <a-menu-item v-for="item in menuItems" :key="item.key">
            {{ item.label }}
          </a-menu-item>
        </a-menu>
      </a-layout-sider>
      <a-layout>
        <a-layout-header class="app-header">
          <AppHeader />
        </a-layout-header>
        <a-layout-content class="app-content">
          <router-view />
        </a-layout-content>
      </a-layout>
    </a-layout>
  </a-config-provider>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
}

.app-sider {
  border-right: 1px solid #f0f0f0;
}

.app-brand {
  height: 64px;
  line-height: 64px;
  padding-left: 24px;
  font-size: 18px;
  font-weight: 600;
  color: #1677ff;
}

.app-header {
  background: #001529;
  padding: 0 24px;
}

.app-content {
  padding: 24px;
}
</style>
