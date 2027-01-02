<template>
  <div class="app-shell">
    <aside class="sidebar">
      <div class="side-head">
        <span class="mark" aria-hidden="true">
          <svg viewBox="0 0 28 28"><path d="M6.6 21 13 7h2l6.4 14h-2.6l-1.5-3.5H10.7L9.2 21H6.6zm4.7-5.7h3.4L13 11.2l-1.7 4.1z" fill="#fff" /></svg>
        </span>
        <span class="brand-name">AIQGen</span>
      </div>

      <nav class="side-nav">
        <router-link class="nav-item" :class="{ 'is-active': isActive('/') }" to="/">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path :d="iconPaths.home" /></svg>
          工作台
        </router-link>

        <template v-for="group in groups" :key="group.label">
          <p class="nav-label">{{ group.label }}</p>
          <router-link
            v-for="item in group.items"
            :key="item.path"
            class="nav-item"
            :class="{ 'is-active': isActive(item.path) }"
            :to="item.path"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path :d="iconPaths[item.icon]" /></svg>
            {{ item.title }}
          </router-link>
        </template>
      </nav>

      <div class="side-foot">
        <div class="space-card">
          <p class="space-name">{{ teamInfo?.name || '—' }}</p>
          <span class="tag">{{ teamInfo ? (teamInfo.type === 'team' ? '团队空间' : '个人空间') : '—' }}</span>
        </div>
      </div>
    </aside>

    <div class="app-main">
      <header class="topbar">
        <div class="crumb">{{ crumb }}</div>
        <div class="topbar-right">
          <button class="theme-btn" type="button" @click="onToggleTheme">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="4" /><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" /></svg>
            <span>{{ darkMode ? '浅色' : '深色' }}</span>
          </button>

          <el-dropdown trigger="click" @command="onCommand">
            <span class="user">
              <span class="avatar">{{ avatarText }}</span>
              <span class="user-name">{{ displayName }}</span>
              <span class="user-role">{{ roleLabel }}</span>
              <svg class="chevron" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9l6 6 6-6" /></svg>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { isDarkTheme, toggleTheme } from '@/utils/theme'

interface MenuItem {
  title: string
  path: string
  icon: string
}

interface MenuGroup {
  label: string
  items: MenuItem[]
}

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const darkMode = ref(isDarkTheme())
const isAdmin = computed(() => userStore.userInfo?.role === 'admin')
const teamInfo = computed(() => userStore.teamInfo)
const displayName = computed(() => userStore.userInfo?.realName || userStore.userInfo?.username || '未登录')
const avatarText = computed(() => (userStore.userInfo?.realName || userStore.userInfo?.username || '人').slice(0, 1))
const roleLabel = computed(() => (userStore.userInfo?.role === 'admin' ? '管理员' : '教师'))
const crumb = computed(() => (route.meta.title as string) || '')

const iconPaths: Record<string, string> = {
  home: 'M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z',
  book: 'M4 5a2 2 0 0 1 2-2h6v18H6a2 2 0 0 1-2-2zM12 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-6',
  spark: 'M12 3l2.2 5.8L20 11l-5.8 2.2L12 19l-2.2-5.8L4 11l5.8-2.2z',
  clock: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2',
  layers: 'M12 3l9 5-9 5-9-5zM3 13l9 5 9-5',
  file: 'M6 3h7l5 5v13H6zM13 3v5h5',
  chart: 'M5 20v-8M11 20V6M17 20v-5M3 20h18',
  users: 'M16 20v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 10a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM22 20v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75',
  folder: 'M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z',
  check: 'M9 11l3 3L22 4M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11',
  doc: 'M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M8 13h8M8 17h8',
  sliders: 'M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6',
  list: 'M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01'
}

const groups = computed<MenuGroup[]>(() => {
  const list: MenuGroup[] = [
    {
      label: '教学',
      items: [
        { title: '知识点浏览', path: '/teacher/subjects', icon: 'book' },
        { title: 'AI 出题', path: '/teacher/generate', icon: 'spark' },
        { title: '生成记录', path: '/teacher/records', icon: 'clock' }
      ]
    },
    {
      label: '资源',
      items: [
        { title: '题库管理', path: '/teacher/questions', icon: 'layers' },
        { title: '试卷管理', path: '/teacher/papers', icon: 'file' },
        { title: '统计看板', path: '/teacher/stats', icon: 'chart' }
      ]
    }
  ]
  if (isAdmin.value) {
    list.push({
      label: '管理',
      items: [
        { title: '团队管理', path: '/admin/team', icon: 'users' },
        { title: '分类管理', path: '/admin/subjects', icon: 'folder' },
        { title: '试题审核', path: '/admin/review', icon: 'check' },
        { title: '提示词模板', path: '/admin/templates', icon: 'doc' },
        { title: '模型配置', path: '/admin/llm', icon: 'sliders' },
        { title: '调用日志', path: '/admin/logs', icon: 'list' },
        { title: '管理统计', path: '/admin/stats', icon: 'chart' }
      ]
    })
  }
  return list
})

function isActive(path: string): boolean {
  if (path === '/') return route.path === '/'
  return route.path === path || route.path.startsWith(path + '/')
}

function onToggleTheme() {
  darkMode.value = toggleTheme()
}

function onCommand(command: string) {
  if (command === 'logout') {
    userStore.logout()
    router.push('/login')
  } else if (command === 'profile') {
    router.push('/profile')
  }
}
</script>

<style scoped lang="scss">
.app-shell {
  display: flex;
  min-height: 100vh;
  background: var(--q-surface);
}

.sidebar {
  flex: 0 0 var(--q-sidebar-w);
  width: var(--q-sidebar-w);
  height: 100vh;
  position: sticky;
  top: 0;
  display: flex;
  flex-direction: column;
  padding: 14px 12px;
  background: var(--q-bg);
  border-right: 1px solid var(--q-border-soft);
}

.side-head {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 40px;
  padding: 0 8px;
  margin-bottom: 6px;
}

.mark {
  width: 26px;
  height: 26px;
  border-radius: 7px;
  background: var(--q-accent);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.mark svg {
  width: 15px;
  height: 15px;
  display: block;
}

.brand-name {
  font-family: var(--q-font-display);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: -0.015em;
  color: var(--q-fg);
}

.side-nav {
  display: flex;
  flex-direction: column;
  gap: 2px;
  overflow-y: auto;
}

.nav-label {
  margin: 14px 0 4px;
  padding: 0 10px;
  font-size: 11px;
  font-weight: 500;
  color: var(--q-meta);
  letter-spacing: 0.04em;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 38px;
  padding: 0 10px;
  border-radius: 8px;
  font-size: 13.5px;
  color: var(--q-fg-2);
  transition: background-color var(--q-motion-fast) var(--q-ease), color var(--q-motion-fast) var(--q-ease);
}

.nav-item svg {
  width: 16px;
  height: 16px;
  flex: 0 0 16px;
  color: var(--q-meta);
  transition: color var(--q-motion-fast) var(--q-ease);
}

.nav-item:hover {
  background: var(--q-surface);
  color: var(--q-fg);
}

.nav-item:hover svg {
  color: var(--q-fg-2);
}

.nav-item.is-active {
  background: var(--q-surface);
  color: var(--q-fg);
  font-weight: 600;
}

.nav-item.is-active svg {
  color: var(--q-accent);
}

.side-foot {
  margin-top: auto;
  padding: 12px 8px 4px;
  border-top: 1px solid var(--q-border-soft);
}

.space-card {
  display: flex;
  align-items: center;
  gap: 8px;
}

.space-name {
  margin: 0;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--q-fg);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.tag {
  display: inline-flex;
  align-items: center;
  flex: 0 0 auto;
  padding: 1px 8px;
  border-radius: var(--q-radius-pill);
  background: var(--q-surface);
  color: var(--q-muted);
  font-size: 11px;
}

.app-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background: var(--q-surface);
}

.topbar {
  height: var(--q-topbar-h);
  flex: 0 0 var(--q-topbar-h);
  position: sticky;
  top: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 28px;
  background: color-mix(in oklab, var(--q-bg), transparent 22%);
  -webkit-backdrop-filter: saturate(180%) blur(20px);
  backdrop-filter: saturate(180%) blur(20px);
  border-bottom: 1px solid var(--q-border-soft);
}

.crumb {
  font-size: 13px;
  color: var(--q-muted);
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.theme-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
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
  width: 13px;
  height: 13px;
}

.user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--q-surface);
  border: 1px solid var(--q-border-soft);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 600;
  color: var(--q-fg);
}

.user-name {
  font-size: 13px;
  font-weight: 500;
  color: var(--q-fg);
}

.user-role {
  font-size: 11px;
  color: var(--q-muted);
}

.chevron {
  width: 13px;
  height: 13px;
  color: var(--q-meta);
}

.content {
  flex: 1;
  min-width: 0;
  padding: 24px 28px 28px;
}

@media (max-width: 1100px) {
  .content {
    padding: 20px;
  }

  .topbar {
    padding: 0 20px;
  }
}
</style>
