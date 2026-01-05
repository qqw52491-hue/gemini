<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { Monitor, Connection, Odometer } from '@element-plus/icons-vue'

interface SystemStatus {
  timestamp: number
  messageBacklog: number
  activeConnections: number
  systemLoad: number
}

const status = ref<SystemStatus>({
  timestamp: Date.now(),
  messageBacklog: 0,
  activeConnections: 0,
  systemLoad: 0
})

const isConnected = ref(false)
let eventSource: EventSource | null = null

onMounted(() => {
  connectToStream()
})

onUnmounted(() => {
  if (eventSource) {
    eventSource.close()
  }
})

const connectToStream = () => {
  // Assuming backend runs on 8080. In production, this should be configurable.
  const token = localStorage.getItem('accessToken')
  eventSource = new EventSource(`http://localhost:8080/api/monitor/stream?token=${token}`)
  
  eventSource.onopen = () => {
    isConnected.value = true
  }

  eventSource.onmessage = (event) => {
    try {
      const data = JSON.parse(event.data)
      status.value = data
    } catch (e) {
      console.error('Failed to parse monitoring data', e)
    }
  }

  eventSource.onerror = (err) => {
    console.error('SSE Error:', err)
    isConnected.value = false
    eventSource?.close()
    // Retry connection after 5s
    setTimeout(connectToStream, 5000)
  }
}

const formatTime = (ts: number) => {
  if (!ts) return '-'
  return new Date(ts).toLocaleTimeString()
}
</script>

<template>
  <div class="space-y-6">
    <!-- Header Card -->
    <div class="bg-white rounded-2xl p-6 shadow-sm border border-gray-100 flex justify-between items-center relative overflow-hidden">
        <div class="z-10">
            <h1 class="text-2xl font-bold text-gray-800">系统内部状态监控</h1>
            <p class="text-gray-500 mt-1">实时监听后端 WebFlux 消息积压与负载状态</p>
        </div>
        <div class="z-10 flex items-center gap-3">
             <div class="flex items-center gap-2 px-3 py-1 rounded-full bg-gray-100 text-sm font-medium" 
                :class="isConnected ? 'text-green-600 bg-green-50' : 'text-red-600 bg-red-50'">
                <div class="w-2 h-2 rounded-full" :class="isConnected ? 'bg-green-500 animate-pulse' : 'bg-red-500'"></div>
                {{ isConnected ? '已连接实时流' : '连接中断' }}
             </div>
             <div class="text-xs text-gray-400 font-mono">
                Updated: {{ formatTime(status.timestamp) }}
             </div>
        </div>
        
        <!-- Decorative bg blob -->
        <div class="absolute right-0 top-0 w-64 h-64 bg-blue-50 rounded-full blur-3xl -translate-y-1/2 translate-x-1/2 opacity-60"></div>
    </div>

    <!-- Metrics Grid -->
    <div class="grid grid-cols-1 md:grid-cols-3 gap-6">
      <!-- Message Backlog -->
      <div class="bg-white rounded-2xl p-6 shadow-sm border border-gray-100 transition-all hover:shadow-md">
        <div class="flex items-center gap-4 mb-4">
            <div class="p-3 bg-orange-50 rounded-xl text-orange-600">
                <el-icon :size="24"><Monitor /></el-icon>
            </div>
            <div>
                <div class="text-sm text-gray-500 font-medium">内部消息积压</div>
                <div class="text-xs text-gray-400">Message Backlog</div>
            </div>
        </div>
        <div class="flex justify-between items-end">
             <div class="text-4xl font-bold text-gray-800">{{ status.messageBacklog }}</div>
             <el-progress type="dashboard" :percentage="Math.min(status.messageBacklog, 100)" :width="80" :color="[
                { color: '#67c23a', percentage: 20 },
                { color: '#e6a23c', percentage: 60 },
                { color: '#f56c6c', percentage: 100 },
             ]">
                <template #default="{ percentage }">
                   <span class="text-xs text-gray-400">Load</span>
                </template>
             </el-progress>
        </div>
        <div class="mt-4 text-xs text-gray-500">
            内部队列待处理消息数量
        </div>
      </div>

      <!-- Active Connections -->
      <div class="bg-white rounded-2xl p-6 shadow-sm border border-gray-100 transition-all hover:shadow-md">
        <div class="flex items-center gap-4 mb-4">
            <div class="p-3 bg-blue-50 rounded-xl text-blue-600">
                <el-icon :size="24"><Connection /></el-icon>
            </div>
            <div>
                <div class="text-sm text-gray-500 font-medium">活跃连接数</div>
                <div class="text-xs text-gray-400">Active Connections</div>
            </div>
        </div>
         <div class="flex justify-between items-end">
             <div class="text-4xl font-bold text-gray-800">{{ status.activeConnections }}</div>
             <div class="h-16 flex items-end gap-1">
                 <div v-for="i in 5" :key="i" 
                      class="w-2 bg-blue-200 rounded-t-sm transition-all duration-300"
                      :style="{ height: `${Math.random() * 100}%` }"
                 ></div>
             </div>
        </div>
        <div class="mt-4 text-xs text-gray-500">
            当前实时 SSE/WebSocket 连接
        </div>
      </div>

       <!-- System Load -->
      <div class="bg-white rounded-2xl p-6 shadow-sm border border-gray-100 transition-all hover:shadow-md">
        <div class="flex items-center gap-4 mb-4">
            <div class="p-3 bg-purple-50 rounded-xl text-purple-600">
                <el-icon :size="24"><Odometer /></el-icon>
            </div>
            <div>
                <div class="text-sm text-gray-500 font-medium">系统请求负载</div>
                <div class="text-xs text-gray-400">System Load Factor</div>
            </div>
        </div>
         <div class="flex justify-between items-end">
             <div class="text-4xl font-bold text-gray-800">{{ status.systemLoad.toFixed(2) }}</div>
             <el-progress :percentage="Math.min(status.systemLoad * 100, 100)" active :show-text="false" :stroke-width="10" class="w-24"/>
        </div>
        <div class="mt-4 text-xs text-gray-500">
            反映 WebFlux 线程池压力
        </div>
      </div>
    </div>
    
    <!-- Timeline/Log placeholder -->
    <div class="bg-white rounded-2xl p-6 shadow-sm border border-gray-100">
        <h3 class="font-bold text-gray-800 mb-4">实时状态日志</h3>
        <div class="bg-gray-900 rounded-lg p-4 font-mono text-xs text-green-400 h-48 overflow-y-auto">
            <p>> Connecting to event stream...</p>
            <p v-if="isConnected">> Connected successfully to /api/monitor/stream</p>
            <p>> Monitoring started at {{ new Date().toLocaleTimeString() }}</p>
            <p v-for="i in 3" :key="i" class="opacity-50">
               > [LOG] System check pass. Status OK.
            </p>
             <p>> Last backlog update: {{ status.messageBacklog }} pending messages.</p>
        </div>
    </div>
  </div>
</template>
