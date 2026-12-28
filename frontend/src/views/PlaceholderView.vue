<script setup>
import { useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <a-card :title="route.meta.title || '建设中'">
    <a-empty description="该页面将在后续迭代中实现" />
  </a-card>
</template>
