<template>
  <div class="page records">
    <div class="page-head">
      <div>
        <h1>生成记录</h1>
        <p class="page-meta">共 {{ Number(total) }} 条</p>
      </div>
    </div>

    <el-card class="card" shadow="never">
      <el-table :data="records" v-loading="loading">
        <el-table-column prop="id" label="记录ID" width="90" />
        <el-table-column prop="businessType" label="类型" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="row.businessType === 'generate' ? 'primary' : row.businessType === 'variant' ? 'success' : 'warning'">
              {{ businessLabel(row.businessType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="140">
          <template #default="{ row }">
            成功 {{ row.successCount }} / {{ row.questionCount }}
            <el-tag size="small" :type="row.status === 'success' ? 'success' : row.status === 'partial' ? 'warning' : 'danger'">
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="model" label="模型" width="150" />
        <el-table-column prop="durationMs" label="耗时" width="100">
          <template #default="{ row }">{{ row.durationMs }}ms</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="时间" min-width="160" />
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row.id)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        class="pagination"
        layout="total, prev, pager, next"
        :total="Number(total)"
        v-model:current-page="page"
        :page-size="size"
        @current-change="load"
      />
    </el-card>

    <el-drawer v-model="detailVisible" title="生成记录详情" size="60%">
      <el-descriptions :column="2" border class="desc">
        <el-descriptions-item label="类型">{{ detail ? businessLabel(detail.businessType) : '' }}</el-descriptions-item>
        <el-descriptions-item label="模型">{{ detail?.model }}</el-descriptions-item>
        <el-descriptions-item label="结果">
          成功 {{ detail?.successCount }} / {{ detail?.questionCount }}（{{ detail ? statusLabel(detail.status) : '' }}）
        </el-descriptions-item>
        <el-descriptions-item label="耗时">{{ detail?.durationMs }}ms</el-descriptions-item>
      </el-descriptions>
      <div v-for="(q, i) in detail?.questions || []" :key="i" class="d-q">
        <div class="d-q-head">
          <b>第 {{ q.seqNo + 1 }} 题</b>
          <el-tag size="small">{{ typeLabel(q.type) }}</el-tag>
        </div>
        <p class="stem">{{ q.stem }}</p>
        <p v-if="q.options.length" class="opts">
          <span v-for="o in q.options" :key="o.key">{{ o.key }}. {{ o.text }}；</span>
        </p>
        <p class="ans">答案：{{ Array.isArray(q.answer) ? q.answer.join('、') : q.answer }}</p>
        <p v-if="q.analysis" class="ana">解析：{{ q.analysis }}</p>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getRecordDetail, listRecords } from '@/api/modules/generate'
import type { RecordDetailVO, RecordVO } from '@/api/modules/generate'
import { QUESTION_TYPES } from '@/utils/constants'

const records = ref<RecordVO[]>([])
const total = ref('0')
const page = ref(1)
const size = 10
const loading = ref(false)

const detailVisible = ref(false)
const detail = ref<RecordDetailVO | null>(null)
const route = useRoute()

function typeLabel(t: string) {
  return QUESTION_TYPES.find((x) => x.value === t)?.label || t
}
function businessLabel(t: string) {
  return ({ generate: '批量生成', regenerate: '单题重生成', variant: '变式出题' } as Record<string, string>)[t] || t
}
function statusLabel(s: string) {
  return ({ success: '成功', partial: '部分成功', fail: '失败' } as Record<string, string>)[s] || s
}

async function load() {
  loading.value = true
  try {
    const data = await listRecords(page.value, size)
    records.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function openDetail(id: string) {
  detail.value = await getRecordDetail(id)
  detailVisible.value = true
}

watch(
  () => route.query.open,
  async (id) => {
    if (route.name === 'TeacherRecords' && typeof id === 'string' && id) {
      await openDetail(id)
    }
  }
)

onMounted(async () => {
  await load()
  const openId = route.query.open
  if (typeof openId === 'string' && openId) {
    await openDetail(openId)
  }
})
</script>

<style scoped lang="scss">
.records {
  .card {
    width: 100%;
  }

  .pagination {
    margin-top: 16px;
    justify-content: flex-end;
  }

  .desc {
    margin-bottom: 16px;
  }

  .d-q {
    border: 1px solid var(--el-border-color-lighter);
    border-radius: 8px;
    padding: 10px 14px;
    margin-bottom: 12px;

    .d-q-head {
      display: flex;
      gap: 8px;
      align-items: center;
    }

    .stem {
      margin: 8px 0 4px;
    }

    .opts {
      margin: 4px 0;
      color: var(--el-text-color-regular);
      font-size: 13px;
    }

    .ans {
      color: var(--el-color-success);
      font-size: 13px;
      margin: 4px 0;
    }

    .ana {
      color: var(--el-text-color-secondary);
      font-size: 13px;
      margin: 4px 0;
    }
  }
}
</style>
