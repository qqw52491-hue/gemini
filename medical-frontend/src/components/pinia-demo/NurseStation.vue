<script setup lang="ts">
import { ref } from 'vue'
import { usePatientQueueStore } from '@/stores/patientQueue' // 引入 Store
import { Plus, Microphone, Check } from '@element-plus/icons-vue'

const store = usePatientQueueStore() // 获取 Store 实例
const newPatientName = ref('')

const handleCheckIn = () => {
    if (newPatientName.value) {
        store.addPatient(newPatientName.value) // 调用 Store 的 action
        newPatientName.value = ''
    }
}
</script>

<template>
    <div class="bg-white p-4 rounded-xl shadow-sm border border-gray-100 h-full flex flex-col">
        <h3 class="font-bold text-gray-800 mb-4 flex items-center gap-2">
            <span class="w-2 h-6 bg-blue-500 rounded-full"></span>
            护士工作站 (Nurse Station)
        </h3>
        
        <!-- Input Area -->
        <div class="flex gap-2 mb-6">
            <el-input v-model="newPatientName" placeholder="输入病人姓名..." @keyup.enter="handleCheckIn" />
            <el-button type="primary" :icon="Plus" @click="handleCheckIn">报到</el-button>
        </div>

        <!-- Management List -->
        <div class="flex-1 overflow-y-auto space-y-2">
            <div v-if="store.waitingList.length === 0" class="text-center text-gray-400 py-8 text-sm">
                暂无等待病人
            </div>
            
            <div v-for="p in store.waitingList" :key="p.id" 
                 class="flex justify-between items-center p-3 bg-gray-50 rounded-lg hover:bg-white hover:shadow-md transition-all border border-transparent hover:border-blue-100 group">
                <div>
                    <span class="font-mono text-blue-600 font-bold mr-2">#{{ p.id }}</span>
                    <span class="font-medium text-gray-700">{{ p.name }}</span>
                </div>
                <el-button 
                    type="success" 
                    size="small" 
                    :icon="Microphone" 
                    plain 
                    class="opacity-0 group-hover:opacity-100 transition-opacity"
                    @click="store.callPatient(p.id)"
                >
                    叫号
                </el-button>
            </div>
        </div>

        <!-- Current Action -->
        <div v-if="store.currentCalledId" class="mt-4 p-4 bg-green-50 rounded-lg border border-green-100">
             <div class="text-xs text-green-600 mb-1">正在主要就诊中...</div>
             <div class="flex justify-between items-center">
                 <span class="font-bold text-green-800 text-lg">
                     #{{ store.currentCalledId }}
                     {{ store.queue.find(p => p.id === store.currentCalledId)?.name }}
                 </span>
                 <el-button type="warning" size="small" :icon="Check" @click="store.finishCurrent">结束就诊</el-button>
             </div>
        </div>
    </div>
</template>
