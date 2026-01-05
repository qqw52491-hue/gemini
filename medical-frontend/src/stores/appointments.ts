import { ref } from 'vue'
import { defineStore } from 'pinia'
import { ElMessage } from 'element-plus'
import http from '../utils/http'

export interface Appointment {
    id: number
    patientName: string
    department: string
    status: '待支付' | '处理中' | '已完成' | '重试中'
    appointmentTime: string // Updated to match backend
    notes?: string
}

// URL adjusted (http instance already has base)
const API_URL = '/api/appointments'

export const useAppointmentsStore = defineStore('appointments', () => {
    const appointments = ref<Appointment[]>([])

    async function fetchAppointments() {
        try {
            const response = await http.get(API_URL)
            appointments.value = response.data
        } catch (error) {
            console.error('Failed to fetch appointments:', error)
            ElMessage.error('获取挂号列表失败')
        }
    }

    async function addAppointment(appointment: Omit<Appointment, 'id'>) {
        try {
            const response = await http.post(API_URL, appointment)
            appointments.value.unshift(response.data)
            ElMessage.success('挂号创建成功')
        } catch (error) {
            console.error('Failed to create appointment:', error)
            ElMessage.error('创建挂号失败')
        }
    }

    async function retryAppointment(id: number) {
        const item = appointments.value.find(a => a.id === id)
        if (item) {
            item.status = '处理中' // Optimistic update

            try {
                // Assuming backend supports updating status
                await http.put(`${API_URL}/${id}/status`, { status: '已完成' })

                // Re-find item to ensure safety after await as the list might have refreshed
                const successItem = appointments.value.find(a => a.id === id)
                if (successItem) {
                    successItem.status = '已完成'
                    ElMessage.success(`任务 ${id} 重试成功`)
                }
            } catch (error) {
                console.error('Retry failed:', error)
                const failItem = appointments.value.find(a => a.id === id)
                if (failItem) {
                    failItem.status = '重试中' // Revert
                }
                ElMessage.error('重试失败')
            }
        }
    }

    return { appointments, fetchAppointments, addAppointment, retryAppointment }
})
