<template>
  <div class="page papers-page">
    <div class="page-head">
      <div>
        <h1>试卷管理</h1>
        <p class="page-meta">共 {{ Number(total) }} 份</p>
      </div>
      <div class="page-actions">
        <el-button type="primary" @click="openManual">手动组卷</el-button>
        <el-button @click="openAuto">自动组卷</el-button>
      </div>
    </div>

    <el-card class="card" shadow="never">

      <el-form :inline="true">
        <el-form-item label="标题">
          <el-input v-model="query.keyword" placeholder="试卷标题关键词" clearable style="width: 200px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
            <el-option label="草稿" value="draft" />
            <el-option label="已发布" value="published" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="title" label="试卷标题" min-width="200" />
        <el-table-column prop="questionCount" label="题数" width="70" />
        <el-table-column prop="totalScore" label="总分" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'published' ? 'success' : 'info'">
              {{ row.status === 'published' ? '已发布' : '草稿' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="creatorName" label="创建人" width="100" />
        <el-table-column prop="createdAt" label="创建时间" min-width="150" />
        <el-table-column label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row.id)">查看/调整</el-button>
            <el-button v-if="canManage(row)" link type="warning" size="small" @click="toggleStatus(row)">
              {{ row.status === 'published' ? '撤回' : '发布' }}
            </el-button>
            <el-dropdown trigger="click" @command="(cmd: string) => onExport(row, cmd)">
              <el-button link type="primary" size="small">导出 ▾</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="docx-student">Word 学生卷</el-dropdown-item>
                  <el-dropdown-item command="docx-teacher">Word 教师卷</el-dropdown-item>
                  <el-dropdown-item command="pdf-student">PDF 学生卷</el-dropdown-item>
                  <el-dropdown-item command="pdf-teacher">PDF 教师卷</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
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

    <!-- 试卷详情/预览抽屉 -->
    <el-drawer v-model="detailVisible" title="试卷预览与调整" size="60%">
      <div v-if="paper" class="paper-detail">
        <div class="p-head">
          <h3 class="p-title">{{ paper.title }}</h3>
          <div class="p-meta">
            <el-tag :type="paper.status === 'published' ? 'success' : 'info'">{{ paper.status === 'published' ? '已发布' : '草稿' }}</el-tag>
            <span>共 {{ paper.questions.length }} 题 · 总分 {{ paper.totalScore }} 分</span>
            <span v-if="paper.description" class="p-desc">{{ paper.description }}</span>
          </div>
        </div>

        <div class="p-toolbar">
          <el-switch v-model="showAnswer" active-text="显示答案与解析" />
          <div>
            <el-button v-if="canManagePaper" type="primary" :loading="savingOrder" @click="saveOrder">保存排序与分值</el-button>
            <el-button v-if="canManagePaper" @click="toggleStatusPaper">{{ paper.status === 'published' ? '撤回为草稿' : '发布试卷' }}</el-button>
            <el-dropdown trigger="click" @command="(cmd: string) => onExport(paper!, cmd)">
              <el-button>导出 ▾</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="docx-student">Word 学生卷</el-dropdown-item>
                  <el-dropdown-item command="docx-teacher">Word 教师卷</el-dropdown-item>
                  <el-dropdown-item command="pdf-student">PDF 学生卷</el-dropdown-item>
                  <el-dropdown-item command="pdf-teacher">PDF 教师卷</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </div>

        <div v-for="(q, idx) in paper.questions" :key="q.questionId" class="pq-card">
          <div class="pq-head">
            <b>{{ idx + 1 }}.</b>
            <el-tag size="small" :type="typeTag(q.type)">{{ typeLabel(q.type) }}</el-tag>
            <el-tag size="small" effect="plain">{{ diffLabel(q.difficulty) }}</el-tag>
            <span class="pq-kp">{{ (q.knowledgePointNames || []).join('、') }}</span>
            <div class="pq-ops">
              <el-input-number v-model="q.score" :min="0.5" :step="0.5" size="small" :disabled="!canManagePaper" style="width: 110px" />
              <template v-if="canManagePaper">
                <el-button size="small" :disabled="idx === 0" @click="move(idx, -1)">上移</el-button>
                <el-button size="small" :disabled="idx === paper.questions.length - 1" @click="move(idx, 1)">下移</el-button>
              </template>
            </div>
          </div>
          <p class="pq-stem">{{ q.stem }}</p>
          <p v-for="o in q.options" :key="o.key" class="pq-opt">{{ o.key }}. {{ o.text }}</p>
          <template v-if="showAnswer">
            <p class="pq-ans">答案：{{ Array.isArray(q.answer) ? q.answer.join('、') : q.answer }}</p>
            <p v-if="q.analysis" class="pq-ana">解析：{{ q.analysis }}</p>
          </template>
        </div>
      </div>
    </el-drawer>

    <!-- 手动组卷弹窗 -->
    <el-dialog v-model="manualVisible" title="手动组卷（从正式题库勾选题目）" width="920px">
      <el-form label-width="80px">
        <el-form-item label="试卷标题">
          <el-input v-model="manualForm.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="试卷说明">
          <el-input v-model="manualForm.description" maxlength="500" />
        </el-form-item>
        <el-form-item label="筛选">
          <el-input v-model="manualKeyword" placeholder="题干关键词" clearable style="width: 180px" @keyup.enter="loadCandidate" />
          <el-select v-model="manualType" placeholder="题型" clearable style="width: 110px; margin-left: 8px">
            <el-option v-for="t in QUESTION_TYPES" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
          <el-button style="margin-left: 8px" @click="loadCandidate">查询</el-button>
          <span class="sel-tip">已选 {{ selectedIds.length }} 题</span>
        </el-form-item>
      </el-form>
      <el-table
        ref="candidateTable"
        :data="candidates"
        v-loading="candidateLoading"
        height="320"
        row-key="id"
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="46" reserve-selection />
        <el-table-column label="题干" min-width="380">
          <template #default="{ row }">
            <div class="stem-cell">{{ row.stem }}</div>
          </template>
        </el-table-column>
        <el-table-column label="题型" width="80">
          <template #default="{ row }">{{ typeLabel(row.type) }}</template>
        </el-table-column>
        <el-table-column label="难度" width="70">
          <template #default="{ row }">{{ diffLabel(row.difficulty) }}</template>
        </el-table-column>
        <el-table-column prop="score" label="分值" width="60" />
        <el-table-column label="知识点" min-width="140">
          <template #default="{ row }">{{ (row.knowledgePointNames || []).join('、') }}</template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="manualVisible = false">取消</el-button>
        <el-button type="primary" :loading="creatingManual" :disabled="!selectedIds.length" @click="createManual">创建试卷</el-button>
      </template>
    </el-dialog>

    <!-- 自动组卷弹窗 -->
    <el-dialog v-model="autoVisible" title="条件自动组卷" width="720px">
      <el-form label-width="90px">
        <el-form-item label="试卷标题">
          <el-input v-model="autoForm.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="试卷说明">
          <el-input v-model="autoForm.description" maxlength="500" />
        </el-form-item>
        <el-form-item label="学科">
          <el-select v-model="autoForm.subjectId" filterable style="width: 180px" @change="onAutoSubjectChange">
            <el-option v-for="s in subjects" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="章节">
          <el-select v-model="autoForm.chapterId" clearable filterable placeholder="不限" style="width: 180px">
            <el-option v-for="c in autoChapters" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="知识点范围">
          <SubjectTreeSelect v-model="autoForm.knowledgePointIds" :subject-id="autoForm.subjectId" placeholder="不限（可多选）" />
        </el-form-item>
        <el-form-item label="题型分布">
          <div class="sections">
            <div v-for="(sec, i) in autoForm.sections" :key="i" class="section-row">
              <el-select v-model="sec.type" style="width: 110px">
                <el-option v-for="t in QUESTION_TYPES" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
              <span>数量</span>
              <el-input-number v-model="sec.count" :min="1" :max="50" style="width: 110px" />
              <span>每题分值</span>
              <el-input-number v-model="sec.score" :min="0.5" :step="0.5" style="width: 110px" />
              <el-button link type="danger" :disabled="autoForm.sections.length <= 1" @click="autoForm.sections.splice(i, 1)">删</el-button>
            </div>
            <el-button size="small" @click="autoForm.sections.push({ type: 'single', count: 1, score: 2 })">添加题型板块</el-button>
          </div>
        </el-form-item>
        <el-form-item label="难度比例">
          <span>容易</span>
          <el-input-number v-model="autoForm.difficultyRatio.easy" :min="0" :max="100" style="width: 100px" />
          <span>%　中等</span>
          <el-input-number v-model="autoForm.difficultyRatio.medium" :min="0" :max="100" style="width: 100px" />
          <span>%　困难</span>
          <el-input-number v-model="autoForm.difficultyRatio.hard" :min="0" :max="100" style="width: 100px" />
          <span>%（合计应为 100）</span>
        </el-form-item>
        <el-form-item>
          <el-alert type="info" :closable="false" show-icon title="只从「已通过审核且已上架」的题目中抽取；某难度题量不足时会从其他难度弹性借用并在结果中提示。" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="autoVisible = false">取消</el-button>
        <el-button type="primary" :loading="creatingAuto" @click="createAuto">开始组卷</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import SubjectTreeSelect from '@/components/SubjectTreeSelect.vue'
import { getSubjectTree } from '@/api/modules/subject'
import type { SubjectNode } from '@/api/modules/subject'
import { listQuestions } from '@/api/modules/question'
import type { QuestionVO } from '@/api/modules/question'
import {
  autoPaper,
  createPaper,
  deletePaper,
  exportPaper,
  getPaper,
  listPapers,
  updatePaper,
  updatePaperStatus
} from '@/api/modules/paper'
import type { PaperDetailVO, PaperVO } from '@/api/modules/paper'
import { DIFFICULTIES, QUESTION_TYPES } from '@/utils/constants'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const route = useRoute()
const subjects = ref<SubjectNode[]>([])

// ---------- 列表 ----------
const query = reactive({ keyword: '', status: '', page: 1, size: 10 })
const list = ref<PaperVO[]>([])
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
function canManage(row: { creatorId: string }) {
  return row.creatorId === userStore.userInfo?.id || userStore.userInfo?.role === 'admin'
}

async function load() {
  loading.value = true
  try {
    const data = await listPapers({
      keyword: query.keyword || undefined,
      status: query.status || undefined,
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

async function toggleStatus(row: PaperVO) {
  await updatePaperStatus(row.id, row.status === 'published' ? 'draft' : 'published')
  ElMessage.success(row.status === 'published' ? '已撤回为草稿' : '已发布')
  await load()
}

async function remove(row: PaperVO) {
  const ok = await ElMessageBox.confirm(`确认删除试卷「${row.title}」？`, '删除试卷', { type: 'warning' }).catch(() => false)
  if (!ok) return
  await deletePaper(row.id)
  ElMessage.success('已删除')
  await load()
}

async function onExport(row: { id: string; title?: string }, cmd: string) {
  const [format, role] = cmd.split('-') as ['docx' | 'pdf', 'student' | 'teacher']
  const includeAnswer = role === 'teacher'
  const name = `${row.title || '试卷'}_${includeAnswer ? '教师卷' : '学生卷'}.${format}`
  try {
    const result = await exportPaper(row.id, format, includeAnswer, name)
    if (result === 'saved') {
      ElMessage.success('已导出')
    } else if (result === 'downloaded') {
      ElMessage.success('已开始下载：当前浏览器不允许直接写入所选位置，已改由浏览器下载')
    }
  } catch (e: any) {
    ElMessage.error('导出失败：' + (e?.message || '请稍后重试'))
  }
}

// ---------- 详情/预览 ----------
const detailVisible = ref(false)
const paper = ref<PaperDetailVO | null>(null)
const showAnswer = ref(false)
const savingOrder = ref(false)
const canManagePaper = computed(() => !!paper.value && canManage(paper.value))

async function openDetail(id: string) {
  paper.value = await getPaper(id)
  showAnswer.value = false
  detailVisible.value = true
}

function move(index: number, dir: number) {
  if (!paper.value) return
  const arr = paper.value.questions
  const target = index + dir
  if (target < 0 || target >= arr.length) return
  const item = arr[index]
  arr[index] = arr[target]
  arr[target] = item
}

async function saveOrder() {
  if (!paper.value) return
  savingOrder.value = true
  try {
    paper.value = await updatePaper(paper.value.id, {
      items: paper.value.questions.map((q) => ({ questionId: q.questionId, score: q.score }))
    })
    ElMessage.success('已保存排序与分值')
  } finally {
    savingOrder.value = false
  }
}

async function toggleStatusPaper() {
  if (!paper.value) return
  const next = paper.value.status === 'published' ? 'draft' : 'published'
  paper.value = await updatePaperStatus(paper.value.id, next)
  ElMessage.success(next === 'published' ? '已发布' : '已撤回为草稿')
  await load()
}

// ---------- 手动组卷 ----------
const manualVisible = ref(false)
const manualForm = reactive({ title: '', description: '' })
const manualKeyword = ref('')
const manualType = ref('')
const candidates = ref<QuestionVO[]>([])
const candidateLoading = ref(false)
const selectedIds = ref<string[]>([])
const creatingManual = ref(false)

function openManual() {
  manualForm.title = ''
  manualForm.description = ''
  manualKeyword.value = ''
  manualType.value = ''
  selectedIds.value = []
  candidates.value = []
  manualVisible.value = true
  loadCandidate()
}

async function loadCandidate() {
  candidateLoading.value = true
  try {
    const data = await listQuestions({
      scope: 'all',
      type: manualType.value || undefined,
      keyword: manualKeyword.value || undefined,
      page: 1,
      size: 50
    })
    candidates.value = data.list
  } finally {
    candidateLoading.value = false
  }
}

function onSelectionChange(rows: QuestionVO[]) {
  selectedIds.value = rows.map((r) => r.id)
}

async function createManual() {
  if (!manualForm.title.trim()) return ElMessage.warning('请输入试卷标题')
  if (!selectedIds.value.length) return ElMessage.warning('请至少勾选一道题目')
  creatingManual.value = true
  try {
    const created = await createPaper({
      title: manualForm.title.trim(),
      description: manualForm.description.trim() || undefined,
      questionIds: selectedIds.value
    })
    manualVisible.value = false
    ElMessage.success('试卷已创建（草稿）')
    await load()
    await openDetail(created.id)
  } finally {
    creatingManual.value = false
  }
}

// ---------- 自动组卷 ----------
const autoVisible = ref(false)
const creatingAuto = ref(false)
const autoForm = reactive({
  title: '',
  description: '',
  subjectId: '',
  chapterId: '',
  knowledgePointIds: [] as string[],
  sections: [{ type: 'single', count: 5, score: 2 }] as { type: string; count: number; score: number }[],
  difficultyRatio: { easy: 30, medium: 50, hard: 20 }
})
const autoChapters = computed(() => subjects.value.find((s) => s.id === autoForm.subjectId)?.chapters || [])

function openAuto() {
  autoForm.title = ''
  autoForm.description = ''
  autoForm.subjectId = ''
  autoForm.chapterId = ''
  autoForm.knowledgePointIds = []
  autoForm.sections = [{ type: 'single', count: 5, score: 2 }]
  autoForm.difficultyRatio = { easy: 30, medium: 50, hard: 20 }
  autoVisible.value = true
}

function onAutoSubjectChange() {
  autoForm.chapterId = ''
  autoForm.knowledgePointIds = []
}

async function createAuto() {
  if (!autoForm.title.trim()) return ElMessage.warning('请输入试卷标题')
  if (!autoForm.subjectId) return ElMessage.warning('请选择学科')
  const ratioSum = autoForm.difficultyRatio.easy + autoForm.difficultyRatio.medium + autoForm.difficultyRatio.hard
  if (ratioSum !== 100) return ElMessage.warning('难度比例之和必须为 100')
  creatingAuto.value = true
  try {
    const result = await autoPaper({
      title: autoForm.title.trim(),
      description: autoForm.description.trim() || undefined,
      subjectId: autoForm.subjectId,
      chapterId: autoForm.chapterId || undefined,
      knowledgePointIds: autoForm.knowledgePointIds.length ? autoForm.knowledgePointIds : undefined,
      sections: autoForm.sections,
      difficultyRatio: autoForm.difficultyRatio
    })
    autoVisible.value = false
    const notes = result.notes || []
    if (notes.length) {
      await ElMessageBox.alert(notes.join('\n'), '组卷提示（有约束未完全满足）', { type: 'warning' }).catch(() => {})
    }
    ElMessage.success('自动组卷完成')
    await load()
    await openDetail(result.paper.id)
  } finally {
    creatingAuto.value = false
  }
}

watch(
  () => route.query.open,
  async (id) => {
    if (route.name === 'TeacherPapers' && typeof id === 'string' && id) {
      await openDetail(id)
    }
  }
)

onMounted(async () => {
  subjects.value = await getSubjectTree()
  await load()
  const openId = route.query.open
  if (typeof openId === 'string' && openId) {
    await openDetail(openId)
  }
})
</script>

<style scoped lang="scss">
.papers-page {
  .card {
    width: 100%;
  }

  .header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .pagination {
    margin-top: 16px;
    justify-content: flex-end;
  }

  .paper-detail {
    .p-head {
      margin-bottom: 12px;

      .p-title {
        margin: 0 0 8px;
      }

      .p-meta {
        display: flex;
        gap: 12px;
        align-items: center;
        color: var(--el-text-color-secondary);
        font-size: 13px;
      }
    }

    .p-toolbar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 12px;
    }

    .pq-card {
      border: 1px solid var(--el-border-color-lighter);
      border-radius: 8px;
      padding: 10px 12px;
      margin-bottom: 10px;

      .pq-head {
        display: flex;
        align-items: center;
        gap: 8px;
        margin-bottom: 4px;

        .pq-kp {
          flex: 1;
          font-size: 12px;
          color: var(--el-text-color-secondary);
        }

        .pq-ops {
          display: flex;
          gap: 6px;
        }
      }

      .pq-stem {
        margin: 6px 0;
        white-space: pre-wrap;
      }

      .pq-opt {
        margin: 2px 0 2px 12px;
      }

      .pq-ans {
        color: var(--el-color-success);
        margin: 4px 0;
      }

      .pq-ana {
        color: var(--el-text-color-secondary);
        margin: 4px 0;
        font-size: 13px;
      }
    }
  }

  .sel-tip {
    margin-left: 12px;
    color: var(--el-text-color-secondary);
  }

  .stem-cell {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }

  .sections {
    width: 100%;

    .section-row {
      display: flex;
      align-items: center;
      gap: 6px;
      margin-bottom: 6px;
    }
  }
}
</style>
