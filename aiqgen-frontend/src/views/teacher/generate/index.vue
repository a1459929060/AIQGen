<template>
  <div class="page generate-page">
    <div class="page-head">
      <div>
        <h1>AI 出题</h1>
        <p class="page-meta">设置知识点与参数，生成后逐题校对</p>
      </div>
    </div>

    <!-- 参数表单 -->
    <el-card class="card" shadow="never" header="生成参数">
      <el-form label-width="90px" class="param-form">
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="学科">
              <el-select v-model="form.subjectId" placeholder="选择学科" filterable style="width: 100%" @change="onSubjectChange">
                <el-option v-for="s in subjects" :key="s.id" :label="s.name" :value="s.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="章节">
              <el-select v-model="form.chapterId" placeholder="可选" clearable filterable style="width: 100%">
                <el-option v-for="c in chapters" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="题型">
              <el-select v-model="form.questionType" style="width: 100%">
                <el-option v-for="t in QUESTION_TYPES" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="知识点">
          <SubjectTreeSelect v-model="form.knowledgePointIds" :max-count="5" :subject-id="form.subjectId" placeholder="选择 1~5 个知识点（仅显示所选学科）" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="数量">
              <el-input-number v-model="form.questionCount" :min="1" :max="10" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="难度">
              <el-select v-model="form.difficulty" style="width: 100%">
                <el-option v-for="d in DIFFICULTIES" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="分值">
              <el-input-number v-model="form.score" :min="0.5" :step="0.5" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="附加要求">
          <el-input v-model="form.extraRequirements" type="textarea" :rows="2" maxlength="500" placeholder="选填，如：结合真实生活情境、题目不得重复" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="generating" @click="doGenerate">
            {{ generating ? '正在生成，请稍候（约 10~60 秒）…' : '开始生成' }}
          </el-button>
          <span v-if="genTip" class="gen-tip">{{ genTip }}</span>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 生成结果 -->
    <el-card v-if="questions.length" class="card" shadow="never">
      <template #header>
        <div class="result-header">
          <span>生成结果（成功 {{ successCount }} 题 / 失败 {{ failCount }} 题）</span>
          <div>
            <el-button type="primary" :loading="saving" @click="doSave">保存修改</el-button>
            <el-button type="success" :loading="submitting" :disabled="!checkedSeqNos.length" @click="doSubmit">
              提交所选（{{ checkedSeqNos.length }}）
            </el-button>
          </div>
        </div>
      </template>

      <div v-for="q in questions" :key="q.seqNo" class="question-card">
        <div class="q-header">
          <el-checkbox :model-value="checkedSeqNos.includes(q.seqNo)" @change="(v: boolean) => toggleCheck(q.seqNo, v)">
            <b>第 {{ q.seqNo + 1 }} 题</b>
          </el-checkbox>
          <el-tag size="small" :type="typeTag(q.type)">{{ typeLabel(q.type) }}</el-tag>
          <span class="kp">{{ kpNames(q.knowledgePointIds) }}</span>
          <el-button size="small" :loading="regenerating[q.seqNo]" @click="doRegenerate(q)">重新生成此题</el-button>
        </div>

        <el-form label-width="60px" class="q-form">
          <el-form-item label="题干">
            <el-input v-model="q.stem" type="textarea" :rows="2" />
          </el-form-item>

          <!-- 单选/多选：选项编辑 -->
          <el-form-item v-if="q.type === 'single' || q.type === 'multiple'" label="选项">
            <div class="options-editor">
              <div v-for="(opt, i) in q.options" :key="i" class="option-row">
                <el-radio v-if="q.type === 'single'" :model-value="q.answer as string" :value="opt.key" @change="() => (q.answer = opt.key)">
                  {{ opt.key }}
                </el-radio>
                <el-checkbox v-else :model-value="(q.answer as string[]).includes(opt.key)" @change="(v: boolean) => toggleAnswer(q, opt.key, v)">
                  {{ opt.key }}
                </el-checkbox>
                <el-input v-model="opt.text" style="flex: 1" />
                <el-button size="small" link type="danger" :disabled="q.options.length <= 2" @click="q.options.splice(i, 1)">删</el-button>
              </div>
              <el-button size="small" :disabled="q.options.length >= 6" @click="q.options.push({ key: nextKey(q.options.length), text: '' })">
                添加选项
              </el-button>
            </div>
          </el-form-item>

          <!-- 判断 -->
          <el-form-item v-if="q.type === 'judge'" label="答案">
            <el-radio-group v-model="q.answer">
              <el-radio value="T">正确</el-radio>
              <el-radio value="F">错误</el-radio>
            </el-radio-group>
          </el-form-item>

          <!-- 填空：多空用 | 分隔 -->
          <el-form-item v-if="q.type === 'fill'" label="答案">
            <el-input v-model="fillAnswerText[q.seqNo]" placeholder="多个空答案用 | 分隔，如：牛顿 | 力" />
          </el-form-item>

          <!-- 简答 -->
          <el-form-item v-if="q.type === 'short'" label="答案">
            <el-input v-model="q.answer as string" type="textarea" :rows="2" placeholder="参考答案要点" />
          </el-form-item>

          <el-form-item label="解析">
            <el-input v-model="q.analysis" type="textarea" :rows="2" placeholder="解析（选填）" />
          </el-form-item>
        </el-form>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import SubjectTreeSelect from '@/components/SubjectTreeSelect.vue'
import { getSubjectTree } from '@/api/modules/subject'
import type { SubjectNode } from '@/api/modules/subject'
import {
  generateQuestions,
  regenerate,
  saveDraft,
  submitQuestions
} from '@/api/modules/generate'
import type { DraftQuestionDTO } from '@/api/modules/generate'
import { DIFFICULTIES, QUESTION_TYPES, QUESTION_TYPE_DEFAULT_SCORE } from '@/utils/constants'
import type { QuestionType } from '@/utils/constants'

const subjects = ref<SubjectNode[]>([])
const chapters = computed(() => {
  const s = subjects.value.find((x) => x.id === form.subjectId)
  return s ? s.chapters : []
})

const form = reactive({
  subjectId: '',
  chapterId: '',
  knowledgePointIds: [] as string[],
  questionType: 'single' as QuestionType,
  questionCount: 5,
  difficulty: 'medium',
  score: 5,
  extraRequirements: ''
})

const generating = ref(false)
const saving = ref(false)
const submitting = ref(false)
const genTip = ref('')

const questions = ref<DraftQuestionDTO[]>([])
const recordId = ref('')
const successCount = ref(0)
const failCount = ref(0)
const checkedSeqNos = ref<number[]>([])
const regenerating = reactive<Record<number, boolean>>({})
const fillAnswerText = reactive<Record<number, string>>({})

function typeLabel(t: string) {
  return QUESTION_TYPES.find((x) => x.value === t)?.label || t
}

function typeTag(t: string) {
  return ({ single: 'primary', multiple: 'success', judge: 'warning', fill: 'danger', short: 'info' })[t] || 'info'
}

function nextKey(n: number) {
  return String.fromCharCode(65 + n)
}

/** 显示知识点名称（从树中查） */
function kpNames(ids: string[]) {
  const names: string[] = []
  for (const s of subjects.value) {
    for (const c of s.chapters) {
      for (const kp of c.knowledgePoints) {
        if (ids.includes(kp.id)) names.push(kp.name)
      }
    }
  }
  return names.join('、')
}

function toggleCheck(seqNo: number, v: boolean) {
  if (v) {
    checkedSeqNos.value.push(seqNo)
  } else {
    checkedSeqNos.value = checkedSeqNos.value.filter((x) => x !== seqNo)
  }
}

function toggleAnswer(q: DraftQuestionDTO, key: string, v: boolean) {
  const arr = [...(q.answer as string[])]
  q.answer = v ? [...arr, key] : arr.filter((x) => x !== key)
}

function onSubjectChange() {
  form.chapterId = ''
  // 切换学科后清空已选知识点（不同学科的知识点不通用，避免"选物理却带数学知识点"）
  form.knowledgePointIds = []
}

watch(
  () => form.questionType,
  (t) => {
    form.score = QUESTION_TYPE_DEFAULT_SCORE[t]
  }
)

async function doGenerate() {
  if (!form.subjectId) return ElMessage.warning('请选择学科')
  if (!form.knowledgePointIds.length) return ElMessage.warning('请选择至少 1 个知识点')
  generating.value = true
  genTip.value = ''
  try {
    const resp = await generateQuestions({
      subjectId: form.subjectId,
      chapterId: form.chapterId || undefined,
      knowledgePointIds: form.knowledgePointIds,
      questionType: form.questionType,
      questionCount: form.questionCount,
      difficulty: form.difficulty,
      score: form.score,
      extraRequirements: form.extraRequirements || undefined
    })
    recordId.value = resp.recordId
    successCount.value = resp.successCount
    failCount.value = resp.failCount
    questions.value = resp.questions.map((q) => ({ ...q, options: [...q.options] }))
    checkedSeqNos.value = []
    resp.questions.forEach((q) => {
      fillAnswerText[q.seqNo] = Array.isArray(q.answer) ? q.answer.join(' | ') : String(q.answer)
    })
    genTip.value = resp.failCount > 0 ? `（部分失败：${resp.errorMsg || '模型输出解析失败'}）` : `耗时 ${resp.durationMs}ms`
    ElMessage.success(`生成完成：成功 ${resp.successCount} 题 / 失败 ${resp.failCount} 题`)
  } finally {
    generating.value = false
  }
}

async function doSave() {
  saving.value = true
  try {
    const payload = questions.value.map((q) => {
      const answer =
        q.type === 'fill' ? fillAnswerText[q.seqNo].split(/[|｜]/).map((s) => s.trim()).filter(Boolean) : q.answer
      return {
        seqNo: q.seqNo,
        stem: q.stem,
        options: q.options,
        answer,
        analysis: q.analysis,
        difficulty: form.difficulty,
        score: form.score,
        knowledgePointIds: q.knowledgePointIds
      }
    })
    await saveDraft(recordId.value, payload)
    ElMessage.success('草稿已保存')
  } finally {
    saving.value = false
  }
}

async function doRegenerate(q: DraftQuestionDTO) {
  const { value } = await ElMessageBox.prompt('为什么重新生成此题？（如：情境重复、选项迷惑性不足）', '单题重新生成', {
    inputValue: '',
    confirmButtonText: '重新生成',
    cancelButtonText: '取消'
  }).catch(() => ({ value: null }))
  if (value === null) return
  regenerating[q.seqNo] = true
  try {
    const resp = await regenerate(recordId.value, q.seqNo, value || undefined)
    const idx = questions.value.findIndex((x) => x.seqNo === q.seqNo)
    if (idx >= 0) {
      questions.value[idx] = { ...resp, options: [...resp.options] }
      if (resp.type === 'fill') {
        fillAnswerText[resp.seqNo] = Array.isArray(resp.answer) ? resp.answer.join(' | ') : String(resp.answer)
      }
    }
    ElMessage.success('该题已重新生成')
  } finally {
    regenerating[q.seqNo] = false
  }
}

async function doSubmit() {
  const confirmed = await ElMessageBox.confirm(
    `确认将勾选的 ${checkedSeqNos.value.length} 道题提交${'（个人空间将直接入库，团队空间进入审核队列）'}？`,
    '提交',
    { type: 'warning' }
  ).catch(() => false)
  if (!confirmed) return
  submitting.value = true
  try {
    const count = await submitQuestions(recordId.value, checkedSeqNos.value)
    ElMessage.success(`已提交 ${count} 道题`)
    checkedSeqNos.value = []
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  subjects.value = await getSubjectTree()
})
</script>

<style scoped lang="scss">
.generate-page {
  display: flex;
  flex-direction: column;
  gap: 16px;

  .card {
    width: 100%;
  }

  .param-form {
    width: 100%;
  }

  .gen-tip {
    margin-left: 12px;
    color: var(--el-text-color-secondary);
    font-size: 13px;
  }

  .result-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .question-card {
    border: 1px solid var(--el-border-color-lighter);
    border-radius: 8px;
    padding: 12px 16px;
    margin-bottom: 12px;

    .q-header {
      display: flex;
      align-items: center;
      gap: 12px;
      margin-bottom: 8px;

      .kp {
        flex: 1;
        color: var(--el-text-color-secondary);
        font-size: 12px;
      }
    }

    .q-form {
      max-width: 100%;
    }

    .options-editor {
      width: 100%;

      .option-row {
        display: flex;
        align-items: center;
        gap: 8px;
        margin-bottom: 6px;
      }
    }
  }
}
</style>
