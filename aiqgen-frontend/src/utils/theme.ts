/**
 * 深浅色主题：html.dark 上切换，记忆在 localStorage（aiqgen_theme）
 * 默认浅色，与前端改造设计稿一致。
 */
const THEME_KEY = 'aiqgen_theme'

export function initTheme(): void {
  let saved = ''
  try {
    saved = localStorage.getItem(THEME_KEY) || ''
  } catch {
    saved = ''
  }
  document.documentElement.classList.toggle('dark', saved === 'dark')
}

export function isDarkTheme(): boolean {
  return document.documentElement.classList.contains('dark')
}

export function toggleTheme(): boolean {
  const next = !isDarkTheme()
  document.documentElement.classList.toggle('dark', next)
  try {
    localStorage.setItem(THEME_KEY, next ? 'dark' : 'light')
  } catch {
    /* 存储不可用时仅本次生效 */
  }
  return next
}
