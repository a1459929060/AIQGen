import { get } from '../request'

export interface HealthInfo {
  status: string
  service: string
  version: string
  time: string
}

/** 健康检查 */
export function getHealth(): Promise<HealthInfo> {
  return get<HealthInfo>('/health')
}
