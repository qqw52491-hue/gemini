<script setup lang="ts">
import type { Appointment } from '../stores/appointments'
import { Calendar, User, OfficeBuilding, InfoFilled } from '@element-plus/icons-vue'

const props = defineProps<{
  modelValue: boolean
  appointment: Appointment | null
}>()

const emit = defineEmits(['update:modelValue'])

const handleClose = () => {
  emit('update:modelValue', false)
}

const getStatusType = (status: string) => {
  switch (status) {
    case '已完成': return 'success'
    case '待支付': return 'warning'
    case '处理中': return 'primary'
    case '重试中': return 'danger'
    default: return 'info'
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="预约详情"
    width="500px"
    destroy-on-close
    @close="handleClose"
    class="detail-dialog !rounded-xl"
  >
    <div v-if="appointment" class="space-y-6 py-2">
      <!-- Status Header -->
      <div class="flex items-center justify-between bg-gray-50 p-4 rounded-lg border border-gray-100">
        <div class="flex items-center gap-3">
          <el-tag :type="getStatusType(appointment.status)" effect="dark" round size="large">
            {{ appointment.status }}
          </el-tag>
          <span class="text-sm text-gray-400">ID: {{ appointment.id }}</span>
        </div>
        <div class="text-xs text-gray-500">创建于: {{ appointment.appointmentTime.split('T')[0] }}</div>
      </div>

      <!-- Detail Info -->
      <div class="grid grid-cols-1 gap-4">
        <div class="flex items-start gap-3">
          <el-icon class="mt-1 text-blue-500"><User /></el-icon>
          <div>
            <div class="text-xs text-gray-400 uppercase tracking-wider">患者姓名</div>
            <div class="text-base font-semibold text-gray-800">{{ appointment.patientName }}</div>
          </div>
        </div>

        <div class="flex items-start gap-3">
          <el-icon class="mt-1 text-blue-500"><OfficeBuilding /></el-icon>
          <div>
            <div class="text-xs text-gray-400 uppercase tracking-wider">就诊科室</div>
            <div class="text-base font-semibold text-gray-800">{{ appointment.department }}</div>
          </div>
        </div>

        <div class="flex items-start gap-3">
          <el-icon class="mt-1 text-blue-500"><Calendar /></el-icon>
          <div>
            <div class="text-xs text-gray-400 uppercase tracking-wider">预约时间</div>
            <div class="text-base font-semibold text-gray-800">{{ appointment.appointmentTime.replace('T', ' ') }}</div>
          </div>
        </div>

        <div class="flex items-start gap-3">
          <el-icon class="mt-1 text-blue-500"><InfoFilled /></el-icon>
          <div>
            <div class="text-xs text-gray-400 uppercase tracking-wider">病情备注</div>
            <div class="text-sm text-gray-600 leading-relaxed bg-blue-50/50 p-3 rounded-lg border border-blue-100/50 mt-1">
              {{ appointment.notes || '该患者暂未填写病情描述。' }}
            </div>
          </div>
        </div>
      </div>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button @click="handleClose" class="!rounded-lg">关闭</el-button>
        <el-button type="primary" class="!rounded-lg !px-6" @click="handleClose">打印预约单</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped>
:deep(.el-dialog__header) {
  margin-right: 0;
  border-bottom: 1px solid #f3f4f6;
  padding-bottom: 1rem;
}
:deep(.el-dialog__title) {
  font-weight: 700;
  color: #1f2937;
}
</style>
