<template>
  <div class="page logs-page">
    <div class="page-head">
      <div>
        <h1>调用日志</h1>
        <p class="page-meta">大模型调用记录</p>
      </div>
    </div>

    <el-card class="card" shadow="never">
      <el-form :inline="true">
        <el-form-item label="业务类型">
          <el-select v-model="query.businessType" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="(v, k) in BUSINESS_TYPES" :key="k" :label="v" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
            <el-option label="成功" value="success" />
            <el-option label="失败" value="fail" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="请求内容关键词" clearable style="width: 200px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag size="small">{{ BUSINESS_TYPES[row.businessType] || row.businessType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="model" label="模型" min-width="120" />
        <el-table-column label="Tokens" width="110">
          <template #default="{ row }">
            {{ (row.promptTokens || 0) + (row.completionTokens || 0) }}
            <span class="sub">({{ row.promptTokens || 0 }}+{{ row.completionTokens || 0 }})</span>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="100">
          <template #default="{ row }">{{ row.durationMs }}ms</template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'success' ? 'success' : 'danger'">
              {{ row.status === 'success' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="creatorName" label="调用人" width="100" />
        <el-table-column prop="createdAt" label="时间" min-width="160" />
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row.id)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        class="pagination"
        layout="total, prev, pager, next, sizes"
        :total="Number(total)"
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :page-sizes="[10, 20, 50]"
        @current-change="load"
        @size-change="search"
      />
    </el-card>

    <el-drawer v-model="detailVisible" title="调用日志详情" size="60%">
      <div v-if="detail" class="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="ID">{{ detail.id }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ BUSINESS_TYPES[detail.businessType] || detail.businessType }}</el-descriptions-item>
          <el-descriptions-item label="模型">{{ detail.model }}</el-descriptions-item>
          <el-descriptions-item label="耗时">{{ detail.durationMs }}ms</el-descriptions-item>
          <el-descriptions-item label="Tokens">{{ (detail.promptTokens || 0) + (detail.completionTokens || 0) }}（入 {{ detail.promptTokens || 0 }} / 出 {{ detail.completionTokens || 0 }}）</el-descriptions-item>
          <el-descriptions-item label="状态">{{ detail.status === 'success' ? '成功' : '失败' }}</el-descriptions-item>
        </el-descriptions>
        <el-alert v-if="detail.errorMsg" class="blk" type="error" :closable="false" :title="'错误：' + detail.errorMsg" />
        <div class="blk">
          <h4>请求内容</h4>
          <pre>{{ detail.requestContent }}</pre>
        </div>
        <div class="blk">
          <h4>响应内容</h4>
          <pre>{{ detail.responseContent }}</pre>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { getCallLog, listCallLogs } from '@/api/modules/llm'
import type { LlmCallLogDetailVO, LlmCallLogVO } from '@/api/modules/llm'

const BUSINESS_TYPES: Record<string, string> = {
  generate: '批量生成',
  regenerate: '单题重生成',
  variant: '变式出题',
  test: '连通测试',
  'template-test': '模板试运行'
}

const query = reactive({ businessType: '', status: '', keyword: '', page: 1, size: 10 })
const list = ref<LlmCallLogVO[]>([])
const total = ref('0')
const loading = ref(false)

const detailVisible = ref(false)
const detail = ref<LlmCallLogDetailVO | null>(null)

async function load() {
  loading.value = true
  try {
    const data = await listCallLogs({
      businessType: query.businessType || undefined,
      status: query.status || undefined,
      keyword: query.keyword || undefined,
      page: query.page,
      size: query.size
    })
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}
function search() {
  query.page = 1
  load()
}

async function openDetail(id: string) {
  detail.value = await getCallLog(id)
  detailVisible.value = true
}

onMounted(load)
</script>

<style scoped lang="scss">
.logs-page {
  .card {
    width: 100%;
  }

  .pagination {
    margin-top: 16px;
    justify-content: flex-end;
  }

  .sub {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }

  .detail {
    .blk {
      margin-top: 16px;
    }

    h4 {
      margin: 0 0 8px;
    }

    pre {
      max-height: 320px;
      overflow: auto;
      background: var(--el-fill-color-light);
      border-radius: 6px;
      padding: 12px;
      font-size: 12px;
      white-space: pre-wrap;
      word-break: break-all;
      line-height: 1.5;
    }
  }
}
</style>
