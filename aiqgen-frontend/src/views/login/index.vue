<template>
  <div class="login-page">
    <el-card class="card">
      <h2 class="title">AIQGen 智能辅助试题生成系统</h2>
      <p class="subtitle">AI 大模型辅助出题 · 个人/团队双模式</p>

      <el-tabs v-model="activeTab">
        <!-- 登录 -->
        <el-tab-pane label="登录" name="login">
          <el-form
            ref="loginFormRef"
            :model="loginForm"
            :rules="loginRules"
            label-width="80px"
            @keyup.enter="doLogin"
          >
            <el-form-item label="用户名" prop="username">
              <el-input v-model="loginForm.username" placeholder="请输入用户名" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input v-model="loginForm.password" type="password" show-password placeholder="请输入密码" />
            </el-form-item>
            <el-button type="primary" class="submit" :loading="loading" @click="doLogin">
              登 录
            </el-button>
          </el-form>
        </el-tab-pane>

        <!-- 注册 -->
        <el-tab-pane label="注册" name="register">
          <el-form ref="regFormRef" :model="regForm" :rules="regRules" label-width="90px">
            <el-form-item label="使用方式" prop="registerType">
              <el-radio-group v-model="regForm.registerType">
                <el-radio-button value="personal">个人使用</el-radio-button>
                <el-radio-button value="create-team">创建团队</el-radio-button>
                <el-radio-button value="join-team">加入团队</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-alert
              v-if="regForm.registerType === 'join-team'"
              class="reg-tip"
              type="info"
              :closable="false"
              show-icon
              title="加入团队请使用一个从未注册过的用户名；注册成功后需团队管理员审核通过才能登录。"
            />
            <el-form-item v-if="regForm.registerType === 'create-team'" label="团队名称" prop="teamName">
              <el-input v-model="regForm.teamName" placeholder="请输入团队名称" />
            </el-form-item>
            <el-form-item v-if="regForm.registerType === 'join-team'" label="邀请码" prop="inviteCode">
              <el-input v-model="regForm.inviteCode" placeholder="请输入团队邀请码" />
            </el-form-item>
            <el-form-item label="用户名" prop="username">
              <el-input v-model="regForm.username" placeholder="4-20 位字母、数字或下划线" />
            </el-form-item>
            <el-form-item label="真实姓名" prop="realName">
              <el-input v-model="regForm.realName" placeholder="请输入真实姓名" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input v-model="regForm.password" type="password" show-password placeholder="8-20 位，含字母和数字" />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="regForm.email" placeholder="选填" />
            </el-form-item>
            <el-button type="primary" class="submit" :loading="loading" @click="doRegister">
              注 册
            </el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { login, register } from '@/api/modules/auth'
import type { RegisterType } from '@/api/modules/auth'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const activeTab = ref('login')
const loading = ref(false)

const loginFormRef = ref<FormInstance>()
const loginForm = reactive({ username: '', password: '' })
const loginRules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const regFormRef = ref<FormInstance>()
const regForm = reactive({
  registerType: 'personal' as RegisterType,
  teamName: '',
  inviteCode: '',
  username: '',
  realName: '',
  password: '',
  email: ''
})
const regRules: FormRules = {
  teamName: [{ required: true, message: '请输入团队名称', trigger: 'blur' }],
  inviteCode: [{ required: true, message: '请输入邀请码', trigger: 'blur' }],
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]{4,20}$/, message: '4-20 位字母、数字或下划线', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d)[\S]{8,20}$/, message: '8-20 位且同时包含字母和数字', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

async function doLogin() {
  const valid = await loginFormRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const result = await login(loginForm.username, loginForm.password)
    userStore.applyLogin(result)
    ElMessage.success('登录成功')
    router.push((route.query.redirect as string) || '/')
  } finally {
    loading.value = false
  }
}

async function doRegister() {
  const valid = await regFormRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const result = await register({
      registerType: regForm.registerType,
      username: regForm.username,
      password: regForm.password,
      realName: regForm.realName,
      email: regForm.email || undefined,
      teamName: regForm.registerType === 'create-team' ? regForm.teamName : undefined,
      inviteCode: regForm.registerType === 'join-team' ? regForm.inviteCode : undefined
    })
    if (!result.token) {
      ElMessage.info('注册成功，等待团队管理员审核后即可登录')
      activeTab.value = 'login'
      loginForm.username = regForm.username
      return
    }
    userStore.applyLogin(result)
    ElMessage.success('注册成功')
    router.push('/')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #eef2f7 0%, #dde8f5 100%);

  .card {
    width: 460px;
  }

  .title {
    text-align: center;
    margin: 8px 0 4px;
  }

  .subtitle {
    text-align: center;
    color: var(--el-text-color-secondary);
    font-size: 13px;
    margin: 0 0 16px;
  }

  .submit {
    width: 100%;
  }

  .reg-tip {
    margin-bottom: 16px;
  }
}
</style>
