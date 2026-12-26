import { get, post, put, del } from '../request'
import type { PageResult } from '../request'

export interface UserVO {
  id: string
  teamId: string
  username: string
  realName: string
  email?: string
  phone?: string
  role: 'admin' | 'teacher'
  status: 'pending' | 'active' | 'disabled'
  lastLoginAt?: string
  createdAt?: string
}

export interface TeamVO {
  id: string
  name: string
  code: string
  type: 'personal' | 'team'
  ownerId?: string
  status: string
  createdAt?: string
}

export interface LoginResult {
  token: string
  user: UserVO
  team: TeamVO
}

export interface MeInfo {
  user: UserVO
  team: TeamVO
}

export type RegisterType = 'personal' | 'create-team' | 'join-team'

export interface RegisterParams {
  registerType: RegisterType
  username: string
  password: string
  realName: string
  email?: string
  phone?: string
  teamName?: string
  inviteCode?: string
}

// ---------------- 认证 ----------------

export function register(data: RegisterParams): Promise<LoginResult> {
  return post<LoginResult>('/auth/register', data)
}

export function login(username: string, password: string): Promise<LoginResult> {
  return post<LoginResult>('/auth/login', { username, password })
}

export function getMe(): Promise<MeInfo> {
  return get<MeInfo>('/auth/me')
}

export function updateProfile(data: { realName: string; email?: string; phone?: string }): Promise<void> {
  return put<void>('/auth/profile', data)
}

export function changePassword(oldPassword: string, newPassword: string): Promise<void> {
  return put<void>('/auth/password', { oldPassword, newPassword })
}

// ---------------- 团队管理（管理员） ----------------

export function getTeam(): Promise<TeamVO> {
  return get<TeamVO>('/admin/team')
}

export function updateTeam(name: string): Promise<void> {
  return put<void>('/admin/team', { name })
}

export function resetInviteCode(): Promise<TeamVO> {
  return put<TeamVO>('/admin/team/invite-code')
}

export function listUsers(params: {
  keyword?: string
  status?: string
  page: number
  size: number
}): Promise<PageResult<UserVO>> {
  return get<PageResult<UserVO>>('/admin/users', params)
}

export function createUser(data: {
  username: string
  password: string
  realName: string
  email?: string
  phone?: string
}): Promise<UserVO> {
  return post<UserVO>('/admin/users', data)
}

export function updateUser(
  id: string,
  data: { realName: string; email?: string; phone?: string }
): Promise<void> {
  return put<void>(`/admin/users/${id}`, data)
}

export function updateUserStatus(id: string, status: 'active' | 'disabled'): Promise<void> {
  return put<void>(`/admin/users/${id}/status`, { status })
}

export function removeUser(id: string): Promise<void> {
  return del<void>(`/admin/users/${id}`)
}
