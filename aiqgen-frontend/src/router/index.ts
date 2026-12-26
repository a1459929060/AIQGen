import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/store/user'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/BasicLayout.vue'),
    children: [
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/home/index.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'teacher/subjects',
        name: 'TeacherSubjects',
        component: () => import('@/views/teacher/subjects/index.vue'),
        meta: { title: '知识点浏览' }
      },
      {
        path: 'teacher/generate',
        name: 'TeacherGenerate',
        component: () => import('@/views/teacher/generate/index.vue'),
        meta: { title: 'AI 出题' }
      },
      {
        path: 'teacher/records',
        name: 'TeacherRecords',
        component: () => import('@/views/teacher/records/index.vue'),
        meta: { title: '生成记录' }
      },
      {
        path: 'teacher/questions',
        name: 'TeacherQuestions',
        component: () => import('@/views/teacher/questions/index.vue'),
        meta: { title: '题库管理' }
      },
      {
        path: 'teacher/papers',
        name: 'TeacherPapers',
        component: () => import('@/views/teacher/papers/index.vue'),
        meta: { title: '试卷管理' }
      },
      {
        path: 'teacher/stats',
        name: 'TeacherStats',
        component: () => import('@/views/teacher/stats/index.vue'),
        meta: { title: '统计看板' }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/profile/index.vue'),
        meta: { title: '个人中心' }
      },
      {
        path: 'admin/team',
        name: 'AdminTeam',
        component: () => import('@/views/admin/team/index.vue'),
        meta: { title: '团队管理', adminOnly: true }
      },
      {
        path: 'admin/subjects',
        name: 'AdminSubjects',
        component: () => import('@/views/admin/subjects/index.vue'),
        meta: { title: '分类管理', adminOnly: true }
      },
      {
        path: 'admin/llm',
        name: 'AdminLlm',
        component: () => import('@/views/admin/llm/index.vue'),
        meta: { title: '模型配置', adminOnly: true }
      },
      {
        path: 'admin/templates',
        name: 'AdminTemplates',
        component: () => import('@/views/admin/templates/index.vue'),
        meta: { title: '提示词模板', adminOnly: true }
      },
      {
        path: 'admin/review',
        name: 'AdminReview',
        component: () => import('@/views/admin/review/index.vue'),
        meta: { title: '试题审核', adminOnly: true }
      },
      {
        path: 'admin/stats',
        name: 'AdminStats',
        component: () => import('@/views/admin/stats/index.vue'),
        meta: { title: '管理统计', adminOnly: true }
      },
      {
        path: 'admin/logs',
        name: 'AdminLogs',
        component: () => import('@/views/admin/logs/index.vue'),
        meta: { title: '调用日志', adminOnly: true }
      }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫：登录态 + 角色控制（权威校验在后端，这里只是体验）
router.beforeEach(async (to) => {
  const userStore = useUserStore()
  document.title = to.meta.title ? `${to.meta.title} - AIQGen` : 'AIQGen'

  if (to.meta.public) {
    if (userStore.token && to.path === '/login') {
      return { path: '/' }
    }
    return true
  }
  if (!userStore.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (!userStore.userInfo) {
    try {
      await userStore.fetchMe()
    } catch {
      return false
    }
  }
  if (to.meta.adminOnly && userStore.userInfo?.role !== 'admin') {
    return { path: '/' }
  }
  return true
})

export default router
