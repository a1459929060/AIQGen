<template>
  <div class="page team-admin">
    <div class="page-head">
      <div>
        <h1>团队管理</h1>
        <p class="page-meta">空间信息、邀请码与成员</p>
      </div>
    </div>

    <!-- 团队信息 -->
    <el-card class="card" shadow="never" header="团队信息">
      <el-form :inline="true">
        <el-form-item label="团队名称">
          <el-input v-model="teamName" style="width: 260px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingTeam" @click="saveTeam">保存名称</el-button>
        </el-form-item>
        <el-form-item v-if="team?.type === 'team'" label="邀请码">
          <el-input :model-value="team.code" readonly class="invite-input" />
          <el-button class="copy-btn" @click="copyCode">复制</el-button>
          <el-button type="danger" plain :loading="resetting" @click="resetCode">重置邀请码</el-button>
        </el-form-item>
      </el-form>
      <el-alert
        v-if="team?.type === 'team'"
        type="info"
        :closable="false"
        show-icon
        title="教师注册时选择「加入团队」并填写该邀请码，注册后处于待审核状态，由你在下方成员列表中审核通过。"
      />
      <el-alert
        v-else
        type="info"
        :closable="false"
        show-icon
        title="这是你的个人空间：你可以使用全部教师功能，并管理自己的分类与模型配置。"
      />
    </el-card>

    <!-- 成员列表（仅团队模式） -->
    <el-card v-if="team?.type === 'team'" class="card" shadow="never">
      <template #header>
        <div class="member-header">
          <span>成员管理</span>
          <div>
            <el-input
              v-model="query.keyword"
              placeholder="用户名/姓名"
              clearable
              style="width: 180px"
              @keyup.enter="loadUsers"
            />
            <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px" @change="loadUsers">
              <el-option label="待审核" value="pending" />
              <el-option label="启用" value="active" />
              <el-option label="禁用" value="disabled" />
            </el-select>
            <el-button type="primary" @click="loadUsers">查询</el-button>
            <el-button type="success" @click="openCreate">新增教师</el-button>
          </div>
        </div>
      </template>

      <el-table :data="users" v-loading="loading">
        <el-table-column prop="username" label="用户名" min-width="120" />
        <el-table-column prop="realName" label="姓名" min-width="100" />
        <el-table-column prop="role" label="角色" width="90">
          <template #default="{ row }">
            {{ row.role === 'admin' ? '管理员' : '教师' }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="注册时间" min-width="160" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'pending'"
              type="success"
              size="small"
              @click="approve(row)"
            >
              审核通过
            </el-button>
            <el-button
              v-if="row.status === 'active'"
              type="warning"
              size="small"
              @click="disable(row)"
            >
              禁用
            </el-button>
            <el-button
              v-if="row.status === 'disabled'"
              type="primary"
              size="small"
              @click="enable(row)"
            >
              启用
            </el-button>
            <el-button type="danger" size="small" plain @click="remove(row)">删除</el-button>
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
        @current-change="loadUsers"
        @size-change="loadUsers"
      />
    </el-card>

    <!-- 新增教师弹窗 -->
    <el-dialog v-model="createVisible" title="新增教师账户" width="460px">
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="90px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="createForm.username" placeholder="4-20 位字母、数字或下划线" />
        </el-form-item>
        <el-form-item label="真实姓名" prop="realName">
          <el-input v-model="createForm.realName" />
        </el-form-item>
        <el-form-item label="初始密码" prop="password">
          <el-input v-model="createForm.password" type="password" show-password placeholder="8-20 位，含字母和数字" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="createForm.email" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  createUser,
  getTeam,
  listUsers,
  removeUser,
  resetInviteCode,
  updateTeam,
  updateUserStatus
} from '@/api/modules/auth'
import type { TeamVO, UserVO } from '@/api/modules/auth'
import { copyText } from '@/utils/clipboard'

const team = ref<TeamVO | null>(null)
const teamName = ref('')
const savingTeam = ref(false)
const resetting = ref(false)

const users = ref<UserVO[]>([])
const total = ref('0')
const loading = ref(false)
const query = reactive({ keyword: '', status: '', page: 1, size: 10 })

const createVisible = ref(false)
const creating = ref(false)
const createFormRef = ref<FormInstance>()
const createForm = reactive({ username: '', realName: '', password: '', email: '' })
const createRules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]{4,20}$/, message: '4-20 位字母、数字或下划线', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d)[\S]{8,20}$/, message: '8-20 位且同时包含字母和数字', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

function statusLabel(status: string) {
  return { pending: '待审核', active: '启用', disabled: '禁用' }[status] || status
}

function statusTag(status: string) {
  return { pending: 'warning', active: 'success', disabled: 'info' }[status] || 'info'
}

async function loadTeam() {
  team.value = await getTeam()
  teamName.value = team.value.name
}

async function loadUsers() {
  loading.value = true
  try {
    const data = await listUsers({
      keyword: query.keyword || undefined,
      status: query.status || undefined,
      page: query.page,
      size: query.size
    })
    users.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function saveTeam() {
  savingTeam.value = true
  try {
    await updateTeam(teamName.value)
    ElMessage.success('团队名称已保存')
    await loadTeam()
  } finally {
    savingTeam.value = false
  }
}

async function copyCode() {
  if (!team.value?.code) return
  const ok = await copyText(team.value.code)
  if (ok) {
    ElMessage.success('邀请码已复制')
  } else {
    ElMessage.warning('自动复制失败，请手动选中上方邀请码输入框中的内容复制（Ctrl+C）')
  }
}

async function resetCode() {
  const confirmed = await ElMessageBox.confirm(
    '重置后旧邀请码立即失效，确认重置？',
    '重置邀请码',
    { type: 'warning' }
  ).catch(() => false)
  if (!confirmed) return
  resetting.value = true
  try {
    team.value = await resetInviteCode()
    teamName.value = team.value.name
    ElMessage.success('邀请码已重置')
  } finally {
    resetting.value = false
  }
}

function openCreate() {
  createForm.username = ''
  createForm.realName = ''
  createForm.password = ''
  createForm.email = ''
  createVisible.value = true
}

async function doCreate() {
  const valid = await createFormRef.value?.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    await createUser({
      username: createForm.username,
      realName: createForm.realName,
      password: createForm.password,
      email: createForm.email || undefined
    })
    ElMessage.success('教师账户已创建（直接启用）')
    createVisible.value = false
    await loadUsers()
  } finally {
    creating.value = false
  }
}

async function approve(row: UserVO) {
  await updateUserStatus(row.id, 'active')
  ElMessage.success('审核已通过')
  await loadUsers()
}

async function disable(row: UserVO) {
  const confirmed = await ElMessageBox.confirm(`确认禁用成员「${row.realName}」？`, '禁用', { type: 'warning' }).catch(() => false)
  if (!confirmed) return
  await updateUserStatus(row.id, 'disabled')
  ElMessage.success('已禁用')
  await loadUsers()
}

async function enable(row: UserVO) {
  await updateUserStatus(row.id, 'active')
  ElMessage.success('已启用')
  await loadUsers()
}

async function remove(row: UserVO) {
  const confirmed = await ElMessageBox.confirm(
    `删除后该成员将无法登录，确认删除「${row.realName}」？`,
    '删除成员',
    { type: 'error' }
  ).catch(() => false)
  if (!confirmed) return
  await removeUser(row.id)
  ElMessage.success('已删除')
  await loadUsers()
}

onMounted(async () => {
  await loadTeam()
  if (team.value?.type === 'team') {
    await loadUsers()
  }
})
</script>

<style scoped lang="scss">
.team-admin {
  display: flex;
  flex-direction: column;
  gap: 16px;

  .card {
    width: 100%;
  }

  .member-header {
    display: flex;
    align-items: center;
    justify-content: space-between;

    > div {
      display: flex;
      gap: 8px;
    }
  }

  .pagination {
    margin-top: 16px;
    justify-content: flex-end;
  }

  .invite-input {
    width: 150px;
  }

  .copy-btn {
    margin-left: 8px;
  }
}
</style>
