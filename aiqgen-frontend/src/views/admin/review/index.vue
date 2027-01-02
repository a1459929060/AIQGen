<template>
  <div class="page review-page">
    <div class="page-head">
      <div>
        <h1>试题审核</h1>
        <p class="page-meta">待审核队列与审核记录</p>
      </div>
    </div>

    <el-card class="card" shadow="never">
      <el-alert
        v-if="!isTeam"
        type="info"
        :closable="false"
        show-icon
        title="当前是个人空间：题目提交后直接入库，没有审核流程。"
      />

      <template v-else>
        <el-form :inline="true" class="filters">
          <el-form-item label="状态">
            <el-select v-model="query.status" style="width: 120px" @change="search">
              <el-option label="待审核" value="pending" />
              <el-option label="已通过" value="approved" />
              <el-option label="已驳回" value="rejected" />
              <el-option label="全部" value="all" />
            </el-select>
          </el-form-item>
          <el-form-item label="题型">
            <el-select v-model="query.type" placeholder="全部" clearable style="width: 110px">
              <el-option v-for="t in QUESTION_TYPES" :key="t.value" :label="t.label" :value="t.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="关键词">
            <el-input v-model="query.keyword" placeholder="题干关键词" clearable style="width: 180px" @keyup.enter="search" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="search">查询</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="list" v-loading="loading" row-key="id">
          <el-table-column label="题干" min-width="300">
            <template #default="{ row }">
              <div class="stem-cell">{{ row.stem }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="creatorName" label="提交人" width="100" />
          <el-table-column prop="subjectName" label="学科" width="90" />
          <el-table-column label="题型" width="80">
            <template #default="{ row }">
              <el-tag size="small" :type="typeTag(row.type)">{{ typeLabel(row.type) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="难度" width="70">
            <template #default="{ row }">{{ diffLabel(row.difficulty) }}</template>
          </el-table-column>
          <el-table-column prop="score" label="分值" width="60" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="提交时间" min-width="150" />
          <el-table-column label="操作" width="210" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
              <template v-if="row.status === 'pending'">
                <el-button link type="success" size="small" @click="approve(row)">通过</el-button>
                <el-button link type="danger" size="small" @click="reject(row)">驳回</el-button>
              </template>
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
      </template>
    </el-card>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="试题详情" size="55%">
      <div v-if="detail" class="detail">
        <div class="d-head">
          <el-tag :type="typeTag(detail.type)">{{ typeLabel(detail.type) }}</el-tag>
          <el-tag :type="diffTag(detail.difficulty)" effect="plain">{{ diffLabel(detail.difficulty) }}</el-tag>
          <el-tag type="info" effect="plain">{{ detail.score }} 分</el-tag>
          <el-tag :type="statusTag(detail.status)">{{ statusLabel(detail.status) }}</el-tag>
        </div>
        <p class="d-stem">{{ detail.stem }}</p>
        <p v-if="detail.options?.length" class="d-options">
          <span v-for="o in detail.options" :key="o.key" class="d-opt">{{ o.key }}. {{ o.text }}</span>
        </p>
        <p class="d-answer"><b>答案：</b>{{ Array.isArray(detail.answer) ? detail.answer.join('、') : detail.answer }}</p>
        <p v-if="detail.analysis" class="d-analysis"><b>解析：</b>{{ detail.analysis }}</p>
        <el-descriptions :column="2" border class="d-meta">
          <el-descriptions-item label="学科">{{ detail.subjectName }}</el-descriptions-item>
          <el-descriptions-item label="章节">{{ detail.chapterName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="知识点" :span="2">{{ (detail.knowledgePointNames || []).join('、') }}</el-descriptions-item>
          <el-descriptions-item label="创建人">{{ detail.creatorName }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ detail.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ detail.reviewedAt || '—' }}</el-descriptions-item>
          <el-descriptions-item label="来源">{{ sourceLabel(detail.source) }}</el-descriptions-item>
        </el-descriptions>
        <el-alert
          v-if="detail.status === 'rejected' && detail.rejectReason"
          class="reject-alert"
          type="error"
          :closable="false"
          :title="'驳回原因：' + detail.rejectReason"
        />
      </div>
      <template #footer>
        <div v-if="detail && detail.status === 'pending'" class="review-footer">
          <el-button type="danger" :loading="reviewing" @click="drawerReject">驳回</el-button>
          <el-button type="success" :loading="reviewing" @click="drawerApprove">通过</el-button>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getQuestion, listReviewQuestions, reviewQuestion } from '@/api/modules/question'
import type { QuestionVO } from '@/api/modules/question'
import { DIFFICULTIES, QUESTION_TYPES } from '@/utils/constants'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const isTeam = computed(() => userStore.teamInfo?.type === 'team')

const query = reactive({ status: 'pending', type: '', keyword: '', page: 1, size: 10 })
const list = ref<QuestionVO[]>([])
const total = ref('0')
const loading = ref(false)

function typeLabel(t: string) {
  return QUESTION_TYPES.find((x) => x.value === t)?.label || t
}
function typeTag(t: string) {
  return ({ single: 'primary', multiple: 'success', judge: 'warning', fill: 'danger', short: 'info' })[t] || 'info'
}
function diffLabel(d: string) {
  return DIFFICULTIES.find((x) => x.value === d)?.label || d
}
function diffTag(d: string) {
  return DIFFICULTIES.find((x) => x.value === d)?.color || 'info'
}
function statusLabel(s: string) {
  return ({ pending: '待审核', approved: '已通过', rejected: '已驳回' })[s] || s
}
function statusTag(s: string) {
  return ({ pending: 'warning', approved: 'success', rejected: 'danger' })[s] || 'info'
}
function sourceLabel(s?: string) {
  return ({ ai: 'AI 生成', manual: '人工', variant: '变式' })[s || ''] || (s || '—')
}

async function load() {
  loading.value = true
  try {
    const data = await listReviewQuestions({
      status: query.status,
      type: query.type || undefined,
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

const detailVisible = ref(false)
const detail = ref<QuestionVO | null>(null)
const reviewing = ref(false)
async function openDetail(row: QuestionVO) {
  detail.value = await getQuestion(row.id)
  detailVisible.value = true
}

/** 审核后自动打开下一条待审核题目（没有则关闭抽屉） */
async function openNextPending() {
  await load()
  // 当前页被审空时回退一页
  if (!list.value.length && query.page > 1) {
    query.page -= 1
    await load()
  }
  const next = list.value.find((q) => q.status === 'pending')
  if (next) {
    await openDetail(next)
  } else {
    detailVisible.value = false
    ElMessage.success('审核完成，已没有待审核题目')
  }
}

async function drawerApprove() {
  if (!detail.value) return
  const ok = await ElMessageBox.confirm('审核通过后题目将进入正式题库并上架，确认通过？', '审核通过', { type: 'success' }).catch(() => false)
  if (!ok) return
  reviewing.value = true
  try {
    await reviewQuestion(detail.value.id, 'approve')
    ElMessage.success('已通过，正在打开下一题')
    await openNextPending()
  } finally {
    reviewing.value = false
  }
}

async function drawerReject() {
  if (!detail.value) return
  const { value } = await ElMessageBox.prompt('请填写驳回原因（教师将看到该原因）', '驳回试题', {
    inputPlaceholder: '例如：选项表述不严谨 / 解析有误 / 超出考纲',
    confirmButtonText: '确认驳回',
    cancelButtonText: '取消',
    inputValidator: (v) => (v && v.trim() ? true : '驳回原因不能为空')
  }).catch(() => ({ value: null }))
  if (value === null) return
  reviewing.value = true
  try {
    await reviewQuestion(detail.value.id, 'reject', value.trim())
    ElMessage.success('已驳回，正在打开下一题')
    await openNextPending()
  } finally {
    reviewing.value = false
  }
}

async function approve(row: QuestionVO) {
  const ok = await ElMessageBox.confirm('审核通过后题目将进入正式题库并上架，确认通过？', '审核通过', { type: 'success' }).catch(() => false)
  if (!ok) return
  await reviewQuestion(row.id, 'approve')
  ElMessage.success('已通过')
  await load()
}

async function reject(row: QuestionVO) {
  const { value } = await ElMessageBox.prompt('请填写驳回原因（教师将看到该原因）', '驳回试题', {
    inputPlaceholder: '例如：选项表述不严谨 / 解析有误 / 超出考纲',
    confirmButtonText: '确认驳回',
    cancelButtonText: '取消',
    inputValidator: (v) => (v && v.trim() ? true : '驳回原因不能为空')
  }).catch(() => ({ value: null }))
  if (value === null) return
  await reviewQuestion(row.id, 'reject', value.trim())
  ElMessage.success('已驳回')
  await load()
}

onMounted(async () => {
  if (isTeam.value) {
    await load()
  }
})
</script>

<style scoped lang="scss">
.review-page {
  .card {
    width: 100%;
  }

  .filters {
    margin-bottom: 4px;
  }

  .stem-cell {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    line-height: 1.5;
  }

  .pagination {
    margin-top: 16px;
    justify-content: flex-end;
  }

  .detail {
    .d-head {
      display: flex;
      gap: 8px;
      margin-bottom: 12px;
    }

    .d-stem {
      white-space: pre-wrap;
      line-height: 1.7;
    }

    .d-options .d-opt {
      display: block;
      margin: 4px 0;
    }

    .d-answer {
      color: var(--el-color-success);
    }

    .d-analysis {
      color: var(--el-text-color-regular);
      line-height: 1.7;
      white-space: pre-wrap;
    }

    .d-meta {
      margin-top: 16px;
    }

    .reject-alert {
      margin-top: 16px;
    }
  }

  .review-footer {
    display: flex;
    justify-content: space-between;
    width: 100%;
  }
}
</style>
