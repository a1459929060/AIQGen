<template>
  <div class="page stats-page">
    <div class="page-head">
      <div>
        <h1>统计看板</h1>
        <p class="page-meta">题目、试卷与 AI 生成概览</p>
      </div>
    </div>

    <div v-loading="loading">
      <!-- 题目 -->
      <el-card class="section" shadow="never" header="我的题目">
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
            <div class="num">{{ data.questionOnShelf }}</div>
            <div class="label">已上架</div>
          </div>
        </div>
      </el-card>

      <!-- 试卷 -->
      <el-card class="section" shadow="never" header="我的试卷">
        <div class="stat-grid">
          <div class="stat-card">
            <div class="num">{{ data.paperTotal }}</div>
            <div class="label">试卷总数</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.paperDraft }}</div>
            <div class="label">草稿</div>
          </div>
          <div class="stat-card">
            <div class="num ok">{{ data.paperPublished }}</div>
            <div class="label">已发布</div>
          </div>
        </div>
      </el-card>

      <!-- 生成 -->
      <el-card class="section" shadow="never" header="AI 生成">
        <div class="stat-grid">
          <div class="stat-card">
            <div class="num">{{ data.genTotal }}</div>
            <div class="label">生成次数</div>
          </div>
          <div class="stat-card">
            <div class="num ok">{{ data.genSuccessRate }}%</div>
            <div class="label">成功率</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.genToday }}</div>
            <div class="label">今日生成</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.genTotalQuestions }}</div>
            <div class="label">生成题目数</div>
          </div>
          <div class="stat-card">
            <div class="num">{{ data.genAvgDurationMs }}ms</div>
            <div class="label">平均耗时</div>
          </div>
        </div>
      </el-card>

      <!-- 近 7 天趋势 -->
      <el-card class="section" shadow="never" header="近 7 天生成次数">
        <SimpleBarChart :items="recentItems" />
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import SimpleBarChart from '@/components/SimpleBarChart.vue'
import { getStatsOverview } from '@/api/modules/stats'
import type { StatsOverviewVO } from '@/api/modules/stats'

const loading = ref(false)
const data = ref<StatsOverviewVO>({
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

const recentItems = computed(() => data.value.recentDays.map((d) => ({ label: d.date, value: d.count })))

onMounted(async () => {
  loading.value = true
  try {
    data.value = await getStatsOverview()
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
}
</style>
