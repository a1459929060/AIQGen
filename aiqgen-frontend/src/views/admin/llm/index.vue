<template>
  <div class="page llm-config">
    <div class="page-head">
      <div>
        <h1>模型配置</h1>
        <p class="page-meta">接口地址、模型与每日配额</p>
      </div>
    </div>

    <el-card class="card" shadow="never">
      <el-alert
        class="tip"
        type="info"
        :closable="false"
        show-icon
        title="v1 版本：此处保存的是平台默认配置，所有空间共享。apiKey 加密存储，页面只显示掩码，留空表示不修改。"
      />
      <el-form v-loading="loading" label-width="110px" class="form">
        <el-form-item label="接口地址">
          <el-input v-model="form.baseUrl" placeholder="https://api.deepseek.com" />
        </el-form-item>
        <el-form-item label="apiKey">
          <el-input v-model="form.apiKey" type="password" show-password placeholder="留空表示不修改（当前已配置：****）" />
        </el-form-item>
        <el-form-item label="模型名">
          <el-input v-model="form.model" placeholder="deepseek-chat" />
        </el-form-item>
        <el-form-item label="temperature">
          <el-input-number v-model="form.temperature" :min="0" :max="2" :step="0.05" />
        </el-form-item>
        <el-form-item label="maxTokens">
          <el-input-number v-model="form.maxTokens" :min="256" :max="8192" :step="256" />
        </el-form-item>
        <el-form-item label="超时(ms)">
          <el-input-number v-model="form.timeoutMs" :min="5000" :max="300000" :step="5000" />
        </el-form-item>
        <el-form-item label="每日配额">
          <el-input-number v-model="form.dailyQuota" :min="1" :max="100000" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="save">保存配置</el-button>
          <el-button :loading="testing" @click="test">连通测试</el-button>
          <el-tag v-if="scope" size="small" :type="scope === 'platform' ? 'info' : 'success'" class="scope-tag">
            当前生效：{{ scope === 'platform' ? '平台默认' : '本空间配置' }}
          </el-tag>
        </el-form-item>
      </el-form>
      <el-alert v-if="testResult" :type="'success'" :closable="false" show-icon class="test-result" :title="testResult" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getLlmConfig, saveLlmConfig, testLlm } from '@/api/modules/llm'

const loading = ref(false)
const saving = ref(false)
const testing = ref(false)
const scope = ref('')
const testResult = ref('')

const form = reactive({
  baseUrl: 'https://api.deepseek.com',
  apiKey: '',
  model: 'deepseek-chat',
  temperature: 0.7,
  maxTokens: 4096,
  timeoutMs: 60000,
  dailyQuota: 500,
  enabled: true
})

async function load() {
  loading.value = true
  try {
    const cfg = await getLlmConfig()
    form.baseUrl = cfg.baseUrl
    form.model = cfg.model
    form.temperature = cfg.temperature
    form.maxTokens = cfg.maxTokens
    form.timeoutMs = cfg.timeoutMs
    form.dailyQuota = cfg.dailyQuota
    form.enabled = cfg.enabled
    form.apiKey = ''
    scope.value = cfg.scope || ''
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    const cfg = await saveLlmConfig({
      baseUrl: form.baseUrl,
      apiKey: form.apiKey || undefined,
      model: form.model,
      temperature: form.temperature,
      maxTokens: form.maxTokens,
      timeoutMs: form.timeoutMs,
      dailyQuota: form.dailyQuota,
      enabled: form.enabled
    })
    form.apiKey = ''
    scope.value = cfg.scope || ''
    ElMessage.success('配置已保存')
  } finally {
    saving.value = false
  }
}

async function test() {
  testing.value = true
  testResult.value = ''
  try {
    const r = await testLlm()
    testResult.value = r.message || '连通成功'
  } finally {
    testing.value = false
  }
}

onMounted(load)
</script>

<style scoped lang="scss">
.llm-config {
  .card {
    width: 100%;
  }

  .tip {
    margin-bottom: 16px;
  }

  .scope-tag {
    margin-left: 8px;
  }

  .test-result {
    margin-top: 8px;
  }
}
</style>
