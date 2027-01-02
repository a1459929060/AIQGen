<template>
  <div v-loading="loading" class="page home">
    <div class="page-head">
      <div>
        <h1>工作台</h1>
        <p class="page-meta">{{ todayText }}，{{ spaceText }}</p>
      </div>
      <router-link class="btn-primary" to="/teacher/generate">开始出题</router-link>
    </div>

    <div class="bento">
      <!-- 主卡片 -->
      <section class="card dark-card row1 span-7">
        <div>
          <p class="eyebrow">AI 出题</p>
          <h2>今天想生成什么题目？</h2>
          <p class="dark-copy">选好知识点，让 AI 先出一版，你逐题把关。</p>
        </div>
        <div class="dark-actions">
          <router-link class="btn btn-white" to="/teacher/generate">开始出题</router-link>
          <router-link class="btn btn-ghost" to="/teacher/subjects">知识点浏览</router-link>
        </div>
        <div class="dark-stats">
          <div><span class="dark-num">{{ stats.genTotal }}</span><span class="dark-label">生成次数</span></div>
          <div><span class="dark-num">{{ stats.genSuccessRate }}%</span><span class="dark-label">成功率</span></div>
          <div><span class="dark-num">{{ stats.genAvgDurationMs }}ms</span><span class="dark-label">平均耗时</span></div>
        </div>
      </section>

      <!-- 题目概览 -->
      <section class="kpi-grid row1 span-5">
        <router-link class="card kpi" :to="{ path: '/teacher/questions', query: { scope: 'mine' } }">
          <span class="kpi-label"><span class="dot dot-neutral"></span>题目总数</span>
          <span class="kpi-value">{{ stats.questionTotal }}</span>
          <span class="kpi-sub">已上架 {{ stats.questionOnShelf }}</span>
        </router-link>
        <router-link class="card kpi" :to="{ path: '/teacher/questions', query: { scope: 'mine', status: 'approved' } }">
          <span class="kpi-label"><span class="dot dot-success"></span>已通过</span>
          <span class="kpi-value">{{ stats.questionApproved }}</span>
          <span class="kpi-sub">正式题库可用</span>
        </router-link>
        <router-link class="card kpi" :to="{ path: '/teacher/questions', query: { scope: 'mine', status: 'pending' } }">
          <span class="kpi-label"><span class="dot dot-warn"></span>待审核</span>
          <span class="kpi-value">{{ stats.questionPending }}</span>
          <span class="kpi-sub">等待管理员处理</span>
        </router-link>
        <router-link class="card kpi" :to="{ path: '/teacher/questions', query: { scope: 'mine', status: 'rejected' } }">
          <span class="kpi-label"><span class="dot dot-danger"></span>已驳回</span>
          <span class="kpi-value">{{ stats.questionRejected }}</span>
          <span class="kpi-sub">修改后可重新提交</span>
        </router-link>
      </section>

      <!-- 近 7 天趋势 -->
      <section class="card row2 span-5">
        <div class="card-head">
          <h3>近 7 天生成次数<span class="chart-total">共 {{ chartTotal }} 次</span></h3>
        </div>
        <div v-if="recentDays.length" class="chart">
          <div v-for="day in recentDays" :key="day.date" class="bar-col" :title="`${day.date} 生成 ${day.count} 次`">
            <div class="bar" :class="{ 'is-zero': day.count <= 0 }" :style="{ height: barHeight(day.count) }"></div>
            <span class="bar-label">{{ day.date }}</span>
          </div>
        </div>
        <div v-else class="empty-box">暂无生成数据</div>
      </section>

      <!-- 最近生成 -->
      <section class="card row2 span-4">
        <div class="card-head">
          <h3>最近生成</h3>
          <router-link class="text-link" to="/teacher/records">查看全部</router-link>
        </div>
        <ul v-if="recentRecords.length" class="records">
          <li v-for="r in recentRecords" :key="r.id" class="record" @click="openRecord(r.id)">
            <span class="record-id">{{ r.id }}</span>
            <span class="record-main">
              <span class="record-title">{{ businessLabel(r.businessType) }}，成功 {{ r.successCount }} / {{ r.questionCount }}</span>
              <span class="record-meta">{{ r.model || '—' }}，{{ r.createdAt || '—' }}</span>
            </span>
            <span class="record-right">
              <span class="record-duration">{{ r.durationMs ?? 0 }}ms</span>
              <span class="status" :class="statusClass(r.status)">{{ recordStatusLabel(r.status) }}</span>
            </span>
          </li>
        </ul>
        <div v-else class="empty-box">暂无生成记录</div>
      </section>

      <!-- 快捷入口 -->
      <section class="card row2 span-3">
        <div class="card-head"><h3>快捷入口</h3></div>
        <ul class="quick">
          <li><router-link to="/teacher/generate">AI 出题<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6" /></svg></router-link></li>
          <li><router-link to="/teacher/papers">试卷组卷<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6" /></svg></router-link></li>
          <li><router-link to="/teacher/questions">题库检索<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6" /></svg></router-link></li>
          <li><router-link to="/teacher/subjects">知识点浏览<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6" /></svg></router-link></li>
        </ul>
      </section>

      <!-- 最近试卷 -->
      <section class="card row3 span-4">
        <div class="card-head">
          <h3>最近试卷</h3>
          <router-link class="text-link" to="/teacher/papers">查看全部</router-link>
        </div>
        <div v-if="recentPapers.length">
          <div v-for="p in recentPapers" :key="p.id" class="mini-row" @click="openPaper(p.id)">
            <span class="mini-name">{{ p.title }}</span>
            <span class="mini-meta">{{ p.questionCount }} 题 {{ p.totalScore }} 分</span>
          </div>
        </div>
        <div v-else class="empty-box">暂无试卷</div>
      </section>

      <!-- 题目状态 -->
      <section class="card row3 span-4">
        <div class="card-head">
          <h3>题目状态</h3>
          <router-link class="text-link" :to="{ path: '/teacher/questions', query: { scope: 'mine', status: 'pending' } }">去处理</router-link>
        </div>
        <router-link class="mini-row" :to="{ path: '/teacher/questions', query: { scope: 'mine', status: 'pending' } }">
          <span class="mini-name">待审核</span>
          <span class="status status-warn">{{ stats.questionPending }} 条</span>
        </router-link>
        <router-link class="mini-row" :to="{ path: '/teacher/questions', query: { scope: 'mine', status: 'rejected' } }">
          <span class="mini-name">已驳回</span>
          <span class="status status-danger">{{ stats.questionRejected }} 条</span>
        </router-link>
      </section>

      <!-- 当前空间 -->
      <section class="card row3 span-4">
        <div class="card-head"><h3>当前空间</h3></div>
        <ul class="space-list">
          <li><span>空间名称</span><span>{{ userStore.teamInfo?.name || '—' }}</span></li>
          <li><span>空间类型</span><span>{{ userStore.teamInfo?.type === 'team' ? '团队空间' : '个人空间' }}</span></li>
          <li><span>我的角色</span><span>{{ userStore.userInfo?.role === 'admin' ? '管理员' : '教师' }}</span></li>
        </ul>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getStatsOverview } from '@/api/modules/stats'
import type { StatsOverviewVO } from '@/api/modules/stats'
import { listRecords } from '@/api/modules/generate'
import type { RecordVO } from '@/api/modules/generate'
import { listPapers } from '@/api/modules/paper'
import type { PaperVO } from '@/api/modules/paper'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const router = useRouter()
const loading = ref(false)

const stats = ref<StatsOverviewVO>({
  questionTotal: 0,
  questionApproved: 0,
  questionPending: 0,
  questionRejected: 0,
  questionOnShelf: 0,
  paperTotal: 0,
  paperDraft: 0,
  paperPublished: 0,
  genTotal: 0,
  genSuccess: 0,
  genPartial: 0,
  genFail: 0,
  genTotalQuestions: 0,
  genToday: 0,
  genSuccessRate: 0,
  genAvgDurationMs: 0,
  recentDays: []
})

const recentRecords = ref<RecordVO[]>([])
const recentPapers = ref<PaperVO[]>([])

const todayText = computed(() => {
  const d = new Date()
  return `${d.getFullYear()} 年 ${d.getMonth() + 1} 月 ${d.getDate()} 日`
})
const spaceText = computed(() => {
  const t = userStore.teamInfo
  return t ? `${t.type === 'team' ? '团队空间' : '个人空间'} ${t.name}` : ''
})

const recentDays = computed(() => stats.value.recentDays || [])
const chartMax = computed(() => Math.max(1, ...recentDays.value.map((d) => d.count)))
const chartTotal = computed(() => recentDays.value.reduce((sum, d) => sum + d.count, 0))

function barHeight(value: number): string {
  if (value <= 0) return '2%'
  return `${Math.max(10, Math.round((value / chartMax.value) * 100))}%`
}

function businessLabel(t: string): string {
  return ({ generate: '批量生成', regenerate: '单题重生成', variant: '变式出题' } as Record<string, string>)[t] || t
}

function recordStatusLabel(s: string): string {
  return ({ success: '成功', partial: '部分成功', fail: '失败' } as Record<string, string>)[s] || s
}

function statusClass(s: string): string {
  if (s === 'success') return 'status-success'
  if (s === 'partial') return 'status-warn'
  return 'status-danger'
}

function openRecord(id: string) {
  router.push({ path: '/teacher/records', query: { open: id } })
}

function openPaper(id: string) {
  router.push({ path: '/teacher/papers', query: { open: id } })
}

async function loadAll() {
  loading.value = true
  try {
    const [s, r, p] = await Promise.allSettled([
      getStatsOverview(),
      listRecords(1, 4),
      listPapers({ page: 1, size: 3 })
    ])
    if (s.status === 'fulfilled') stats.value = s.value
    if (r.status === 'fulfilled') recentRecords.value = r.value.list
    if (p.status === 'fulfilled') recentPapers.value = p.value.list
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped lang="scss">
.btn-primary {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 36px;
  padding: 0 18px;
  border-radius: var(--q-radius-pill);
  background: var(--q-accent);
  color: #ffffff;
  font-size: 13.5px;
  font-weight: 500;
  transition: background-color var(--q-motion-fast) var(--q-ease);
}

.btn-primary:hover {
  background: var(--q-accent-hover);
}

.bento {
  display: grid;
  grid-template-columns: repeat(12, 1fr);
  gap: 16px;
}

.row1 {
  height: 240px;
}

.row2 {
  height: 292px;
}

.row3 {
  height: 140px;
}

.span-7 {
  grid-column: span 7;
}

.span-5 {
  grid-column: span 5;
}

.span-4 {
  grid-column: span 4;
}

.span-3 {
  grid-column: span 3;
}

.card {
  background: var(--q-bg);
  border: 1px solid var(--q-border-soft);
  border-radius: var(--q-radius-lg);
  padding: 20px;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.dark-card {
  background: #000000;
  border-color: #000000;
  color: #f5f5f7;
  padding: 24px;
  justify-content: space-between;
}

html.dark .dark-card {
  background: #272729;
  border-color: #3a3a3c;
}

.eyebrow {
  margin: 0;
  color: #2997ff;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.12em;
}

.dark-card h2 {
  margin: 8px 0 6px;
  font-family: var(--q-font-display);
  font-size: 26px;
  font-weight: 600;
  line-height: 1.12;
  letter-spacing: -0.012em;
}

.dark-copy {
  margin: 0;
  max-width: 40ch;
  font-size: 13.5px;
  color: rgba(245, 245, 247, 0.66);
}

.dark-actions {
  display: flex;
  align-items: center;
  gap: 18px;
  margin: 10px 0 12px;
}

.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 36px;
  padding: 0 16px;
  border-radius: var(--q-radius-pill);
  font-size: 13.5px;
  font-weight: 500;
  transition: background-color var(--q-motion-fast) var(--q-ease);
}

.btn-white {
  background: #f5f5f7;
  color: #1d1d1f;
}

.btn-white:hover {
  background: #ffffff;
}

.btn-ghost {
  height: auto;
  padding: 0;
  color: #2997ff;
}

.btn-ghost:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.dark-stats {
  display: flex;
  gap: 40px;
  border-top: 1px solid rgba(245, 245, 247, 0.16);
  padding-top: 12px;
}

.dark-num {
  display: block;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: -0.01em;
  font-variant-numeric: tabular-nums;
}

.dark-label {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: rgba(245, 245, 247, 0.56);
}

.kpi-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  grid-template-rows: 1fr 1fr;
  gap: 16px;
  height: 240px;
}

.kpi {
  justify-content: center;
  padding: 16px 20px;
  cursor: pointer;
  transition: box-shadow var(--q-motion-base) var(--q-ease), border-color var(--q-motion-fast) var(--q-ease);
}

.kpi:hover {
  box-shadow: var(--q-shadow);
  border-color: var(--q-border);
}

.kpi:focus-visible {
  outline: none;
  box-shadow: var(--q-focus-ring);
}

.kpi-label {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--q-muted);
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex: 0 0 6px;
}

.dot-neutral {
  background: var(--q-meta);
}

.dot-success {
  background: var(--q-success);
}

.dot-warn {
  background: var(--q-warn);
}

.dot-danger {
  background: var(--q-danger);
}

.kpi-value {
  margin: 6px 0 1px;
  font-family: var(--q-font-display);
  font-size: 34px;
  font-weight: 600;
  line-height: 1.05;
  letter-spacing: -0.02em;
  color: var(--q-fg);
  font-variant-numeric: tabular-nums;
}

.kpi-sub {
  font-size: 11.5px;
  color: var(--q-meta);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.card-head h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: -0.01em;
  color: var(--q-fg);
}

.chart-total {
  margin-left: 8px;
  font-size: 12px;
  font-weight: 400;
  color: var(--q-meta);
}

.chart {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  flex: 1;
  min-height: 0;
  padding-top: 6px;
}

.bar-col {
  flex: 1;
  min-width: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
  gap: 7px;
}

.bar {
  width: 100%;
  max-width: 28px;
  border-radius: 6px 6px 2px 2px;
  background: var(--q-accent);
  transition: height 300ms var(--q-ease), background-color var(--q-motion-fast) var(--q-ease);
  min-height: 2px;
}

.bar.is-zero {
  background: var(--q-border);
}

.bar-col:hover .bar:not(.is-zero) {
  background: var(--q-accent-hover);
}

.bar-label {
  font-size: 10.5px;
  color: var(--q-meta);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.records {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
}

.record {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 0;
  border-bottom: 1px solid var(--q-border-soft);
  cursor: pointer;
}

.record:last-child {
  border-bottom: none;
}

.record-id {
  flex: 0 0 30px;
  font-size: 11.5px;
  color: var(--q-meta);
  font-variant-numeric: tabular-nums;
}

.record-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.record-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--q-fg);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.record:hover .record-title {
  color: var(--q-accent);
}

.record-meta {
  margin-top: 2px;
  font-size: 11px;
  color: var(--q-meta);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.record-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 0 0 auto;
}

.record-duration {
  font-family: var(--q-font-mono);
  font-size: 11.5px;
  color: var(--q-muted);
  font-variant-numeric: tabular-nums;
}

.status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 8px;
  border-radius: var(--q-radius-pill);
  font-size: 11px;
  white-space: nowrap;
}

.status-success {
  color: var(--q-success);
  background: color-mix(in oklab, var(--q-success), transparent 90%);
}

.status-warn {
  color: color-mix(in oklab, var(--q-warn), #000000 20%);
  background: color-mix(in oklab, var(--q-warn), transparent 88%);
}

.status-danger {
  color: var(--q-danger);
  background: color-mix(in oklab, var(--q-danger), transparent 90%);
}

.text-link {
  border: none;
  background: none;
  padding: 0;
  font-family: var(--q-font-body);
  font-size: 12.5px;
  color: var(--q-link);
  cursor: pointer;
}

.text-link:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.quick {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
}

.quick a {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 9px 0;
  border-bottom: 1px solid var(--q-border-soft);
  font-size: 13.5px;
  color: var(--q-fg-2);
  transition: color var(--q-motion-fast) var(--q-ease);
}

.quick li:last-child a {
  border-bottom: none;
}

.quick a:hover {
  color: var(--q-fg);
}

.quick svg {
  width: 14px;
  height: 14px;
  color: var(--q-meta);
  transition: transform var(--q-motion-fast) var(--q-ease), color var(--q-motion-fast) var(--q-ease);
}

.quick a:hover svg {
  transform: translateX(2px);
  color: var(--q-fg);
}

.mini-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 7px 0;
  border-bottom: 1px solid var(--q-border-soft);
  font-size: 12.5px;
  cursor: pointer;
}

.mini-row:last-child {
  border-bottom: none;
}

.mini-name {
  font-weight: 500;
  color: var(--q-fg);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mini-row:hover .mini-name {
  color: var(--q-accent);
}

.mini-meta {
  color: var(--q-meta);
  font-size: 11.5px;
  flex: 0 0 auto;
}

.space-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 7px;
}

.space-list li {
  display: flex;
  justify-content: space-between;
  font-size: 12.5px;
  color: var(--q-fg);
}

.space-list span:first-child {
  color: var(--q-muted);
}

.empty-box {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12.5px;
  color: var(--q-meta);
}

@media (max-width: 1100px) {
  .bento {
    grid-template-columns: repeat(6, 1fr);
  }

  .span-7,
  .span-5,
  .span-4,
  .span-3 {
    grid-column: span 6;
  }

  .row1,
  .row2,
  .row3 {
    height: auto;
  }

  .kpi-grid {
    height: 240px;
  }
}
</style>
