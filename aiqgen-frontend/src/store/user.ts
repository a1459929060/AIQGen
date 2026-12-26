import { defineStore } from 'pinia'
import { ref } from 'vue'

export interface UserInfo {
  id: string
  username: string
  realName: string
  role: 'admin' | 'teacher'
  teamId: string
  teamType: 'personal' | 'team'
  teamName: string
}

/**
 * 用户信息（P1 登录后填充）
 */
export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem('aiqgen_token') || '')
  const userInfo = ref<UserInfo | null>(null)

  function setToken(value: string) {
    token.value = value
    localStorage.setItem('aiqgen_token', value)
  }

  function clearToken() {
    token.value = ''
    localStorage.removeItem('aiqgen_token')
    userInfo.value = null
  }

  return { token, userInfo, setToken, clearToken }
})
