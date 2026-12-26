<template>
  <el-dialog
    :model-value="modelValue"
    title="AI 变式出题（同考点 · 不同情境）"
    width="780px"
    @update:model-value="(v: boolean) => emit('update:modelValue', v)"
    @closed="reset"
  >
    <template v-if="question">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="tip"
        title="基于原题生成同考点、不同情境的变式题；生成结果进入草稿，可逐题重新生成后勾选提交（团队审核 / 个人直接入库）。"
      />
      <el-descriptions :column="2" border class="orig" size="small">
        <el-descriptions-item label="原题" :span="2">{{ question.stem }}</el-descriptions-item>
        <el-descriptions-item label="题型">{{ typeLabel(question.type) }}</el-descriptions-item>
        <el-descriptions-item label="难度">{{ diffLabel(question.difficulty) }}</el-descriptions-item>
      </el-descriptions>

      <el-form :inline="true" class="gen-form">
        <el-form-item label="变式数量">
          <el-input-number v-model="count" :min="1" :max="5" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="difficulty" clearable placeholder="沿用原题" style="width: 120px">
            <el-option v-for="d in DIFFICULTIES" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="情境要求">
          <el-input v-model="requirement" placeholder="选填，如：结合生活情境、换用其他背景" style="width: 280px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="generating" @click="generate">
            {{ generating ? '生成中，请稍候…' : '生成变式' }}
          </el-button>
        </el-form-item>
      </el-form>

      <div v-if="drafts.length" class="drafts">
        <div class="draft-head">
          <span>生成结果（成功 {{ drafts.length }} 题）</span>
          <el-button type="success" :loading="submitting" :disabled="!checkedSeqs.length" @click="submit">
            提交所选（{{ checkedSeqs.length }}）
          </el-button>
        </div>
        <div v-for="q in drafts" :key="q.seqNo" class="draft-card">
          <div class="d-head">
            <el-checkbox :model-value="checkedSeqs.includes(q.seqNo)" @change="(v: boolean) => toggle(q.seqNo, v)">
              <b>变式 {{ q.seqNo + 1 }}</b>
            </el-checkbox>
            <el-tag size="small" :type="typeTag(q.type)">{{ typeLabel(q.type) }}</el-tag>
            <el-button size="small" :loading="regenerating[q.seqNo]" @click="regen(q)">重新生成此题</el-button>
          </div>
          <p class="stem">{{ q.stem }}</p>
          <p v-for="o in q.options" :key="o.key" class="opt">{{ o.key }}. {{ o.text }}</p>
          <p class="ans">答案：{{ answerText(q.answer) }}</p>
          <p v-if="q.analysis" class="ana">解析：{{ q.analysis }}</p>
        </div>
      </div>
      <el-empty v-else-if="!generating" description="尚未生成变式题" :image-size="70" />
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { generateVariants, regenerate, submitQuestions } from '@/api/modules/generate'
import type { DraftQuestionDTO } from '@/api/modules/generate'
import type { QuestionVO } from '@/api/modules/question'
import { DIFFICULTIES, QUESTION_TYPES } from '@/utils/constants'

const props = defineProps<{
  modelValue: boolean
  question: QuestionVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'submitted'): void
}>()

const count = ref(2)
const difficulty = ref('')
const requirement = ref('')
const generating = ref(false)
const submitting = ref(false)
const drafts = ref<DraftQuestionDTO[]>([])
const recordId = ref('')
const checkedSeqs = ref<number[]>([])
const regenerating = reactive<Record<number, boolean>>({})

const checkedSeqsValue = computed(() => checkedSeqs.value)

function typeLabel(t: string) {
  return QUESTION_TYPES.find((x) => x.value === t)?.label || t
}
function typeTag(t: string) {
  return ({ single: 'primary', multiple: 'success', judge: 'warning', fill: 'danger', short: 'info' })[t] || 'info'
}
function diffLabel(d: string) {
  return DIFFICULTIES.find((x) => x.value === d)?.label || d
}
function answerText(a: string | string[]) {
  return Array.isArray(a) ? a.join('、') : String(a ?? '')
}

function toggle(seqNo: number, v: boolean) {
  if (v) {
    if (!checkedSeqs.value.includes(seqNo)) checkedSeqs.value.push(seqNo)
  } else {
    checkedSeqs.value = checkedSeqs.value.filter((x) => x !== seqNo)
  }
}

async function generate() {
  if (!props.question) return
  generating.value = true
  try {
    const resp = await generateVariants({
      questionId: props.question.id,
      count: count.value,
      difficulty: difficulty.value || undefined,
      requirement: requirement.value || undefined
    })
    recordId.value = resp.recordId
    drafts.value = resp.questions
    checkedSeqs.value = resp.questions.map((q) => q.seqNo)
    if (resp.failCount > 0) {
      ElMessage.warning(`生成 ${resp.successCount} 题，失败 ${resp.failCount} 题`)
    } else {
      ElMessage.success(`生成成功（耗时 ${resp.durationMs}ms）`)
    }
  } finally {
    generating.value = false
  }
}

async function regen(q: DraftQuestionDTO) {
  const { value } = await ElMessageBox.prompt('为什么重新生成此题？', '重新生成', {
    inputValue: '',
    confirmButtonText: '重新生成',
    cancelButtonText: '取消'
  }).catch(() => ({ value: null }))
  if (value === null) return
  regenerating[q.seqNo] = true
  try {
    const resp = await regenerate(recordId.value, q.seqNo, value || undefined)
    const idx = drafts.value.findIndex((x) => x.seqNo === q.seqNo)
    if (idx >= 0) drafts.value[idx] = resp
    ElMessage.success('已重新生成')
  } finally {
    regenerating[q.seqNo] = false
  }
}

async function submit() {
  if (!checkedSeqs.value.length) return
  const ok = await ElMessageBox.confirm(`确认提交所选的 ${checkedSeqs.value.length} 道变式题？`, '提交', { type: 'warning' }).catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    const n = await submitQuestions(recordId.value, checkedSeqs.value)
    ElMessage.success(`已提交 ${n} 道题`)
    emit('submitted')
    emit('update:modelValue', false)
    reset()
  } finally {
    submitting.value = false
  }
}

function reset() {
  drafts.value = []
  recordId.value = ''
  checkedSeqs.value = []
  count.value = 2
  difficulty.value = ''
  requirement.value = ''
}
</script>

<style scoped lang="scss">
.tip {
  margin-bottom: 12px;
}

.orig {
  margin-bottom: 12px;
}

.gen-form {
  margin-top: 4px;
}

.drafts {
  .draft-head {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 8px;
    font-weight: 600;
  }

  .draft-card {
    border: 1px solid var(--el-border-color-lighter);
    border-radius: 8px;
    padding: 10px 12px;
    margin-bottom: 10px;

    .d-head {
      display: flex;
      align-items: center;
      gap: 10px;
      margin-bottom: 4px;
    }

    .stem {
      margin: 6px 0;
      white-space: pre-wrap;
    }

    .opt {
      margin: 2px 0 2px 12px;
    }

    .ans {
      color: var(--el-color-success);
      margin: 4px 0;
    }

    .ana {
      color: var(--el-text-color-secondary);
      margin: 4px 0;
      font-size: 13px;
    }
  }
}
</style>
