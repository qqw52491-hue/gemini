<script setup lang="ts">
import { ref, reactive } from 'vue'
import { onMounted } from 'vue'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import CreateAppointmentModal from '../components/CreateAppointmentModal.vue'
import ViewAppointmentModal from '../components/ViewAppointmentModal.vue'
import { useAppointmentsStore, type Appointment } from '../stores/appointments'
import { storeToRefs } from 'pinia'

const store = useAppointmentsStore()
const { appointments } = storeToRefs(store)
const { fetchAppointments, retryAppointment } = store

onMounted(() => {
  fetchAppointments()
})

const showModal = ref(false)
const showDetailModal = ref(false)
const selectedAppointment = ref<Appointment | null>(null)
const searchKeyword = ref('')

const handleViewDetail = (row: Appointment) => {
  selectedAppointment.value = row
  showDetailModal.value = true
}

const handleRetry = (id: number) => {
  retryAppointment(id)
}

const getStatusType = (status: string) => {
  switch (status) {
    case '已完成': return 'success'
    case '待支付': return 'warning'
    case '处理中': return 'primary'
    case '重试中': return 'danger' // Using danger for retry usually implies attention needed
    default: return 'info'
  }
}
</script>

<template>
  <div class="space-y-6">
    <div class="flex justify-between items-center">
      <h1 class="text-3xl font-bold text-gray-800">挂号管理</h1>
      <el-button type="primary" :icon="Plus" @click="showModal = true" class="!rounded-lg !px-6 !py-5 shadow-sm shadow-blue-200">
        新建挂号
      </el-button>
    </div>

    <!-- Toolbar -->
    <div class="bg-white p-4 rounded-lg shadow-sm border border-gray-100 flex items-center space-x-4">
      <el-input
        v-model="searchKeyword"
        placeholder="搜索患者姓名或科室..."
        :prefix-icon="Search"
        class="w-80"
      />
      <!-- More filters could go here -->
    </div>

    <!-- Table -->
    <div class="bg-white rounded-lg shadow-sm border border-gray-100 overflow-hidden">
      <el-table :data="appointments" style="width: 100%" size="large" :header-cell-style="{ background: '#f9fafb', color: '#6b7280' }">
        <el-table-column prop="id" label="预约 ID" width="120" />
        <el-table-column prop="patientName" label="患者名" width="180" />
        <el-table-column prop="department" label="科室" width="180" />
        <el-table-column prop="status" label="状态" width="150">
          <template #default="scope">
            <el-tag :type="getStatusType(scope.row.status)" effect="light" round>
              {{ scope.row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="appointmentTime" label="预约时间" width="200" />
        <el-table-column label="操作" min-width="200">
           <template #default="scope">
            <el-button link type="primary" size="small" @click="handleViewDetail(scope.row)">
              查看详情
            </el-button>
            <el-button 
              v-if="scope.row.status === '待支付' || scope.row.status === '重试中'" 
              link 
              type="danger" 
              size="small" 
              :icon="Refresh"
              @click="handleRetry(scope.row.id)"
            >
              手动重试
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <CreateAppointmentModal v-model="showModal" />
    <ViewAppointmentModal v-model="showDetailModal" :appointment="selectedAppointment" />
  </div>
</template>
