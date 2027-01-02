<template>
  <div class="page stats-page">
    <div class="page-head">
      <div>
        <h1>管理统计</h1>
        <p class="page-meta">空间用户、题库、生成与调用概览</p>
      </div>
    </div>

    <div v-loading="loading">
      <!-- 用户 -->
      <el-card class="section" shadow="never" header="团队用户">
        <div class="stat-grid">
          <div class="stat-card">
            <div class="num">{{ data.userTotal }}</div>
            <div class="label">用户总数</div>
          </div>
          <div class="stat-card">
            <div class="num ok">{{ data.userActive }}</div>
            <div class="label">已激活</div>
          </div>
          <div class="stat-card">
            <div class="num warn">{{ data.userPending }}</div>
            <div class="label">待审核</div>
          </div>
          <div class="stat-card">
            <div class="num err">{{ data.userDisabled }}</div>
            <div class="label">已禁用</div>
          </div>
        </div>
      </el-card>

      <!-- 题目 -->
      <el-card class="section" shadow="never" header="题库">
        <div class="stat-grid">
          <div class="stat-card">
            <div class="num">{{ data.questionTotal }}</div>
            <div class="label">题目总数</div>
          </div>
          <div class="stat-card">
            <div class="num ok">{{ data.questionApproved }}</div>
            <div class="label">已通过</div>
          </div>
          <div class="stat-card">
            <div class="num warn">{{ data.questionPending }}</div>
            <div class="label">待审核</div>
          </div>
          <div class="stat-card">
            <div class="num err">{{ data.questionRejected }}</div>
            <div class="label">已驳回</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.paperTotal }}</div>
            <div class="label">试卷数</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.paperPublished }}</div>
            <div class="label">已发布试卷</div>
          </div>
        </div>
      </el-card>

      <!-- 生成 + LLM -->
      <el-card class="section" shadow="never" header="AI 生成与大模型调用">
        <div class="stat-grid">
          <div class="stat-card">
            <div class="num">{{ data.genTotal }}</div>
            <div class="label">生成次数</div>
          </div>
          <div class="stat-card">
            <div class="num ok">{{ data.genSuccessRate }}%</div>
            <div class="label">生成成功率</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.genAvgDurationMs }}ms</div>
            <div class="label">平均生成耗时</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.llmTodayCalls }}</div>
            <div class="label">今日调用</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.llmTotalCalls }}</div>
            <div class="label">累计调用</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.llmTotalTokens }}</div>
            <div class="label">累计 Tokens</div>
          </div>
        </div>
      </el-card>

      <!-- 配额 -->
      <el-card class="section" shadow="never" header="调用配额">
        <div class="quota-row">
          <div class="quota-text">
            今日已用 <b>{{ data.llmQuotaUsed }}</b> / 每日配额 <b>{{ data.llmQuota || '不限' }}</b>
          </div>
          <el-progress
            :percentage="quotaPercent"
            :stroke-width="14"
            :status="quotaPercent >= 100 ? 'exception' : quotaPercent >= 80 ? 'warning' : ''"
            style="flex: 1"
          />
        </div>
      </el-card>

      <!-- 学科分布 -->
      <el-card class="section" shadow="never" header="题目学科分布">
        <SimpleBarChart :items="subjectItems" />
      </el-card>

      <!-- 调用趋势 -->
      <el-card class="section" shadow="never" header="近 7 天大模型调用次数">
        <SimpleBarChart :items="callItems" />
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import SimpleBarChart from '@/components/SimpleBarChart.vue'
import { getAdminStats } from '@/api/modules/stats'
import type { AdminStatsVO } from '@/api/modules/stats'

const loading = ref(false)
const data = ref<AdminStatsVO>({
  userTotal: 0,
  userActive: 0,
  userPending: 0,
  userDisabled: 0,
  questionTotal: 0,
  questionApproved: 0,
  questionPending: 0,
  questionRejected: 0,
  paperTotal: 0,
  paperDraft: 0,
  paperPublished: 0,
  genTotal: 0,
  genSuccess: 0,
  genSuccessRate: 0,
  genAvgDurationMs: 0,
  llmTodayCalls: 0,
  llmTotalCalls: 0,
  llmTotalTokens: 0,
  llmAvgDurationMs: 0,
  llmQuota: 0,
  llmQuotaUsed: 0,
  subjectDist: [],
  callTrend: []
})

const subjectItems = computed(() => data.value.subjectDist.map((d) => ({ label: d.name, value: d.count })))
const callItems = computed(() => data.value.callTrend.map((d) => ({ label: d.date, value: d.count })))
const quotaPercent = computed(() =>
  data.value.llmQuota > 0 ? Math.min(100, Math.round((data.value.llmQuotaUsed / data.value.llmQuota) * 100)) : 0
)

onMounted(async () => {
  loading.value = true
  try {
    data.value = await getAdminStats()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped lang="scss">
.stats-page {
  width: 100%;

  .section {
    margin-bottom: 16px;
  }

  .stat-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
    gap: 12px;
  }

  .stat-card {
    border: 1px solid var(--el-border-color-lighter);
    border-radius: 8px;
    padding: 16px;
    text-align: center;

    .num {
      font-size: 26px;
      font-weight: 600;
      line-height: 1.2;
    }

    .num.ok {
      color: var(--el-color-success);
    }
    .num.warn {
      color: var(--el-color-warning);
    }
    .num.err {
      color: var(--el-color-danger);
    }

    .label {
      margin-top: 6px;
      font-size: 13px;
      color: var(--el-text-color-secondary);
    }
  }

  .quota-row {
    display: flex;
    align-items: center;
    gap: 24px;

    .quota-text {
      white-space: nowrap;
      color: var(--el-text-color-regular);
    }
  }
}
</style>
