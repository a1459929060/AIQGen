<template>
  <div class="page subject-admin">
    <div class="page-head">
      <div>
        <h1>分类管理</h1>
        <p class="page-meta">学科、章节与知识点</p>
      </div>
    </div>

    <el-alert
      class="scope-tip"
      type="info"
      :closable="false"
      show-icon
      title="平台公共分类为只读；在学科下新增的章节、在章节下新增的知识点会自动归属本空间（私有），可编辑和删除；也可先通过「新增学科」创建本空间自己的学科。"
    />
    <div class="cols">
      <!-- 学科列 -->
    <el-card class="col" shadow="never">
      <template #header>
        <div class="col-header">
          <span>学科</span>
          <el-button type="primary" size="small" @click="openCreateSubject">新增学科</el-button>
        </div>
      </template>
      <div v-loading="loading" class="list">
        <div
          v-for="s in subjects"
          :key="s.id"
          class="item"
          :class="{ active: s.id === currentSubject?.id }"
          @click="selectSubject(s)"
        >
          <div class="item-main">
            <span class="name">{{ s.name }}</span>
            <el-tag size="small" :type="s.scope === 'platform' ? 'info' : 'success'">
              {{ s.scope === 'platform' ? '公共' : '私有' }}
            </el-tag>
          </div>
          <div class="item-ops">
            <el-button
              v-if="s.scope === 'private'"
              link
              type="primary"
              size="small"
              @click.stop="openEditSubject(s)"
            >
              编辑
            </el-button>
            <el-button
              v-if="s.scope === 'private'"
              link
              type="danger"
              size="small"
              @click.stop="removeSubject(s)"
            >
              删除
            </el-button>
            <span v-else class="readonly">只读</span>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 章节列 -->
    <el-card class="col" shadow="never">
      <template #header>
        <div class="col-header">
          <span>章节（{{ currentSubject ? currentSubject.name : '未选择学科' }}）</span>
          <el-button
            type="primary"
            size="small"
            :disabled="!currentSubject"
            @click="openCreateChapter"
          >
            新增章节
          </el-button>
        </div>
      </template>
      <div v-loading="loading" class="list">
        <div
          v-for="c in chapters"
          :key="c.id"
          class="item"
          :class="{ active: c.id === currentChapter?.id }"
          @click="selectChapter(c)"
        >
          <div class="item-main">
            <span class="name">{{ c.name }}</span>
          </div>
          <div class="item-ops">
            <template v-if="c.scope === 'private'">
              <el-button link type="primary" size="small" @click.stop="openEditChapter(c)">编辑</el-button>
              <el-button link type="danger" size="small" @click.stop="removeChapter(c)">删除</el-button>
            </template>
            <span v-else class="readonly">只读</span>
          </div>
        </div>
        <el-empty v-if="!loading && currentSubject && !chapters.length" description="暂无章节" :image-size="60" />
        <el-empty v-if="!currentSubject" description="请先选择学科" :image-size="60" />
      </div>
    </el-card>

    <!-- 知识点列 -->
    <el-card class="col" shadow="never">
      <template #header>
        <div class="col-header">
          <span>知识点（{{ currentChapter ? currentChapter.name : '未选择章节' }}）</span>
          <el-button
            type="primary"
            size="small"
            :disabled="!currentChapter"
            @click="openCreateKp"
          >
            新增知识点
          </el-button>
        </div>
      </template>
      <div v-loading="loading" class="list">
        <div v-for="kp in kps" :key="kp.id" class="item">
          <div class="item-main">
            <span class="name">{{ kp.name }}</span>
            <span class="desc">{{ kp.description }}</span>
          </div>
          <div class="item-ops">
            <template v-if="kp.scope === 'private'">
              <el-button link type="primary" size="small" @click="openEditKp(kp)">编辑</el-button>
              <el-button link type="danger" size="small" @click="removeKp(kp)">删除</el-button>
            </template>
            <span v-else class="readonly">只读</span>
          </div>
        </div>
        <el-empty v-if="!loading && currentChapter && !kps.length" description="暂无知识点" :image-size="60" />
        <el-empty v-if="!currentChapter" description="请先选择章节" :image-size="60" />
      </div>
    </el-card>
    </div>

    <!-- 名称编辑弹窗（学科/章节/知识点通用） -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="420px">
      <el-form label-width="90px" @submit.prevent>
        <el-form-item label="名称">
          <el-input v-model="dialogForm.name" maxlength="100" />
        </el-form-item>
        <el-form-item v-if="dialogType === 'kp'" label="说明">
          <el-input v-model="dialogForm.description" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveDialog">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createChapter,
  createKp,
  createSubject,
  deleteChapter,
  deleteKp,
  deleteSubject,
  listAdminChapters,
  listAdminKps,
  listAdminSubjects,
  updateChapter,
  updateKp,
  updateSubject
} from '@/api/modules/subject'
import type { ChapterAdminVO, KpAdminVO, SubjectAdminVO } from '@/api/modules/subject'

const subjects = ref<SubjectAdminVO[]>([])
const chapters = ref<ChapterAdminVO[]>([])
const kps = ref<KpAdminVO[]>([])
const currentSubject = ref<SubjectAdminVO | null>(null)
const currentChapter = ref<ChapterAdminVO | null>(null)
const loading = ref(false)

// 弹窗状态：type = subject / chapter / kp
const dialogVisible = ref(false)
const dialogType = ref<'subject' | 'chapter' | 'kp'>('subject')
const dialogMode = ref<'create' | 'edit'>('create')
const dialogTitle = ref('')
const saving = ref(false)
const dialogForm = reactive({ name: '', description: '' })
let editingId = ''

async function loadSubjects() {
  loading.value = true
  try {
    subjects.value = await listAdminSubjects()
  } finally {
    loading.value = false
  }
}

async function selectSubject(s: SubjectAdminVO) {
  currentSubject.value = s
  currentChapter.value = null
  kps.value = []
  loading.value = true
  try {
    chapters.value = await listAdminChapters(s.id)
  } finally {
    loading.value = false
  }
}

async function selectChapter(c: ChapterAdminVO) {
  currentChapter.value = c
  loading.value = true
  try {
    kps.value = await listAdminKps({ chapterId: c.id })
  } finally {
    loading.value = false
  }
}

// ---------------- 学科 ----------------

function openCreateSubject() {
  dialogType.value = 'subject'
  dialogMode.value = 'create'
  dialogTitle.value = '新增学科'
  dialogForm.name = ''
  dialogForm.description = ''
  editingId = ''
  dialogVisible.value = true
}

function openEditSubject(s: SubjectAdminVO) {
  dialogType.value = 'subject'
  dialogMode.value = 'edit'
  dialogTitle.value = '编辑学科'
  dialogForm.name = s.name
  dialogForm.description = ''
  editingId = s.id
  dialogVisible.value = true
}

async function removeSubject(s: SubjectAdminVO) {
  const ok = await ElMessageBox.confirm(`确认删除学科「${s.name}」？`, '删除学科', { type: 'warning' }).catch(() => false)
  if (!ok) return
  await deleteSubject(s.id)
  ElMessage.success('已删除')
  currentSubject.value = null
  currentChapter.value = null
  chapters.value = []
  kps.value = []
  await loadSubjects()
}

// ---------------- 章节 ----------------

function openCreateChapter() {
  dialogType.value = 'chapter'
  dialogMode.value = 'create'
  dialogTitle.value = '新增章节'
  dialogForm.name = ''
  dialogForm.description = ''
  editingId = ''
  dialogVisible.value = true
}

function openEditChapter(c: ChapterAdminVO) {
  dialogType.value = 'chapter'
  dialogMode.value = 'edit'
  dialogTitle.value = '编辑章节'
  dialogForm.name = c.name
  dialogForm.description = ''
  editingId = c.id
  dialogVisible.value = true
}

async function removeChapter(c: ChapterAdminVO) {
  const ok = await ElMessageBox.confirm(`确认删除章节「${c.name}」？`, '删除章节', { type: 'warning' }).catch(() => false)
  if (!ok) return
  await deleteChapter(c.id)
  ElMessage.success('已删除')
  await selectSubject(currentSubject.value as SubjectAdminVO)
}

// ---------------- 知识点 ----------------

function openCreateKp() {
  dialogType.value = 'kp'
  dialogMode.value = 'create'
  dialogTitle.value = '新增知识点'
  dialogForm.name = ''
  dialogForm.description = ''
  editingId = ''
  dialogVisible.value = true
}

function openEditKp(kp: KpAdminVO) {
  dialogType.value = 'kp'
  dialogMode.value = 'edit'
  dialogTitle.value = '编辑知识点'
  dialogForm.name = kp.name
  dialogForm.description = kp.description || ''
  editingId = kp.id
  dialogVisible.value = true
}

async function removeKp(kp: KpAdminVO) {
  const ok = await ElMessageBox.confirm(`确认删除知识点「${kp.name}」？`, '删除知识点', { type: 'warning' }).catch(() => false)
  if (!ok) return
  await deleteKp(kp.id)
  ElMessage.success('已删除')
  await selectChapter(currentChapter.value as ChapterAdminVO)
}

// ---------------- 弹窗保存 ----------------

async function saveDialog() {
  if (!dialogForm.name.trim()) {
    ElMessage.warning('请输入名称')
    return
  }
  saving.value = true
  try {
    if (dialogType.value === 'subject') {
      if (dialogMode.value === 'create') {
        const s = await createSubject({ name: dialogForm.name.trim() })
        await loadSubjects()
        await selectSubject(s)
      } else {
        await updateSubject(editingId, { name: dialogForm.name.trim() })
        await loadSubjects()
        if (currentSubject.value?.id === editingId) {
          currentSubject.value.name = dialogForm.name.trim()
        }
      }
    } else if (dialogType.value === 'chapter') {
      if (dialogMode.value === 'create') {
        const c = await createChapter({ subjectId: currentSubject.value!.id, name: dialogForm.name.trim() })
        await selectSubject(currentSubject.value!)
        currentChapter.value = c
        await selectChapter(c)
      } else {
        await updateChapter(editingId, { subjectId: currentSubject.value!.id, name: dialogForm.name.trim() })
        await selectSubject(currentSubject.value!)
        if (currentChapter.value?.id === editingId) {
          currentChapter.value.name = dialogForm.name.trim()
        }
      }
    } else {
      if (dialogMode.value === 'create') {
        await createKp({ chapterId: currentChapter.value!.id, name: dialogForm.name.trim(), description: dialogForm.description.trim() || undefined })
        await selectChapter(currentChapter.value!)
      } else {
        await updateKp(editingId, {
          chapterId: currentChapter.value!.id,
          name: dialogForm.name.trim(),
          description: dialogForm.description.trim() || undefined
        })
        await selectChapter(currentChapter.value!)
      }
    }
    dialogVisible.value = false
    ElMessage.success('已保存')
  } finally {
    saving.value = false
  }
}

onMounted(loadSubjects)
</script>

<style scoped lang="scss">
.subject-admin {
  display: flex;
  flex-direction: column;
  gap: 16px;

  .cols {
    display: flex;
    gap: 16px;
    align-items: flex-start;
  }

  .col {
    flex: 1;
    min-width: 0;
  }

  .col-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .list {
    max-height: 560px;
    overflow-y: auto;
  }

  .item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 8px 10px;
    border-radius: 6px;
    cursor: pointer;

    &:hover {
      background: var(--el-fill-color-light);
    }

    &.active {
      background: var(--el-color-primary-light-9);
    }

    .item-main {
      display: flex;
      flex-direction: column;
      gap: 2px;
      min-width: 0;

      .name {
        font-size: 14px;
      }

      .desc {
        font-size: 12px;
        color: var(--el-text-color-secondary);
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
        max-width: 220px;
      }
    }

    .readonly {
      font-size: 12px;
      color: var(--el-text-color-placeholder);
    }
  }
}
</style>
