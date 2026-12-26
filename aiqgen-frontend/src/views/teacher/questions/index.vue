<template>
  <div class="questions-page">
    <el-card class="card" shadow="never">
      <template #header>
        <div class="header">
          <el-tabs v-model="scope" @tab-change="onTabChange">
            <el-tab-pane label="正式题库" name="all" />
            <el-tab-pane label="我的题目" name="mine" />
          </el-tabs>
        </div>
      </template>

      <!-- 筛选条件 -->
      <el-form :inline="true" class="filters">
        <el-form-item label="学科">
          <el-select v-model="query.subjectId" placeholder="全部" clearable filterable style="width: 120px" @change="onSubjectChange">
            <el-option v-for="s in subjects" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="章节">
          <el-select v-model="query.chapterId" placeholder="全部" clearable filterable style="width: 150px">
            <el-option v-for="c in currentChapters" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="知识点">
          <div style="width: 220px">
            <SubjectTreeSelect v-model="query.knowledgePointIds" :subject-id="query.subjectId" placeholder="全部（可多选）" />
          </div>
        </el-form-item>
        <el-form-item label="题型">
          <el-select v-model="query.type" placeholder="全部" clearable style="width: 110px">
            <el-option v-for="t in QUESTION_TYPES" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="query.difficulty" placeholder="全部" clearable style="width: 100px">
            <el-option v-for="d in DIFFICULTIES" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="scope === 'mine'" label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
            <el-option v-for="s in QUESTION_STATUS" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="题干关键词" clearable style="width: 160px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 列表 -->
      <el-table :data="list" v-loading="loading" row-key="id">
        <el-table-column label="题干" min-width="280">
          <template #default="{ row }">
            <div class="stem-cell">{{ row.stem }}</div>
          </template>
        </el-table-column>
        <el-table-column label="学科/章节" width="130">
          <template #default="{ row }">
            <div>{{ row.subjectName }}</div>
            <div class="sub">{{ row.chapterName || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="题型" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="typeTag(row.type)">{{ typeLabel(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="70">
          <template #default="{ row }">
            <el-tag size="small" :type="diffTag(row.difficulty)" effect="plain">{{ diffLabel(row.difficulty) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="score" label="分值" width="60" />
        <el-table-column label="知识点" min-width="140">
          <template #default="{ row }">
            <span class="kp-cell">{{ (row.knowledgePointNames || []).join('、') }}</span>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="80">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ sourceLabel(row.source) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="上架" width="70">
          <template #default="{ row }">
            <el-switch
              :model-value="row.onShelf === 1"
              :disabled="!canManage(row)"
              @change="(v: boolean) => onShelfChange(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
            <el-button v-if="canManage(row)" link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canManage(row)" link type="danger" size="small" @click="remove(row)">删除</el-button>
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

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="试题详情" size="55%">
      <div v-if="detail" class="detail">
        <div class="d-head">
          <el-tag :type="typeTag(detail.type)">{{ typeLabel(detail.type) }}</el-tag>
          <el-tag :type="diffTag(detail.difficulty)" effect="plain">{{ diffLabel(detail.difficulty) }}</el-tag>
          <el-tag type="info" effect="plain">{{ detail.score }} 分</el-tag>
          <el-tag :type="statusTag(detail.status)">{{ statusLabel(detail.status) }}</el-tag>
          <el-tag v-if="detail.onShelf === 0" type="warning">已下架</el-tag>
        </div>
        <p class="d-stem">{{ detail.stem }}</p>
        <p v-if="detail.options?.length" class="d-options">
          <span v-for="o in detail.options" :key="o.key" class="d-opt">{{ o.key }}. {{ o.text }}</span>
        </p>
        <p class="d-answer"><b>答案：</b>{{ answerText(detail) }}</p>
        <p v-if="detail.analysis" class="d-analysis"><b>解析：</b>{{ detail.analysis }}</p>
        <el-descriptions :column="2" border class="d-meta">
          <el-descriptions-item label="学科">{{ detail.subjectName }}</el-descriptions-item>
          <el-descriptions-item label="章节">{{ detail.chapterName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="知识点" :span="2">{{ (detail.knowledgePointNames || []).join('、') }}</el-descriptions-item>
          <el-descriptions-item label="创建人">{{ detail.creatorName }}</el-descriptions-item>
          <el-descriptions-item label="来源">{{ sourceLabel(detail.source) }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ detail.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ detail.reviewedAt || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-alert
          v-if="detail.status === 'rejected' && detail.rejectReason"
          class="reject-alert"
          type="error"
          :closable="false"
          :title="'驳回原因：' + detail.rejectReason"
        />
        <div v-if="detail.status === 'approved'" class="d-actions">
          <el-button type="primary" plain @click="variantVisible = true">基于此题生成变式题</el-button>
        </div>
      </div>
    </el-drawer>

    <!-- 编辑弹窗 -->
    <el-dialog v-model="editVisible" title="编辑试题" width="720px" destroy-on-close>
      <el-form v-if="editForm" label-width="80px">
        <el-form-item label="题干">
          <el-input v-model="editForm.stem" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item v-if="editForm.type === 'single' || editForm.type === 'multiple'" label="选项">
          <div class="options-editor">
            <div v-for="(opt, i) in editForm.options" :key="i" class="option-row">
              <el-input v-model="opt.key" style="width: 60px" />
              <el-input v-model="opt.text" style="flex: 1" />
              <el-button link type="danger" :disabled="editForm.options.length <= 2" @click="editForm.options.splice(i, 1)">删</el-button>
            </div>
            <el-button size="small" :disabled="editForm.options.length >= 6" @click="editForm.options.push({ key: nextKey(editForm.options.length), text: '' })">添加选项</el-button>
          </div>
        </el-form-item>
        <el-form-item label="答案">
          <el-radio-group v-if="editForm.type === 'single'" v-model="editSingleAnswer">
            <el-radio v-for="o in editForm.options" :key="o.key" :value="o.key">{{ o.key }}</el-radio>
          </el-radio-group>
          <el-checkbox-group v-else-if="editForm.type === 'multiple'" v-model="editMultiAnswer">
            <el-checkbox v-for="o in editForm.options" :key="o.key" :value="o.key">{{ o.key }}</el-checkbox>
          </el-checkbox-group>
          <el-radio-group v-else-if="editForm.type === 'judge'" v-model="editJudgeAnswer">
            <el-radio value="T">正确</el-radio>
            <el-radio value="F">错误</el-radio>
          </el-radio-group>
          <el-input v-else-if="editForm.type === 'fill'" v-model="editFillAnswer" placeholder="多个空用 | 分隔" />
          <el-input v-else v-model="editTextAnswer" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="解析">
          <el-input v-model="editForm.analysis" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="难度 / 分值">
          <el-select v-model="editForm.difficulty" style="width: 110px">
            <el-option v-for="d in DIFFICULTIES" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
          <el-input-number v-model="editForm.score" :min="0.5" :step="0.5" style="margin-left: 12px" />
        </el-form-item>
        <el-form-item label="知识点">
          <SubjectTreeSelect v-model="editForm.knowledgePointIds" :subject-id="editForm.subjectId" :max-count="5" />
        </el-form-item>
        <el-alert
          v-if="isTeam"
          type="info"
          :closable="false"
          show-icon
          title="团队空间：保存后题目将回退为「待审核」，需管理员重新审核通过后才在正式题库可见。"
        />
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <VariantDialog v-model="variantVisible" :question="detail" @submitted="onVariantSubmitted" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import SubjectTreeSelect from '@/components/SubjectTreeSelect.vue'
import VariantDialog from '@/components/VariantDialog.vue'
import { getSubjectTree } from '@/api/modules/subject'
import type { SubjectNode } from '@/api/modules/subject'
import {
  deleteQuestion,
  getQuestion,
  listQuestions,
  updateQuestion,
  updateShelf
} from '@/api/modules/question'
import type { QuestionOption, QuestionVO } from '@/api/modules/question'
import { DIFFICULTIES, QUESTION_STATUS, QUESTION_TYPES } from '@/utils/constants'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const isTeam = computed(() => userStore.teamInfo?.type === 'team')

const scope = ref<'all' | 'mine'>('all')
const subjects = ref<SubjectNode[]>([])
const currentChapters = computed(() => subjects.value.find((s) => s.id === query.subjectId)?.chapters || [])

const query = reactive({
  subjectId: '',
  chapterId: '',
  knowledgePointIds: [] as string[],
  type: '',
  difficulty: '',
  status: '',
  keyword: '',
  page: 1,
  size: 10
})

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
  return QUESTION_STATUS.find((x) => x.value === s)?.label || s
}
function statusTag(s: string) {
  return ({ pending: 'warning', approved: 'success', rejected: 'danger' })[s] || 'info'
}
function sourceLabel(s?: string) {
  return ({ ai: 'AI 生成', manual: '人工', variant: '变式' })[s || ''] || (s || '—')
}
function answerText(q: QuestionVO) {
  return Array.isArray(q.answer) ? q.answer.join('、') : String(q.answer ?? '')
}
function canManage(row: QuestionVO) {
  return row.creatorId === userStore.userInfo?.id || userStore.userInfo?.role === 'admin'
}
function nextKey(n: number) {
  return String.fromCharCode(65 + n)
}

function onSubjectChange() {
  query.chapterId = ''
  query.knowledgePointIds = []
}
function onTabChange() {
  query.page = 1
  query.status = ''
  search()
}

async function load() {
  loading.value = true
  try {
    const data = await listQuestions({
      scope: scope.value,
      subjectId: query.subjectId || undefined,
      chapterId: query.chapterId || undefined,
      knowledgePointIds: query.knowledgePointIds,
      type: query.type || undefined,
      difficulty: query.difficulty || undefined,
      status: scope.value === 'mine' ? query.status || undefined : undefined,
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
function resetQuery() {
  query.subjectId = ''
  query.chapterId = ''
  query.knowledgePointIds = []
  query.type = ''
  query.difficulty = ''
  query.status = ''
  query.keyword = ''
  query.page = 1
  load()
}

// ---------- 详情 ----------
const detailVisible = ref(false)
const detail = ref<QuestionVO | null>(null)
const variantVisible = ref(false)
async function openDetail(row: QuestionVO) {
  detail.value = await getQuestion(row.id)
  detailVisible.value = true
}
function onVariantSubmitted() {
  ElMessage.success('变式题已提交，可在「我的题目」查看审核状态')
  load()
}

// ---------- 上下架 ----------
async function onShelfChange(row: QuestionVO, v: boolean) {
  try {
    await updateShelf(row.id, v)
    row.onShelf = v ? 1 : 0
    ElMessage.success(v ? '已上架' : '已下架')
  } catch {
    /* 错误提示由拦截器统一弹出 */
  }
}

// ---------- 删除 ----------
async function remove(row: QuestionVO) {
  const ok = await ElMessageBox.confirm('删除后题目将不再出现在题库中，确认删除？', '删除试题', { type: 'warning' }).catch(() => false)
  if (!ok) return
  await deleteQuestion(row.id)
  ElMessage.success('已删除')
  await load()
}

// ---------- 编辑 ----------
const editVisible = ref(false)
const saving = ref(false)
const editForm = ref<null | {
  id: string
  type: string
  subjectId: string
  stem: string
  options: QuestionOption[]
  analysis: string
  difficulty: string
  score: number
  knowledgePointIds: string[]
}>(null)
const editSingleAnswer = ref('')
const editMultiAnswer = ref<string[]>([])
const editJudgeAnswer = ref('T')
const editFillAnswer = ref('')
const editTextAnswer = ref('')

async function openEdit(row: QuestionVO) {
  const q = await getQuestion(row.id)
  editForm.value = {
    id: q.id,
    type: q.type,
    subjectId: q.subjectId,
    stem: q.stem,
    options: [...(q.options || [])],
    analysis: q.analysis || '',
    difficulty: q.difficulty,
    score: q.score,
    knowledgePointIds: [...(q.knowledgePointIds || [])]
  }
  editSingleAnswer.value = q.type === 'single' ? String(q.answer ?? '') : ''
  editMultiAnswer.value = q.type === 'multiple' && Array.isArray(q.answer) ? [...q.answer] : []
  editJudgeAnswer.value = q.type === 'judge' ? String(q.answer ?? 'T') : 'T'
  editFillAnswer.value = q.type === 'fill' && Array.isArray(q.answer) ? q.answer.join(' | ') : ''
  editTextAnswer.value = q.type === 'short' ? String(q.answer ?? '') : ''
  editVisible.value = true
}

async function saveEdit() {
  const f = editForm.value
  if (!f) return
  if (!f.stem.trim()) return ElMessage.warning('题干不能为空')
  const answer =
    f.type === 'single'
      ? editSingleAnswer.value
      : f.type === 'multiple'
        ? editMultiAnswer.value
        : f.type === 'judge'
          ? editJudgeAnswer.value
          : f.type === 'fill'
            ? editFillAnswer.value.split(/[|｜]/).map((s) => s.trim()).filter(Boolean)
            : editTextAnswer.value
  if (!answer || (Array.isArray(answer) && !answer.length)) return ElMessage.warning('请填写答案')
  saving.value = true
  try {
    await updateQuestion(f.id, {
      stem: f.stem,
      options: f.type === 'single' || f.type === 'multiple' ? f.options : undefined,
      answer,
      analysis: f.analysis,
      difficulty: f.difficulty,
      score: f.score,
      knowledgePointIds: f.knowledgePointIds
    })
    editVisible.value = false
    ElMessage.success('已保存' + (isTeam.value ? '，题目已回退为待审核' : ''))
    await load()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  subjects.value = await getSubjectTree()
  await load()
})
</script>

<style scoped lang="scss">
.questions-page {
  .card {
    max-width: 1180px;
  }

  .header {
    :deep(.el-tabs__header) {
      margin-bottom: 0;
    }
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

  .sub,
  .kp-cell {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }

  .kp-cell {
    display: block;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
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

    .d-actions {
      margin-top: 16px;
    }
  }

  .options-editor {
    width: 100%;

    .option-row {
      display: flex;
      gap: 8px;
      margin-bottom: 6px;
    }
  }
}
</style>
