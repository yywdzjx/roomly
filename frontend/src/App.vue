<script setup>
import AppHeader from './components/AppHeader.vue'
</script>

<template>
  <a-layout class="app-shell">
    <a-layout-header class="app-header">
      <AppHeader />
    </a-layout-header>
    <a-layout-content class="app-content">
      <router-view />
    </a-layout-content>
  </a-layout>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
}

.app-header {
  background: #001529;
  padding: 0 24px;
}

.app-content {
  padding: 24px;
  max-width: 1200px;
  width: 100%;
  margin: 0 auto;
}
</style>
