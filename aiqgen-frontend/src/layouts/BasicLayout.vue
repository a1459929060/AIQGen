<template>
  <el-container class="layout">
    <el-header class="header">
      <div class="logo" @click="$router.push('/')">AIQGen</div>
      <el-menu
        mode="horizontal"
        :default-active="activePath"
        router
        class="menu"
        :ellipsis="false"
      >
        <el-menu-item index="/">首页</el-menu-item>
        <el-menu-item index="/teacher/subjects">知识点浏览</el-menu-item>
        <el-menu-item index="/teacher/generate">AI 出题</el-menu-item>
        <el-menu-item index="/teacher/records">生成记录</el-menu-item>
        <el-menu-item index="/teacher/questions">题库管理</el-menu-item>
        <el-menu-item index="/teacher/papers">试卷管理</el-menu-item>
        <el-menu-item index="/teacher/stats">统计看板</el-menu-item>
        <el-menu-item index="/profile">个人中心</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/team">团队管理</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/subjects">分类管理</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/review">试题审核</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/stats">管理统计</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/logs">调用日志</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/templates">提示词模板</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/llm">模型配置</el-menu-item>
      </el-menu>
      <div class="user">
        <el-dropdown @command="onCommand">
          <span class="name">
            {{ displayName }}
            <el-tag v-if="teamInfo" size="small" :type="teamInfo.type === 'team' ? 'warning' : 'info'">
              {{ teamInfo.type === 'team' ? '团队' : '个人' }}
            </el-tag>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">个人中心</el-dropdown-item>
              <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </el-header>
    <el-main class="main">
      <router-view />
    </el-main>
  </el-container>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const isAdmin = computed(() => userStore.userInfo?.role === 'admin')
const teamInfo = computed(() => userStore.teamInfo)
const displayName = computed(() =>
  userStore.userInfo
    ? `${userStore.userInfo.realName}（${userStore.userInfo.username}）`
    : ''
)
const activePath = computed(() => route.path)

function onCommand(cmd: string) {
  if (cmd === 'logout') {
    userStore.logout()
    router.push('/login')
  } else if (cmd === 'profile') {
    router.push('/profile')
  }
}
</script>

<style scoped lang="scss">
.layout {
  min-height: 100vh;
}

.header {
  display: flex;
  align-items: center;
  gap: 24px;
  border-bottom: 1px solid var(--el-border-color-light);
  padding: 0 24px;

  .logo {
    font-size: 20px;
    font-weight: 600;
    color: var(--el-color-primary);
    cursor: pointer;
  }

  .menu {
    flex: 1;
    border-bottom: none;
  }

  .user .name {
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    gap: 6px;
  }
}

.main {
  background: var(--el-fill-color-light);
}
</style>
