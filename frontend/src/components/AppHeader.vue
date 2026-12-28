<script setup>
const title = 'Roomly'
const tagline = '会议室预约'
</script>

<template>
  <div class="app-header-inner">
    <span class="app-title">{{ title }}</span>
    <span class="app-tagline">· {{ tagline }}</span>
  </div>
</template>

<style scoped>
.app-header-inner {
  display: flex;
  align-items: baseline;
  gap: 8px;
  color: #fff;
  height: 64px;
  line-height: 64px;
}

.app-title {
  font-size: 20px;
  font-weight: 600;
}

.app-tagline {
  font-size: 14px;
  opacity: 0.75;
}
</style>
