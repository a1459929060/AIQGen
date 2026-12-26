import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'Home',
    component: () => import('@/views/home/index.vue'),
    meta: { title: '首页' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫：P1 接入登录后在此做登录态与角色校验
router.beforeEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} - AIQGen` : 'AIQGen'
  return true
})

export default router
