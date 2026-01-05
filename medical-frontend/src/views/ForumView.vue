<template>
  <div class="forum-container p-6 bg-gradient-to-br from-gray-50 to-gray-100 min-h-screen">
    <div class="max-w-6xl mx-auto">
      <h1 class="text-3xl font-bold mb-8 text-gray-800 flex items-center gap-3">
        <span>💬</span> 学习交流论坛
      </h1>

      <!-- Student View -->
      <div v-if="auth.role === 'student'" class="student-view grid grid-cols-1 md:grid-cols-3 gap-8">
        <!-- Left: Create Post -->
        <div class="md:col-span-1">
          <div class="bg-white rounded-xl shadow-lg p-6 sticky top-6 border border-gray-100/50 backdrop-blur-sm">
            <h2 class="text-xl font-semibold mb-4 text-indigo-600">发布求助 / 分享</h2>
            <el-form @submit.prevent="handleCreate">
              <el-form-item>
                <el-input v-model="newPost.title" placeholder="标题 (比如: Java 怎么学?)" class="mb-3" />
              </el-form-item>
              <el-form-item>
                <el-input
                  v-model="newPost.content"
                  type="textarea"
                  :rows="6"
                  placeholder="详细描述你的问题..."
                  resize="none"
                />
              </el-form-item>
              <el-button 
                type="primary" 
                class="w-full bg-indigo-600 hover:bg-indigo-700 border-none transition-all duration-300" 
                :loading="submitting" 
                @click="handleCreate"
              >
                发布帖子
              </el-button>
            </el-form>
          </div>
        </div>

        <!-- Right: My Posts List -->
        <div class="md:col-span-2 space-y-6">
          <div class="flex justify-between items-center">
            <h2 class="text-xl font-semibold text-gray-700">我的发布记录</h2>
            <span class="text-sm text-gray-500">共 {{ forum.totalMyPosts }} 条</span>
          </div>
          <div v-if="forum.isLoading && forum.myPosts.length === 0" class="text-center py-10">
            <el-icon class="is-loading text-indigo-500" size="40"><Loading /></el-icon>
            <p class="text-gray-400 mt-2 text-sm">加载中...</p>
          </div>
          <div v-else-if="forum.myPosts.length === 0" class="text-center text-gray-400 py-10 bg-white rounded-xl shadow-sm">
            暂无发布记录
          </div>
          <TransitionGroup name="list" tag="div" class="space-y-4">
            <div 
              v-for="post in forum.myPosts" 
              :key="post.id" 
              class="bg-white rounded-xl shadow-md p-6 border-l-4 transition-transform hover:-translate-y-1 duration-300"
              :class="{
                'border-yellow-400': post.status === 'PENDING',
                'border-green-500': post.status === 'APPROVED',
                'border-red-500': post.status === 'REJECTED'
              }"
            >
              <div class="flex justify-between items-start mb-2">
                <h3 class="text-lg font-bold text-gray-800">{{ post.title }}</h3>
                <span 
                  class="px-3 py-1 rounded-full text-xs font-bold uppercase tracking-wider"
                  :class="{
                    'bg-yellow-100 text-yellow-700': post.status === 'PENDING',
                    'bg-green-100 text-green-700': post.status === 'APPROVED',
                    'bg-red-100 text-red-700': post.status === 'REJECTED'
                  }"
                >
                  {{ formatStatus(post.status) }}
                </span>
              </div>
              <p class="text-gray-600 mb-4 whitespace-pre-wrap">{{ post.content }}</p>
              
              <!-- Teacher Feedback Area -->
              <div v-if="post.teacherComment" class="mt-4 bg-gray-50 rounded-lg p-4 border border-indigo-100">
                <div class="flex items-center gap-2 mb-1 text-indigo-600 font-semibold text-sm">
                  <span>👨‍🏫 老师回复:</span>
                </div>
                <p class="text-gray-700 text-sm italic">"{{ post.teacherComment }}"</p>
              </div>
              
              <div class="mt-3 text-xs text-gray-400 text-right">
                发布于: {{ new Date(post.createdAt).toLocaleString() }}
              </div>
            </div>
          </TransitionGroup>

          <!-- Load More Button for My Posts -->
          <div class="flex justify-center mt-6" v-if="forum.hasMoreMyPosts">
            <el-button 
              @click="loadMoreMyPosts"
              :loading="forum.isLoading"
              type="primary"
              plain
              class="px-8"
            >
              加载更多
            </el-button>
          </div>
          <div v-else-if="forum.myPosts.length > 0" class="text-center text-gray-400 text-sm py-4">
            没有更多了
          </div>
        </div>
      </div>

      <!-- Teacher View -->
      <div v-else-if="auth.role === 'teacher' || auth.role === 'admin'" class="teacher-view">
        <div class="bg-white rounded-xl shadow-lg p-6 min-h-[80vh]">
          <div class="flex justify-between items-center mb-6 border-b pb-4">
            <h2 class="text-2xl font-bold text-gray-800">学生帖子审核</h2>
            <div class="flex items-center gap-3">
              <span class="text-sm text-gray-500">共 {{ forum.totalPosts }} 条</span>
              <el-button @click="refreshAllPosts" :icon="Refresh" circle />
            </div>
          </div>

          <div class="grid grid-cols-1 gap-6">
            <div 
              v-for="post in forum.posts" 
              :key="post.id" 
              class="border rounded-xl p-5 hover:shadow-md transition-shadow bg-gray-50"
            >
              <!-- Header -->
              <div class="flex justify-between items-start mb-3">
                <div>
                  <h3 class="text-lg font-bold text-gray-900">{{ post.title }}</h3>
                  <p class="text-sm text-gray-500">作者: <span class="font-medium text-indigo-600">@{{ post.author }}</span></p>
                </div>
                <!-- Status Badge -->
                 <span 
                  class="px-3 py-1 rounded-full text-xs font-bold uppercase tracking-wider"
                  :class="{
                    'bg-yellow-100 text-yellow-700': post.status === 'PENDING',
                    'bg-green-100 text-green-700': post.status === 'APPROVED',
                    'bg-red-100 text-red-700': post.status === 'REJECTED'
                  }"
                >
                  {{ formatStatus(post.status) }}
                </span>
              </div>

              <!-- Content -->
              <div class="bg-white p-4 rounded-lg border border-gray-200 mb-4 text-gray-700">
                {{ post.content }}
              </div>

              <!-- Action Area -->
              <div class="flex flex-col md:flex-row gap-4 items-start md:items-center bg-white p-4 rounded-lg border border-gray-100 shadow-sm">
                <div class="flex-1 w-full">
                  <el-input 
                    v-model="auditComments[post.id]" 
                    placeholder="输入评价/回复..." 
                    class="w-full"
                  >
                    <template #prefix>📝</template>
                  </el-input>
                </div>
                <div class="flex gap-2 shrink-0">
                  <el-button 
                    type="success" 
                    plain 
                    @click="handleAudit(post.id, 'APPROVED')"
                    :disabled="post.status === 'APPROVED'"
                  >
                    通过 ✅
                  </el-button>
                  <el-button 
                    type="danger" 
                    plain 
                    @click="handleAudit(post.id, 'REJECTED')"
                    :disabled="post.status === 'REJECTED'"
                  >
                    驳回 ❌
                  </el-button>
                </div>
              </div>
            </div>
          </div>
          
          <!-- Load More Button for All Posts -->
          <div class="flex justify-center mt-8" v-if="forum.hasMorePosts">
            <el-button 
              @click="loadMoreAllPosts"
              :loading="forum.isLoading"
              type="primary"
              plain
              class="px-8"
            >
              加载更多
            </el-button>
          </div>
          <div v-else-if="forum.posts.length > 0" class="text-center text-gray-400 text-sm py-4">
            没有更多了
          </div>

        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, reactive } from 'vue'
import { useAuthStore } from '../stores/auth'
import { useForumStore } from '../stores/forum'
import { ElMessage } from 'element-plus'
import { Refresh, Loading } from '@element-plus/icons-vue'

const auth = useAuthStore()
const forum = useForumStore()

const newPost = reactive({
  title: '',
  content: ''
})
const submitting = ref(false)
const auditComments = reactive<Record<number, string>>({})

function formatStatus(status: string) {
  switch(status) {
    case 'PENDING': return '待审核'
    case 'APPROVED': return '已发布'
    case 'REJECTED': return '需修改'
    default: return status
  }
}

async function handleCreate() {
  if (!newPost.title || !newPost.content) {
    ElMessage.warning('请填写完整')
    return
  }
  submitting.value = true
  const success = await forum.createPost(newPost.title, newPost.content)
  if (success) {
    ElMessage.success('发布成功，等待老师审核')
    newPost.title = ''
    newPost.content = ''
    // Refresh my posts from the beginning
    forum.fetchMyPosts(null, 10)
  } else {
    ElMessage.error('发布失败')
  }
  submitting.value = false
}

async function handleAudit(id: number, status: string) {
  const comment = auditComments[id] || ''
  if (status === 'REJECTED' && !comment) {
     ElMessage.warning('驳回时请填写原因')
     return
  }
  
  const success = await forum.auditPost(id, status, comment)
  if (success) {
    ElMessage.success('审核完成')
  } else {
    ElMessage.error('操作失败')
  }
}

// Cursor-based Load More
function loadMoreMyPosts() {
  forum.fetchMyPosts(forum.nextMyPostsCursor, 10)
}

function loadMoreAllPosts() {
  forum.fetchAllPosts(forum.nextPostsCursor, 10)
}

function refreshAllPosts() {
  forum.fetchAllPosts(null, 10)
}

onMounted(() => {
  if (auth.role === 'student') {
    forum.fetchMyPosts(null, 10)
  } else {
    // Teacher
    forum.fetchAllPosts(null, 10)
  }
})
</script>

<style scoped>
.list-enter-active,
.list-leave-active {
  transition: all 0.4s ease;
}
.list-enter-from,
.list-leave-to {
  opacity: 0;
  transform: translateY(20px);
}
</style>
