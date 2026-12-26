<template>
  <div class="subjects">
    <el-card class="card" shadow="never" header="学科知识点浏览">
      <el-alert
        class="tip"
        type="info"
        :closable="false"
        show-icon
        title="浏览系统公共学科与你自己空间维护的知识点标签体系；出题时将从这里选择知识点作为生成约束。"
      />

      <div v-loading="loading">
        <el-collapse v-if="subjects.length" accordion>
          <el-collapse-item v-for="s in subjects" :key="s.id" :name="s.id">
            <template #title>
              <span class="subject-name">{{ s.name }}</span>
              <el-tag size="small" :type="s.scope === 'platform' ? 'info' : 'success'" class="scope-tag">
                {{ s.scope === 'platform' ? '平台公共' : '我的空间' }}
              </el-tag>
            </template>
            <el-collapse v-model="openChapters" class="inner">
              <el-collapse-item v-for="c in s.chapters" :key="c.id" :name="c.id">
                <template #title>
                  <span>{{ c.name }}</span>
                  <el-tag size="small" type="warning" class="count-tag">{{ c.knowledgePoints.length }}</el-tag>
                </template>
                <div class="kp-list">
                  <el-tag
                    v-for="kp in c.knowledgePoints"
                    :key="kp.id"
                    class="kp-tag"
                    size="large"
                    effect="plain"
                  >
                    {{ kp.name }}
                  </el-tag>
                </div>
              </el-collapse-item>
            </el-collapse>
          </el-collapse-item>
        </el-collapse>
        <el-empty v-else-if="!loading" description="暂无学科数据，管理员可在「分类管理」中添加" />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getSubjectTree } from '@/api/modules/subject'
import type { SubjectNode } from '@/api/modules/subject'

const subjects = ref<SubjectNode[]>([])
const loading = ref(false)
const openChapters = ref<string[]>([])

onMounted(async () => {
  loading.value = true
  try {
    subjects.value = await getSubjectTree()
    openChapters.value = subjects.value.flatMap((s) => s.chapters.map((c) => c.id))
  } finally {
    loading.value = false
  }
})
</script>

<style scoped lang="scss">
.subjects {
  display: flex;
  flex-direction: column;

  .card {
    max-width: 860px;
  }

  .tip {
    margin-bottom: 16px;
  }

  .subject-name {
    font-weight: 600;
    margin-right: 8px;
  }

  .scope-tag {
    margin-right: 8px;
  }

  .count-tag {
    margin-left: 8px;
  }

  .inner {
    margin-left: 16px;
  }

  .kp-list {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    padding: 8px 0;
  }
}
</style>
