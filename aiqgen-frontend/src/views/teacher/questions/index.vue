<template>
  <div class="page questions-page">
    <div class="page-head">
      <div>
        <h1>题库管理</h1>
        <p class="page-meta">{{ scope === 'all' ? '正式题库' : '我的题目' }} {{ Number(total) }} 道</p>
      </div>
      <div class="page-actions">
        <router-link class="page-btn" to="/teacher/generate">AI 出题</router-link>
      </div>
    </div>

    <el-tabs v-model="scope" class="q-tabs" @tab-change="onTabChange">
      <el-tab-pane label="正式题库" name="all" />
      <el-tab-pane label="我的题目" name="mine" />
    </el-tabs>

    <el-card class="filter-card" shadow="never">

      <!-- 筛选条件 -->
      <el-form :inline="true" class="filters">
        <el-form-item>
          <el-select v-model="query.subjectId" placeholder="全部学科" clearable filterable style="width: 118px" @change="onSubjectChange">
            <el-option v-for="s in subjects" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-select v-model="query.chapterId" placeholder="全部章节" clearable filterable style="width: 128px">
            <el-option v-for="c in currentChapters" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <div style="width: 180px">
            <SubjectTreeSelect v-model="query.knowledgePointIds" :subject-id="query.subjectId" placeholder="全部知识点" />
          </div>
        </el-form-item>
        <el-form-item>
          <el-select v-model="query.type" placeholder="全部题型" clearable style="width: 108px">
            <el-option v-for="t in QUESTION_TYPES" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-select v-model="query.difficulty" placeholder="全部难度" clearable style="width: 100px">
            <el-option v-for="d in DIFFICULTIES" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="scope === 'mine'">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 108px">
            <el-option v-for="s in QUESTION_STATUS" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-input v-model="query.keyword" placeholder="题干关键词" clearable style="width: 160px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="table-card" shadow="never">
      <!-- 列表 -->
      <el-table :data="list" v-loading="loading" row-key="id">
        <el-table-column label="题干" min-width="320">
          <template #default="{ row }">
            <div class="stem-cell">{{ row.stem }}</div>
            <div class="stem-meta">{{ metaText(row) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="题型" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="typeTag(row.type)">{{ typeLabel(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="80">
          <template #default="{ row }">
            <span class="diff"><span class="dot" :class="diffDot(row.difficulty)"></span>{{ diffLabel(row.difficulty) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="score" label="分值" width="60" />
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
    <el-drawer v-model="detailVisible" title="题目详情" size="460px">
      <div v-if="detail" class="detail">
        <div class="d-tags">
          <el-tag :type="typeTag(detail.type)">{{ typeLabel(detail.type) }}</el-tag>
          <el-tag :type="diffTag(detail.difficulty)" effect="plain">{{ diffLabel(detail.difficulty) }}</el-tag>
          <el-tag type="info" effect="plain">{{ detail.score }} 分</el-tag>
          <el-tag :type="statusTag(detail.status)">{{ statusLabel(detail.status) }}</el-tag>
          <el-tag v-if="detail.onShelf === 0" type="warning">已下架</el-tag>
        </div>
        <p class="d-stem">{{ detail.stem }}</p>
        <div v-if="detail.options?.length" class="d-block">
          <h4>选项</h4>
          <ul class="d-options">
            <li v-for="o in detail.options" :key="o.key"><b>{{ o.key }}.</b> {{ o.text }}</li>
          </ul>
        </div>
        <div class="d-block">
          <h4>参考答案</h4>
          <p class="d-answer">{{ answerText(detail) }}</p>
        </div>
        <div v-if="detail.analysis" class="d-block">
          <h4>解析</h4>
          <p class="d-analysis">{{ detail.analysis }}</p>
        </div>
        <dl class="d-meta">
          <div><dt>学科</dt><dd>{{ detail.subjectName || '—' }}</dd></div>
          <div><dt>章节</dt><dd>{{ detail.chapterName || '—' }}</dd></div>
          <div><dt>知识点</dt><dd :title="kpText(detail)">{{ kpText(detail) || '—' }}</dd></div>
          <div><dt>来源</dt><dd>{{ sourceLabel(detail.source) }}</dd></div>
          <div><dt>创建人</dt><dd>{{ detail.creatorName || '—' }}</dd></div>
          <div><dt>创建时间</dt><dd>{{ detail.createdAt || '—' }}</dd></div>
          <div><dt>审核时间</dt><dd>{{ detail.reviewedAt || '—' }}</dd></div>
        </dl>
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
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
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
const route = useRoute()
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
function kpText(q: QuestionVO) {
  return (q.knowledgePointNames || []).join('、')
}
function metaText(row: QuestionVO) {
  return [row.subjectName, row.chapterName, kpText(row)].filter(Boolean).join(' · ')
}
function diffDot(d: string) {
  return ({ easy: 'dot-success', medium: 'dot-warn', hard: 'dot-danger' } as Record<string, string>)[d] || 'dot-neutral'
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

/** 支持首页卡片精确跳转：/teacher/questions?scope=mine&status=pending 等 */
function applyRouteQuery() {
  scope.value = route.query.scope === 'mine' ? 'mine' : 'all'
  const queryStatus = route.query.status
  query.status =
    typeof queryStatus === 'string' && ['pending', 'approved', 'rejected'].includes(queryStatus)
      ? queryStatus
      : ''
  query.page = 1
}

watch(
  () => [route.query.scope, route.query.status],
  () => {
    if (route.name === 'TeacherQuestions') {
      applyRouteQuery()
      load()
    }
  }
)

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
  applyRouteQuery()
  await load()
})
</script>

<style scoped lang="scss">
.questions-page {
  .page-btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    height: 36px;
    padding: 0 18px;
    border-radius: var(--q-radius-pill);
    background: var(--q-accent);
    color: #ffffff;
    font-size: 13.5px;
    font-weight: 500;
    transition: background-color var(--q-motion-fast) var(--q-ease);
  }

  .page-btn:hover {
    background: var(--q-accent-hover);
  }

  .q-tabs {
    margin-top: -6px;
  }

  .filter-card {
    :deep(.el-card__body) {
      padding: 14px 16px 2px;
    }
  }

  .filters {
    :deep(.el-form-item) {
      margin-right: 10px;
      margin-bottom: 12px;
    }
  }

  .table-card {
    :deep(.el-card__body) {
      padding: 4px 18px 12px;
    }
  }

  .stem-cell {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    font-size: 13px;
    line-height: 1.45;
    color: var(--q-fg);
  }

  .stem-meta {
    margin-top: 3px;
    font-size: 11px;
    color: var(--q-meta);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .diff {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    font-size: 12px;
    color: var(--q-fg-2);
    white-space: nowrap;
  }

  .dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    flex: 0 0 6px;
  }

  .dot-success {
    background: var(--q-success);
  }

  .dot-warn {
    background: var(--q-warn);
  }

  .dot-danger {
    background: var(--q-danger);
  }

  .dot-neutral {
    background: var(--q-meta);
  }

  .pagination {
    margin-top: 10px;
    justify-content: flex-end;
  }

  .detail {
    .d-tags {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
      margin-bottom: 14px;
    }

    .d-stem {
      margin: 0 0 16px;
      font-size: 15px;
      line-height: 1.6;
      font-weight: 500;
      color: var(--q-fg);
      white-space: pre-wrap;
    }

    .d-block {
      margin-bottom: 16px;

      h4 {
        margin: 0 0 6px;
        font-size: 11.5px;
        font-weight: 600;
        color: var(--q-meta);
        letter-spacing: 0.04em;
      }

      p {
        margin: 0;
        font-size: 13px;
        line-height: 1.6;
      }
    }

    .d-answer {
      color: var(--q-success);
      white-space: pre-wrap;
    }

    .d-analysis {
      color: var(--q-fg-2);
      white-space: pre-wrap;
    }

    .d-options {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 6px;

      li {
        font-size: 13px;
        line-height: 1.5;
        color: var(--q-fg-2);
        padding: 8px 10px;
        border: 1px solid var(--q-border-soft);
        border-radius: 8px;
      }
    }

    .d-meta {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 10px 16px;
      margin: 4px 0 0;
      padding-top: 14px;
      border-top: 1px solid var(--q-border-soft);

      div {
        min-width: 0;
      }

      dt {
        margin: 0 0 2px;
        font-size: 11px;
        color: var(--q-meta);
      }

      dd {
        margin: 0;
        font-size: 12.5px;
        color: var(--q-fg-2);
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
      }
    }

    .reject-alert {
      margin-top: 14px;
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
