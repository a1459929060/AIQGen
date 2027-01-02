<template>
  <div class="page templates">
    <div class="page-head">
      <div>
        <h1>提示词模板</h1>
        <p class="page-meta">按题型维护系统与用户提示词</p>
      </div>
      <div class="page-actions">
        <el-button type="primary" @click="openCreate">新增模板</el-button>
      </div>
    </div>

    <el-card class="card" shadow="never">

      <el-alert
        class="tip"
        type="info"
        :closable="false"
        show-icon
        title="平台内置模板只读（可复制内容后新建自己的模板）；生成时按「本空间启用中模板 → 平台内置模板」取用。"
      />

      <el-table :data="templates" v-loading="loading">
        <el-table-column prop="name" label="模板名称" min-width="140" />
        <el-table-column prop="type" label="题型" width="100">
          <template #default="{ row }">{{ typeLabel(row.type) }}</template>
        </el-table-column>
        <el-table-column label="来源" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.scope === 'platform' ? 'info' : 'success'">
              {{ row.scope === 'platform' ? '平台内置' : '本空间' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="启用" width="80">
          <template #default="{ row }">
            <el-switch
              :model-value="row.enabled === 1"
              :disabled="row.scope === 'platform'"
              @change="(v: boolean) => toggle(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openTest(row)">试运行</el-button>
            <el-button v-if="row.scope === 'private'" link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.scope === 'private'" link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 编辑/新增弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogMode === 'create' ? '新增模板' : '编辑模板'" width="720px">
      <el-form label-width="90px">
        <el-form-item label="题型">
          <el-select v-model="editForm.type" style="width: 200px">
            <el-option v-for="t in QUESTION_TYPES" :key="t.value" :label="t.label" :value="t.value" />
            <el-option label="变式题" value="variant" />
          </el-select>
        </el-form-item>
        <el-form-item label="模板名称">
          <el-input v-model="editForm.name" />
        </el-form-item>
        <el-form-item label="系统提示词">
          <el-input v-model="editForm.systemPrompt" type="textarea" :rows="6" />
        </el-form-item>
        <el-form-item label="用户提示词">
          <el-input v-model="editForm.userPrompt" type="textarea" :rows="6" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="editForm.description" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="editForm.enabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 试运行弹窗 -->
    <el-dialog v-model="testVisible" title="模板试运行（真实调用，计入配额）" width="560px">
      <p class="test-name">模板：{{ testRow?.name }}（{{ typeLabel(testRow?.type || '') }}）</p>
      <el-form label-width="90px">
        <el-form-item label="学科名">
          <el-input v-model="testVars.subject_name" />
        </el-form-item>
        <el-form-item label="知识点">
          <el-input v-model="testVars.knowledge_points" />
        </el-form-item>
        <el-form-item label="数量">
          <el-input-number v-model="testVars.question_count" :min="1" :max="3" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="testVars.difficulty" style="width: 160px">
            <el-option label="容易" value="容易" />
            <el-option label="中等" value="中等" />
            <el-option label="困难" value="困难" />
          </el-select>
        </el-form-item>
        <el-form-item label="分值">
          <el-input-number v-model="testVars.score" :min="1" :max="100" />
        </el-form-item>
      </el-form>
      <el-alert v-if="testOutput" type="success" :closable="false" class="test-out">
        <pre>{{ testOutput }}</pre>
      </el-alert>
      <template #footer>
        <el-button @click="testVisible = false">关闭</el-button>
        <el-button type="primary" :loading="testing" @click="runTest">试运行</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createTemplate,
  deleteTemplate,
  listTemplates,
  testTemplate,
  updateTemplate,
  updateTemplateStatus
} from '@/api/modules/llm'
import type { PromptTemplateVO } from '@/api/modules/llm'
import { QUESTION_TYPES } from '@/utils/constants'

const templates = ref<PromptTemplateVO[]>([])
const loading = ref(false)

const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const saving = ref(false)
let editingId = ''
const editForm = reactive({ type: 'single', name: '', systemPrompt: '', userPrompt: '', description: '', enabled: true })

const testVisible = ref(false)
const testing = ref(false)
const testRow = ref<PromptTemplateVO | null>(null)
const testOutput = ref('')
const testVars = reactive({
  subject_name: '数学',
  knowledge_points: '函数的概念与表示',
  question_count: 1,
  difficulty: '中等',
  score: 5
})

function typeLabel(t: string) {
  if (t === 'variant') return '变式题'
  return QUESTION_TYPES.find((x) => x.value === t)?.label || t
}

async function load() {
  loading.value = true
  try {
    templates.value = await listTemplates()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  dialogMode.value = 'create'
  editingId = ''
  editForm.type = 'single'
  editForm.name = ''
  editForm.systemPrompt = ''
  editForm.userPrompt = ''
  editForm.description = ''
  editForm.enabled = true
  dialogVisible.value = true
}

function openEdit(row: PromptTemplateVO) {
  dialogMode.value = 'edit'
  editingId = row.id
  editForm.type = row.type
  editForm.name = row.name
  editForm.systemPrompt = row.systemPrompt
  editForm.userPrompt = row.userPrompt
  editForm.description = row.description || ''
  editForm.enabled = row.enabled === 1
  dialogVisible.value = true
}

async function save() {
  if (!editForm.name.trim() || !editForm.systemPrompt.trim() || !editForm.userPrompt.trim()) {
    return ElMessage.warning('名称与提示词内容不能为空')
  }
  saving.value = true
  try {
    const data = {
      type: editForm.type,
      name: editForm.name.trim(),
      systemPrompt: editForm.systemPrompt,
      userPrompt: editForm.userPrompt,
      description: editForm.description.trim() || undefined,
      enabled: editForm.enabled
    }
    if (dialogMode.value === 'create') {
      await createTemplate(data)
    } else {
      await updateTemplate(editingId, data)
    }
    dialogVisible.value = false
    ElMessage.success('已保存')
    await load()
  } finally {
    saving.value = false
  }
}

async function toggle(row: PromptTemplateVO, enabled: boolean) {
  await updateTemplateStatus(row.id, enabled)
  ElMessage.success(enabled ? '已启用' : '已停用')
  await load()
}

async function remove(row: PromptTemplateVO) {
  const ok = await ElMessageBox.confirm(`确认删除模板「${row.name}」？`, '删除', { type: 'warning' }).catch(() => false)
  if (!ok) return
  await deleteTemplate(row.id)
  ElMessage.success('已删除')
  await load()
}

function openTest(row: PromptTemplateVO) {
  testRow.value = row
  testOutput.value = ''
  testVisible.value = true
}

async function runTest() {
  testing.value = true
  testOutput.value = ''
  try {
    const output = await testTemplate(testRow.value!.id, {
      subject_name: testVars.subject_name,
      knowledge_points: testVars.knowledge_points,
      question_count: String(testVars.question_count),
      difficulty: testVars.difficulty,
      score: String(testVars.score)
    })
    testOutput.value = output
  } finally {
    testing.value = false
  }
}

onMounted(load)
</script>

<style scoped lang="scss">
.templates {
  .card {
    width: 100%;
  }

  .header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .tip {
    margin-bottom: 16px;
  }

  .test-name {
    margin: 0 0 12px;
    font-weight: 600;
  }

  .test-out {
    margin-top: 8px;

    pre {
      margin: 0;
      white-space: pre-wrap;
      font-size: 12px;
      max-height: 260px;
      overflow-y: auto;
    }
  }
}
</style>
