<template>
  <el-tree-select
    v-model="selected"
    :data="treeData"
    multiple
    check-strictly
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
 * v-model: string[]（**仅知识点 id**）
 * subjectId：传入时仅展示该学科的知识点（防止跨学科误选）
 * 说明：
 *  - 数据统一为 children 字段（树选择器同一 props.children 作用于每一层，
 *    原始数据章节下的字段是 knowledgePoints，必须转换，否则知识点层不显示）；
 *  - check-strictly + 学科/章节节点 disabled：只能勾选叶子知识点，
 *    避免把章节/学科 id 当作知识点 id 传给后端。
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

interface SelectNode {
  id: string
  name: string
  disabled?: boolean
  children?: SelectNode[]
}

const treeProps = { value: 'id', label: 'name', children: 'children' }

// 统一转换为 children 结构：学科 → 章节 → 知识点（仅知识点可选）
const treeData = computed<SelectNode[]>(() => {
  const subjects = props.subjectId
    ? fullTree.value.filter((s) => s.id === props.subjectId)
    : fullTree.value
  return subjects.map((s) => ({
    id: s.id,
    name: s.name,
    disabled: true,
    children: s.chapters.map((c) => ({
      id: c.id,
      name: c.name,
      disabled: true,
      children: c.knowledgePoints.map((kp) => ({ id: kp.id, name: kp.name }))
    }))
  }))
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
