<script setup lang="ts">
import NurseStation from '@/components/pinia-demo/NurseStation.vue'
import WaitingScreen from '@/components/pinia-demo/WaitingScreen.vue'
import StatsPanel from '@/components/pinia-demo/StatsPanel.vue'
</script>

<template>
    <div class="h-full flex flex-col p-6">
        <div class="mb-6">
            <h1 class="text-3xl font-bold text-gray-800">Pinia 状态管理演示</h1>
            <p class="text-gray-500 mt-2">
                下面的三个卡片是完全独立的组件，它们仅仅通过共享同一个 Pinia Store 来实现数据实时同步，而没有任何直接的 Prop 传值。
            </p>
        </div>

        <div class="grid grid-cols-12 gap-6 flex-1 min-h-0">
            <!-- Left: Input Control (4 cols) -->
            <div class="col-span-12 md:col-span-4 h-full">
                <NurseStation />
            </div>

            <!-- Middle: Data Display (5 cols) -->
            <div class="col-span-12 md:col-span-5 h-full">
                <WaitingScreen />
            </div>

            <!-- Right: Analytics (3 cols) -->
            <div class="col-span-12 md:col-span-3 h-[300px] md:h-full">
                <StatsPanel />
            </div>
        </div>
    </div>
</template>
