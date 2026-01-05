<script setup lang="ts">
import { usePatientQueueStore } from '@/stores/patientQueue'
const store = usePatientQueueStore()
// 这里不需要任何修改逻辑，只需要读取 store 的数据，UI 就会自动响应！
</script>

<template>
    <div class="bg-gray-900 p-6 rounded-xl shadow-lg h-full text-white flex flex-col relative overflow-hidden">
        <!-- Background Decoration -->
        <div class="absolute top-0 right-0 w-32 h-32 bg-blue-500 rounded-full blur-3xl opacity-20"></div>

        <h3 class="font-bold text-lg mb-6 flex items-center justify-between z-10">
            <span>📺 候诊大厅屏幕 (Waiting Screen)</span>
            <span class="text-xs font-normal bg-gray-800 px-2 py-1 rounded text-gray-400">实时同步中...</span>
        </h3>

        <!-- Main Display: Currently Called -->
        <div class="mb-8 p-6 bg-gray-800 rounded-2xl text-center border border-gray-700 shadow-inner">
            <div class="text-gray-400 text-sm mb-2">当前叫号 (Now Calling)</div>
            <div v-if="store.currentCalledId" class="animate-pulse">
                <div class="text-6xl font-black text-green-400 tracking-tighter mb-2">
                    #{{ store.currentCalledId }}
                </div>
                <div class="text-2xl text-white font-medium">
                    {{ store.queue.find(p => p.id === store.currentCalledId)?.name }}
                </div>
                <div class="mt-4 text-green-400 text-sm font-bold uppercase tracking-widest">
                    请前往 1 号诊室
                </div>
            </div>
            <div v-else class="py-8 text-gray-600">
                暂无叫号<br/>
                No Calling
            </div>
        </div>

        <!-- Waiting List -->
        <div class="flex-1 overflow-hidden">
             <div class="text-gray-400 text-xs uppercase tracking-wider mb-3">等待列表 (Coming up)</div>
             <div class="space-y-3">
                 <div v-for="(p, index) in store.waitingList.slice(0, 5)" :key="p.id" 
                      class="flex items-center p-3 bg-gray-800/50 rounded-lg border-l-4 border-blue-500">
                    <div class="w-8 text-center font-mono text-gray-500 text-sm">{{ index + 1 }}</div>
                    <div class="text-2xl font-bold text-white w-20">#{{ p.id }}</div>
                    <div class="text-lg text-gray-300">{{ p.name }}</div>
                    <div class="ml-auto text-xs text-gray-600 font-mono">
                        {{ p.checkInTime.toLocaleTimeString([], {hour: '2-digit', minute:'2-digit'}) }}
                    </div>
                 </div>
                 
                 <div v-if="store.waitingCount > 5" class="text-center text-xs text-gray-500 mt-2">
                     还有 {{ store.waitingCount - 5 }} 人在等待...
                 </div>
             </div>
        </div>
    </div>
</template>
