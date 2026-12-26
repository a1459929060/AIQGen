<template>
  <div class="home">
    <el-card class="card" header="AIQGen 骨架联调（P0）">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="后端服务">Spring Boot 3.2 / JDK 17</el-descriptions-item>
        <el-descriptions-item label="前端工程">Vue3 + Vite + Element Plus</el-descriptions-item>
        <el-descriptions-item label="联调探针">GET /api/health</el-descriptions-item>
        <el-descriptions-item label="代理方式">Vite proxy → 127.0.0.1:8080</el-descriptions-item>
      </el-descriptions>

      <div class="actions">
        <el-button type="primary" :loading="loading" @click="checkHealth">
          调用 /api/health
        </el-button>
      </div>

      <el-alert
        v-if="result"
        :type="result.status === 'UP' ? 'success' : 'error'"
        :closable="false"
        class="result"
      >
        <pre>{{ JSON.stringify(result, null, 2) }}</pre>
      </el-alert>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { getHealth } from '@/api/modules/health'
import type { HealthInfo } from '@/api/modules/health'

const loading = ref(false)
const result = ref<HealthInfo | null>(null)

async function checkHealth() {
  loading.value = true
  try {
    result.value = await getHealth()
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.home {
  display: flex;
  justify-content: center;
  padding: 48px 16px;

  .card {
    width: 100%;
    max-width: 720px;
  }

  .actions {
    margin-top: 16px;
  }

  .result {
    margin-top: 16px;

    pre {
      margin: 0;
      white-space: pre-wrap;
      font-size: 13px;
    }
  }
}
</style>
