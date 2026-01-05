<script setup lang="ts">
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { Odometer, FirstAidKit, User, Setting, Monitor, ChatDotRound, SwitchButton, Calendar } from '@element-plus/icons-vue'
import { useAuthStore } from './stores/auth'
import { computed } from 'vue'

const route = useRoute()
const auth = useAuthStore()

// Hide sidebar/header on login page

const isLoginPage = computed(() => route.path === '/login')

const allMenuItems = [
  { name: '仪表盘', path: '/', icon: Odometer, roles: ['admin', 'student', 'teacher'] },
  { name: '挂号管理', path: '/appointments', icon: FirstAidKit, roles: ['admin', 'student', 'teacher'] },
  { name: '系统监控', path: '/monitor', icon: Monitor, roles: ['admin'] },
  { name: '用户账号', path: '/users', icon: User, roles: ['admin'] },
  { name: '会议排期', path: '/schedule', icon: Calendar, roles: ['admin', 'student', 'teacher'] },
  { name: '学习论坛', path: '/forum', icon: ChatDotRound, roles: ['admin', 'student', 'teacher'] },
]

const menuItems = computed(() => {
  return allMenuItems.filter(item => {
    if (!item.roles) return true
    // If auth.role is not set yet (e.g. reload), default to hiding protected items or showing basic
    // But since we use persisted state, it should be fine.
    // If auth.role is empty, show nothing? or just public?
    // Let's assume 'student' if empty for safety or just allow all if dev
    const userRole = auth.role || 'student'
    return item.roles.includes(userRole)
  })
})

function handleLogout() {
  auth.logout()
}
</script>

<template>
  <div class="flex h-screen bg-gray-50 font-sans">
    <!-- Sidebar (Hidden on Login) -->
    <aside v-if="!isLoginPage" class="w-64 bg-white border-r border-gray-200 flex flex-col items-center py-6 shadow-sm z-10 transition-all duration-300">
      <div class="mb-10 flex items-center gap-2 px-6 w-full">
        <div class="w-8 h-8 rounded-lg bg-blue-600 flex items-center justify-center text-white shadow-blue-200 shadow-lg">
          <svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke-width="2.5" stroke="currentColor" class="w-5 h-5">
            <path stroke-linecap="round" stroke-linejoin="round" d="M12 4.5v15m7.5-7.5h-15" />
          </svg>
        </div>
        <span class="text-xl font-bold text-gray-800 tracking-tight">医号通</span>
      </div>

      <nav class="w-full flex-1 px-4 space-y-2">
        <RouterLink
          v-for="item in menuItems"
          :key="item.path"
          :to="item.path"
          class="flex items-center gap-3 px-4 py-3 rounded-lg text-gray-600 hover:bg-blue-50 hover:text-blue-600 transition-all duration-200"
          active-class="bg-blue-600 !text-white shadow-md shadow-blue-200 translate-x-1"
        >
          <component :is="item.icon" class="w-5 h-5" />
          <span class="font-medium">{{ item.name }}</span>
        </RouterLink>
      </nav>

      <div class="w-full px-6 mt-auto">
        <div class="bg-gray-100 rounded-xl p-4 flex items-center justify-between gap-2 group hover:bg-white hover:shadow-md transition-all border border-transparent hover:border-gray-100">
           <div class="flex items-center gap-3 overflow-hidden">
             <div class="w-10 h-10 rounded-full bg-indigo-100 flex items-center justify-center text-indigo-600 font-bold text-lg shrink-0">
               {{ auth.username.charAt(0).toUpperCase() }}
             </div>
             <div class="min-w-0">
               <div class="text-sm font-bold text-gray-800 truncate" :title="auth.username">{{ auth.username || 'User' }}</div>
               <div class="text-xs text-gray-500 capitalize truncate">{{ auth.role || 'Guest' }}</div>
             </div>
           </div>
           
           <el-tooltip content="退出登录" placement="top">
             <button @click="handleLogout" class="text-gray-400 hover:text-red-500 transition-colors p-1.5 rounded-full hover:bg-red-50">
               <el-icon :size="18"><SwitchButton /></el-icon>
             </button>
           </el-tooltip>
        </div>
      </div>
    </aside>

    <!-- Main Content -->
    <main class="flex-1 overflow-auto flex flex-col relative">
      <!-- Header (Hidden on Login) -->
      <header v-if="!isLoginPage" class="bg-white/80 backdrop-blur-md sticky top-0 z-20 border-b border-gray-100 px-8 py-4 flex justify-between items-center">
        <h2 class="text-lg font-semibold text-gray-700 flex items-center gap-2">
           <span class="text-gray-400 font-normal">当前位置 /</span>
           {{ menuItems.find(i => i.path === route.path)?.name || '概览' }}
        </h2>
        <div class="flex items-center gap-4">
          <!-- <el-button circle :icon="Setting" /> -->
          <!-- <el-badge is-dot class="item">
            <el-button circle :icon="Bell" />
          </el-badge> -->
        </div>
      </header>
      
      <div class="flex-1 p-8 max-w-7xl mx-auto w-full">
        <RouterView v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </RouterView>
      </div>
    </main>
  </div>
</template>

<style>
/* Global Transition for Route View */
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
