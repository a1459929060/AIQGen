<template>
  <el-tree-select
    v-model="selected"
    :data="treeData"
    multiple
    collapse-tags
    collapse-tags-tooltip
    clearable
    filterable
    :placeholder="placeholder"
    :props="treeProps"
    node-key="id"
    :render-after-expand="false"
    style="width: 100%"
    @change="onChange"
  />
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getSubjectTree } from '@/api/modules/subject'
import type { SubjectNode } from '@/api/modules/subject'

/**
 * 学科→章节→知识点 级联多选（出题知识点约束，上限 maxCount 个）
 * v-model: string[]（知识点 id 列表）
 * subjectId：传入时仅展示该学科的知识点（防止跨学科误选）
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

const selected = ref<string[]>([...props.modelValue])

const fullTree = ref<SubjectNode[]>([])
const treeProps = { value: 'id', label: 'name', children: 'chapters' }

const treeData = computed(() => {
  if (!props.subjectId) return fullTree.value
  return fullTree.value.filter((s) => s.id === props.subjectId)
})

const placeholder = computed(() => props.placeholder)

onMounted(async () => {
  fullTree.value = await getSubjectTree()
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
