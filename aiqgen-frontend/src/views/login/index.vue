<template>
  <div class="login-page">
    <aside class="hero">
      <div class="brand">
        <span class="mark" aria-hidden="true">
          <svg viewBox="0 0 28 28"><path d="M6.6 21 13 7h2l6.4 14h-2.6l-1.5-3.5H10.7L9.2 21H6.6zm4.7-5.7h3.4L13 11.2l-1.7 4.1z" fill="#fff" /></svg>
        </span>
        <span class="brand-name">AIQGen</span>
      </div>
      <div class="hero-mid">
        <p class="hero-eyebrow">AI 辅助出题</p>
        <h1>让出题，<br />回到教学本身。</h1>
        <p class="hero-copy">选好知识点，AI 先出一版，你逐题把关。题库、组卷、导出在同一处完成。</p>
        <ul class="hero-points">
          <li v-for="point in points" :key="point">
            <svg viewBox="0 0 16 16" aria-hidden="true"><circle cx="8" cy="8" r="7" fill="none" stroke="#2997ff" stroke-width="1.3" /><path d="M4.8 8.2l2.1 2.1 4.3-4.4" fill="none" stroke="#2997ff" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" /></svg>
            {{ point }}
          </li>
        </ul>
      </div>
      <div class="hero-foot">AIQGen 2026</div>
    </aside>

    <main class="panel">
      <button class="theme-btn" type="button" @click="onToggleTheme">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="4" /><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" /></svg>
        <span>{{ darkMode ? '浅色' : '深色' }}</span>
      </button>

      <div class="form-wrap">
        <h2>{{ activeTab === 'login' ? '欢迎回来' : '开始使用' }}</h2>

        <div class="tabs" role="tablist">
          <button class="tab" :class="{ 'is-active': activeTab === 'login' }" type="button" role="tab" :aria-selected="activeTab === 'login'" @click="activeTab = 'login'">登录</button>
          <button class="tab" :class="{ 'is-active': activeTab === 'register' }" type="button" role="tab" :aria-selected="activeTab === 'register'" @click="activeTab = 'register'">注册</button>
        </div>

        <!-- 登录 -->
        <form v-show="activeTab === 'login'" class="pane" novalidate @submit.prevent="doLogin">
          <div class="field">
            <label for="loginUsername">用户名</label>
            <input id="loginUsername" v-model.trim="loginForm.username" type="text" placeholder="请输入用户名" autocomplete="username" />
          </div>
          <div class="field">
            <label for="loginPassword">密码</label>
            <input id="loginPassword" v-model.trim="loginForm.password" type="password" placeholder="请输入密码" autocomplete="current-password" />
          </div>
          <button class="btn-primary" type="submit" :disabled="loading">{{ loading ? '登录中…' : '登录' }}</button>
          <p class="switch-line">还没有账号？<button type="button" class="link" @click="activeTab = 'register'">创建账号</button></p>
        </form>

        <!-- 注册 -->
        <form v-show="activeTab === 'register'" class="pane" novalidate @submit.prevent="doRegister">
          <div class="field">
            <span class="field-label">使用方式</span>
            <div class="segmented" role="tablist">
              <button type="button" class="seg" :class="{ 'is-active': regForm.registerType === 'personal' }" @click="regForm.registerType = 'personal'">个人使用</button>
              <button type="button" class="seg" :class="{ 'is-active': regForm.registerType === 'create-team' }" @click="regForm.registerType = 'create-team'">创建团队</button>
              <button type="button" class="seg" :class="{ 'is-active': regForm.registerType === 'join-team' }" @click="regForm.registerType = 'join-team'">加入团队</button>
            </div>
          </div>
          <div v-if="regForm.registerType === 'create-team'" class="field">
            <label for="teamName">团队名称</label>
            <input id="teamName" v-model.trim="regForm.teamName" type="text" placeholder="请输入团队名称" />
          </div>
          <div v-if="regForm.registerType === 'join-team'" class="field">
            <label for="inviteCode">邀请码</label>
            <input id="inviteCode" v-model.trim="regForm.inviteCode" type="text" placeholder="请输入团队邀请码" />
          </div>
          <div class="field">
            <label for="regUsername">用户名</label>
            <input id="regUsername" v-model.trim="regForm.username" type="text" placeholder="4 到 20 位字母、数字或下划线" autocomplete="username" />
          </div>
          <div class="field">
            <label for="regRealName">真实姓名</label>
            <input id="regRealName" v-model.trim="regForm.realName" type="text" placeholder="请输入真实姓名" />
          </div>
          <div class="field">
            <label for="regPassword">密码</label>
            <input id="regPassword" v-model.trim="regForm.password" type="password" placeholder="8 到 20 位，含字母和数字" autocomplete="new-password" />
          </div>
          <div class="field">
            <label for="regEmail">邮箱</label>
            <input id="regEmail" v-model.trim="regForm.email" type="email" placeholder="选填" autocomplete="email" />
          </div>
          <button class="btn-primary" type="submit" :disabled="loading">{{ loading ? '提交中…' : '注册' }}</button>
          <p class="switch-line">已有账号？<button type="button" class="link" @click="activeTab = 'login'">直接登录</button></p>
        </form>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login, register } from '@/api/modules/auth'
import type { RegisterType } from '@/api/modules/auth'
import { useUserStore } from '@/store/user'
import { isDarkTheme, toggleTheme } from '@/utils/theme'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const points = ['结构化出题', '题库审核', '智能组卷', '一键导出']
const darkMode = ref(isDarkTheme())

const activeTab = ref<'login' | 'register'>('login')
const loading = ref(false)

const loginForm = reactive({ username: '', password: '' })
const regForm = reactive({
  registerType: 'personal' as RegisterType,
  teamName: '',
  inviteCode: '',
  username: '',
  realName: '',
  password: '',
  email: ''
})

function onToggleTheme() {
  darkMode.value = toggleTheme()
}

function validateLogin(): boolean {
  if (!loginForm.username || !loginForm.password) {
    ElMessage.warning('请输入用户名和密码')
    return false
  }
  return true
}

function validateRegister(): boolean {
  if (!regForm.username || !regForm.realName || !regForm.password) {
    ElMessage.warning('用户名、真实姓名和密码为必填')
    return false
  }
  if (!/^[a-zA-Z0-9_]{4,20}$/.test(regForm.username)) {
    ElMessage.warning('用户名需为 4 到 20 位字母、数字或下划线')
    return false
  }
  if (!/^(?=.*[A-Za-z])(?=.*\d)[\S]{8,20}$/.test(regForm.password)) {
    ElMessage.warning('密码需为 8 到 20 位且同时包含字母和数字')
    return false
  }
  if (regForm.registerType === 'create-team' && !regForm.teamName) {
    ElMessage.warning('请输入团队名称')
    return false
  }
  if (regForm.registerType === 'join-team' && !regForm.inviteCode) {
    ElMessage.warning('请输入邀请码')
    return false
  }
  if (regForm.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(regForm.email)) {
    ElMessage.warning('邮箱格式不正确')
    return false
  }
  return true
}

async function doLogin() {
  if (!validateLogin()) return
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
  if (!validateRegister()) return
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
  background: var(--q-bg);
}

.hero {
  flex: 0 0 46%;
  padding: 48px 64px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  background: #000000;
  color: #f5f5f7;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
}

.mark {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: var(--q-accent);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.mark svg {
  width: 16px;
  height: 16px;
  display: block;
}

.brand-name {
  font-family: var(--q-font-display);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: -0.015em;
}

.hero-eyebrow {
  margin: 0 0 14px;
  color: #2997ff;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.12em;
}

.hero h1 {
  margin: 0 0 18px;
  font-family: var(--q-font-display);
  font-size: 56px;
  font-weight: 600;
  line-height: 1.06;
  letter-spacing: -0.015em;
}

.hero-copy {
  margin: 0;
  max-width: 36ch;
  font-size: 17px;
  line-height: 1.5;
  color: rgba(245, 245, 247, 0.72);
}

.hero-points {
  list-style: none;
  margin: 30px 0 0;
  padding: 0;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 24px;
  max-width: 340px;
}

.hero-points li {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 13.5px;
  color: rgba(245, 245, 247, 0.86);
}

.hero-points svg {
  width: 16px;
  height: 16px;
  flex: 0 0 16px;
}

.hero-foot {
  font-size: 12px;
  color: rgba(245, 245, 247, 0.48);
}

.panel {
  flex: 1 1 54%;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;
  background: var(--q-bg);
}

.theme-btn {
  position: absolute;
  top: 24px;
  right: 32px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 12px;
  border: 1px solid var(--q-border);
  border-radius: var(--q-radius-pill);
  background: transparent;
  color: var(--q-fg-2);
  font-family: var(--q-font-body);
  font-size: 12px;
  cursor: pointer;
  transition: background-color var(--q-motion-fast) var(--q-ease);
}

.theme-btn:hover {
  background: var(--q-surface);
}

.theme-btn:focus-visible {
  outline: none;
  box-shadow: var(--q-focus-ring);
}

.theme-btn svg {
  width: 14px;
  height: 14px;
}

.form-wrap {
  width: 100%;
  max-width: 380px;
}

.form-wrap h2 {
  margin: 0 0 24px;
  font-family: var(--q-font-display);
  font-size: 32px;
  font-weight: 600;
  line-height: 1.15;
  letter-spacing: -0.015em;
  color: var(--q-fg);
}

.tabs {
  display: flex;
  gap: 26px;
  border-bottom: 1px solid var(--q-border-soft);
  margin-bottom: 26px;
}

.tab {
  position: relative;
  border: none;
  background: none;
  padding: 0 0 11px;
  font-family: var(--q-font-body);
  font-size: 14px;
  color: var(--q-muted);
  cursor: pointer;
  transition: color var(--q-motion-fast) var(--q-ease);
}

.tab:hover {
  color: var(--q-fg);
}

.tab.is-active {
  color: var(--q-fg);
  font-weight: 600;
}

.tab.is-active::after {
  content: "";
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  background: var(--q-fg);
}

.tab:focus-visible {
  outline: none;
  box-shadow: var(--q-focus-ring);
  border-radius: 6px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 14px;
}

.field label,
.field-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--q-fg-2);
  letter-spacing: -0.01em;
}

.field input {
  width: 100%;
  height: 44px;
  padding: 0 14px;
  border: 1px solid var(--q-border);
  border-radius: var(--q-radius-sm);
  background: var(--q-bg);
  color: var(--q-fg);
  font-family: var(--q-font-body);
  font-size: 15px;
  outline: none;
  transition: border-color var(--q-motion-fast) var(--q-ease), box-shadow var(--q-motion-fast) var(--q-ease);
}

.field input::placeholder {
  color: var(--q-meta);
}

.field input:hover {
  border-color: var(--q-meta);
}

.field input:focus {
  border-color: var(--q-accent);
  box-shadow: var(--q-focus-ring);
}

.segmented {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 3px;
  padding: 3px;
  background: var(--q-surface);
  border-radius: 10px;
}

.seg {
  height: 34px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--q-muted);
  font-family: var(--q-font-body);
  font-size: 12.5px;
  cursor: pointer;
  transition: background-color var(--q-motion-fast) var(--q-ease), color var(--q-motion-fast) var(--q-ease);
}

.seg:hover {
  color: var(--q-fg);
}

.seg.is-active {
  background: var(--q-bg);
  color: var(--q-fg);
  font-weight: 600;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
}

.seg:focus-visible {
  outline: none;
  box-shadow: var(--q-focus-ring);
}

.btn-primary {
  width: 100%;
  height: 44px;
  margin-top: 6px;
  border: none;
  border-radius: var(--q-radius-pill);
  background: var(--q-accent);
  color: #ffffff;
  font-family: var(--q-font-body);
  font-size: 15px;
  font-weight: 500;
  cursor: pointer;
  transition: background-color var(--q-motion-fast) var(--q-ease), transform var(--q-motion-fast) var(--q-ease);
}

.btn-primary:hover {
  background: var(--q-accent-hover);
}

.btn-primary:active {
  background: var(--q-accent-active);
  transform: scale(0.985);
}

.btn-primary:disabled {
  opacity: 0.6;
  cursor: default;
}

.btn-primary:focus-visible {
  outline: none;
  box-shadow: var(--q-focus-ring);
}

.switch-line {
  margin: 18px 0 0;
  text-align: center;
  font-size: 13px;
  color: var(--q-muted);
}

.link {
  border: none;
  background: none;
  padding: 0;
  margin-left: 4px;
  font-family: var(--q-font-body);
  font-size: 13px;
  color: var(--q-link);
  cursor: pointer;
}

.link:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.link:focus-visible {
  outline: none;
  box-shadow: var(--q-focus-ring);
  border-radius: 4px;
}

html.dark .hero {
  background: var(--q-surface);
}

@media (max-width: 960px) {
  .hero {
    display: none;
  }

  .panel {
    padding: 72px 24px 32px;
  }
}
</style>
