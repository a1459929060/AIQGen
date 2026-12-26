import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getMe } from '@/api/modules/auth'
import type { UserVO, TeamVO, LoginResult } from '@/api/modules/auth'

/**
 * 用户状态：token + 用户信息 + 空间信息
 */
export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem('aiqgen_token') || '')
  const userInfo = ref<UserVO | null>(null)
  const teamInfo = ref<TeamVO | null>(null)

  /** 登录/注册成功后写入 */
  function applyLogin(result: LoginResult) {
    token.value = result.token
    localStorage.setItem('aiqgen_token', result.token)
    userInfo.value = result.user
    teamInfo.value = result.team
  }

  /** 刷新页面后拉取当前用户信息 */
  async function fetchMe() {
    const me = await getMe()
    userInfo.value = me.user
    teamInfo.value = me.team
  }

  function logout() {
    token.value = ''
    localStorage.removeItem('aiqgen_token')
    userInfo.value = null
    teamInfo.value = null
  }

  return { token, userInfo, teamInfo, applyLogin, fetchMe, logout }
})
