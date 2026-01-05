import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

export interface Patient {
    id: number
    name: string
    status: 'waiting' | 'called' | 'finished'
    checkInTime: Date
}

export const usePatientQueueStore = defineStore('patientQueue', () => {
    // --- State (数据) ---
    const queue = ref<Patient[]>([
        { id: 101, name: '张三', status: 'waiting', checkInTime: new Date() },
        { id: 102, name: '李四', status: 'waiting', checkInTime: new Date() }
    ])

    const currentCalledId = ref<number | null>(null)

    // --- Getters (计算属性) ---
    const waitingCount = computed(() => queue.value.filter(p => p.status === 'waiting').length)
    const waitingList = computed(() => queue.value.filter(p => p.status === 'waiting'))
    const finishedCount = computed(() => queue.value.filter(p => p.status === 'finished').length)

    // --- Actions (操作方法) ---
    function addPatient(name: string) {
        const newId = queue.value.length > 0 ? Math.max(...queue.value.map(p => p.id)) + 1 : 101
        queue.value.push({
            id: newId,
            name,
            status: 'waiting',
            checkInTime: new Date()
        })
    }

    function callPatient(id: number) {
        const patient = queue.value.find(p => p.id === id)
        if (patient) {
            patient.status = 'called'
            currentCalledId.value = id
        }
    }

    function finishCurrent() {
        if (currentCalledId.value) {
            const patient = queue.value.find(p => p.id === currentCalledId.value)
            if (patient) {
                patient.status = 'finished'
            }
            currentCalledId.value = null
        }
    }

    return {
        queue,
        currentCalledId,
        waitingCount,
        waitingList,
        finishedCount,
        addPatient,
        callPatient,
        finishCurrent
    }
})
