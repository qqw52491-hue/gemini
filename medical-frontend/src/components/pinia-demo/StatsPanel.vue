<script setup lang="ts">
import { usePatientQueueStore } from '@/stores/patientQueue'
const store = usePatientQueueStore()
</script>

<template>
    <div class="bg-gradient-to-br from-indigo-500 to-purple-600 p-6 rounded-xl shadow-lg text-white h-full flex flex-col justify-center items-center">
        <h3 class="font-bold opacity-80 mb-6 text-sm uppercase tracking-widest text-center w-full border-b border-white/20 pb-2">数据中心 (Data Hub)</h3>
        
        <div class="grid grid-cols-2 gap-8 w-full">
            <div class="text-center">
                <div class="text-4xl font-black mb-1">{{ store.waitingCount }}</div>
                <div class="text-xs opacity-70">在此等待</div>
            </div>
            <div class="text-center border-l border-white/20">
                <div class="text-4xl font-black mb-1">{{ store.finishedCount }}</div>
                <div class="text-xs opacity-70">已完成</div>
            </div>
        </div>
        
        <div class="mt-8 text-xs text-center opacity-60 w-full px-4">
            * 任何组件对 Store 的修改都会瞬间同步到这里，无需 props 传递。
        </div>
    </div>
</template>
