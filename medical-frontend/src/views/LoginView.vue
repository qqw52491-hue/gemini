<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { User, Lock } from '@element-plus/icons-vue'

const router = useRouter()
const authStore = useAuthStore()

const username = ref('admin')
const password = ref('password')
const loading = ref(false)
const errorMessage = ref('')

const handleLogin = async () => {
    loading.value = true
    errorMessage.value = ''
    
    const success = await authStore.login(username.value, password.value)
    
    if (success) {
        router.push('/')
    } else {
        errorMessage.value = '登录失败，请检查用户名或密码'
    }
    loading.value = false
}
</script>

<template>
  <div class="min-h-screen bg-gray-100 flex items-center justify-center">
    <div class="bg-white p-8 rounded-xl shadow-lg w-full max-w-md">
      <div class="text-center mb-8">
        <h1 class="text-3xl font-bold text-gray-800">医疗系统登录</h1>
        <p class="text-gray-500 mt-2">请输入您的账号密码</p>
      </div>

      <el-form @submit.prevent>
        <el-form-item>
            <el-input 
                v-model="username" 
                placeholder="用户名" 
                :prefix-icon="User"
                size="large"
            />
        </el-form-item>
        
        <el-form-item>
            <el-input 
                v-model="password" 
                type="password" 
                placeholder="密码" 
                :prefix-icon="Lock"
                size="large"
                show-password
                @keyup.enter="handleLogin"
            />
        </el-form-item>

        <div v-if="errorMessage" class="text-red-500 text-sm mb-4">{{ errorMessage }}</div>

        <el-button 
            type="primary" 
            class="w-full !py-5 !text-lg !rounded-lg" 
            :loading="loading"
            @click="handleLogin"
        >
            登 录
        </el-button>
      </el-form>
      
      <div class="mt-4 text-center text-gray-400 text-sm">
        默认账号: admin / password
      </div>
    </div>
  </div>
</template>
