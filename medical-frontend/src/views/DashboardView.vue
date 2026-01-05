<script setup lang="ts">
import { ref } from 'vue'
import { Monitor, List, Warning } from '@element-plus/icons-vue'

const stats = ref([
  { title: '总挂号数', value: 1284, delta: '+12%', icon: List, color: 'text-blue-500' },
  { title: '待处理任务', value: 42, delta: '-5%', icon: Warning, color: 'text-orange-500' },
  { title: '系统健康度', value: '98%', delta: '稳定', icon: Monitor, color: 'text-green-500' },
])
</script>

<template>
  <div class="space-y-6">
    <h1 class="text-3xl font-bold text-gray-800">仪表盘 (Dashboard)</h1>
    
    <div class="grid grid-cols-1 md:grid-cols-3 gap-6">
      <div v-for="stat in stats" :key="stat.title" class="bg-white p-6 rounded-lg shadow-sm hover:shadow-md transition-shadow duration-300 border border-gray-100">
        <div class="flex items-center justify-between">
          <div>
            <p class="text-sm text-gray-500 mb-1">{{ stat.title }}</p>
            <h3 class="text-2xl font-bold text-gray-800">{{ stat.value }}</h3>
          </div>
          <div :class="['p-3 rounded-full bg-opacity-10', stat.color.replace('text-', 'bg-')]">
            <component :is="stat.icon" class="w-6 h-6" :class="stat.color" />
          </div>
        </div>
        <div class="mt-4 flex items-center text-sm">
          <span class="font-medium" :class="stat.delta.startsWith('+') ? 'text-green-500' : 'text-red-500'">
            {{ stat.delta }}
          </span>
          <span class="text-gray-400 ml-2">较上周</span>
        </div>
      </div>
    </div>

    <!-- Visualize System Health (Mock Chart Area) -->
    <div class="bg-white p-6 rounded-lg shadow-sm border border-gray-100">
      <h2 class="text-xl font-semibold text-gray-800 mb-4">系统自愈状态监控</h2>
      <div class="h-64 bg-gray-50 rounded flex items-center justify-center text-gray-400">
        [ 图表展示区域：模拟系统负载与自动修复记录 ]
      </div>
    </div>
  </div>
</template>
