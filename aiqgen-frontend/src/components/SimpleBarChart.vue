<template>
  <div class="bar-chart">
    <div v-for="it in items" :key="it.label" class="bar-col">
      <div class="bar-value">{{ it.value }}</div>
      <div class="bar-track">
        <div class="bar-fill" :style="{ height: heightOf(it.value) }"></div>
      </div>
      <div class="bar-label">{{ it.label }}</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  items: { label: string; value: number }[]
}>()

const max = computed(() => Math.max(1, ...props.items.map((i) => i.value)))

function heightOf(v: number) {
  return `${(v / max.value) * 100}%`
}
</script>

<style scoped lang="scss">
.bar-chart {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  height: 200px;
  padding: 8px 0 0;

  .bar-col {
    flex: 1;
    height: 100%;
    display: flex;
    flex-direction: column;
    align-items: center;
  }

  .bar-value {
    font-size: 12px;
    color: var(--el-text-color-secondary);
    margin-bottom: 4px;
  }

  .bar-track {
    flex: 1;
    width: 100%;
    display: flex;
    align-items: flex-end;
    justify-content: center;
  }

  .bar-fill {
    width: 55%;
    background: linear-gradient(180deg, var(--el-color-primary-light-3), var(--el-color-primary));
    border-radius: 4px 4px 0 0;
    min-height: 2px;
    transition: height 0.3s;
  }

  .bar-label {
    font-size: 12px;
    color: var(--el-text-color-secondary);
    margin-top: 6px;
  }
}
</style>
