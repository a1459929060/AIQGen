<template>
  <div class="home">
    <!-- 欢迎卡片 -->
    <el-card class="card" shadow="never">
      <template #header>
        <span>欢迎使用 AIQGen</span>
      </template>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="当前用户">
          {{ userStore.userInfo?.realName }}（{{ userStore.userInfo?.username }}）
        </el-descriptions-item>
        <el-descriptions-item label="角色">
          {{ userStore.userInfo?.role === 'admin' ? '管理员' : '教师' }}
        </el-descriptions-item>
        <el-descriptions-item label="空间">
          {{ userStore.teamInfo?.name }}
        </el-descriptions-item>
        <el-descriptions-item label="空间类型">
          {{ userStore.teamInfo?.type === 'team' ? '团队空间' : '个人空间' }}
        </el-descriptions-item>
      </el-descriptions>

      <div class="tips">
        <el-alert type="info" :closable="false" show-icon>
          <template #title>
            下一阶段将开放：学科知识点浏览、AI 试题生成、题库管理与智能组卷。
          </template>
        </el-alert>
      </div>
    </el-card>

    <!-- 联调探针卡片（保留自 P0） -->
    <el-card class="card" shadow="never" header="联调探针（P0 交付物）">
      <div class="actions">
        <el-button type="primary" :loading="loading" @click="checkHealth">
          调用 /api/health
        </el-button>
      </div>
      <el-alert v-if="result" :type="result.status === 'UP' ? 'success' : 'error'" :closable="false" class="result">
        <pre>{{ JSON.stringify(result, null, 2) }}</pre>
      </el-alert>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { getHealth } from '@/api/modules/health'
import type { HealthInfo } from '@/api/modules/health'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()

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
  flex-direction: column;
  gap: 16px;

  .card {
    max-width: 860px;
  }

  .tips {
    margin-top: 16px;
  }

  .actions {
    margin-bottom: 8px;
  }

  .result {
    margin-top: 8px;

    pre {
      margin: 0;
      white-space: pre-wrap;
      font-size: 13px;
    }
  }
}
</style>
