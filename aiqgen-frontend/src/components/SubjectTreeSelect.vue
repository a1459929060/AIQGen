<template>
  <el-select
    v-model="selected"
    multiple
    filterable
    collapse-tags
    collapse-tags-tooltip
    clearable
    :placeholder="placeholder"
    style="width: 100%"
    @change="onChange"
  >
    <el-option-group v-for="g in groups" :key="g.key" :label="g.label">
      <el-option v-for="kp in g.options" :key="kp.id" :label="kp.name" :value="kp.id" />
    </el-option-group>
  </el-select>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getSubjectTree } from '@/api/modules/subject'
import type { SubjectNode } from '@/api/modules/subject'

/**
 * 知识点多选（出题知识点约束，上限 maxCount 个）
 * v-model: string[]（**仅知识点 id**）
 * subjectId：传入时仅展示该学科的知识点（防止跨学科误选）
 *
 * 实现说明：采用"分组扁平多选"（el-select + el-option-group）而非树选择器，
 * 下拉按「学科 · 章节」分组、选项即知识点，值天然是知识点 id，
 * 彻底规避树选择器多选/父子联动/禁用节点的兼容问题；支持输入关键字过滤。
 */
const props = withDefaults(
  defineProps<{
    modelValue?: string[]
    maxCount?: number
    placeholder?: string
    subjectId?: string
  }>(),
  { modelValue: () => [], maxCount: 5, placeholder: '请选择知识点（可多选）', subjectId: '' }
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: string[]): void
}>()

const selected = ref<string[]>([...(props.modelValue || [])])

// 外部（如切换学科时父组件清空）修改 v-model 时同步内部选择
watch(
  () => props.modelValue,
  (v) => {
    selected.value = [...(v || [])]
  }
)

const tree = ref<SubjectNode[]>([])

interface OptionGroup {
  key: string
  label: string
  options: { id: string; name: string }[]
}

const groups = computed<OptionGroup[]>(() => {
  const subjects = props.subjectId ? tree.value.filter((s) => s.id === props.subjectId) : tree.value
  const result: OptionGroup[] = []
  for (const s of subjects) {
    for (const c of s.chapters) {
      if (!c.knowledgePoints.length) continue
      result.push({
        key: `${s.id}-${c.id}`,
        label: `${s.name} · ${c.name}`,
        options: c.knowledgePoints.map((kp) => ({ id: kp.id, name: kp.name }))
      })
    }
  }
  return result
})

const placeholder = computed(() => props.placeholder)

onMounted(async () => {
  tree.value = await getSubjectTree()
})

function onChange(value: string[]) {
  if (value.length > props.maxCount) {
    selected.value = value.slice(0, props.maxCount)
    ElMessage.warning(`知识点最多选择 ${props.maxCount} 个`)
    emit('update:modelValue', selected.value)
    return
  }
  emit('update:modelValue', value)
}
</script>
