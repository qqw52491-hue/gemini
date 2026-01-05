<template>
  <div class="user-management p-6">
    <div class="flex justify-between items-center mb-6">
      <h1 class="text-2xl font-bold text-gray-800 flex items-center gap-2">
        <el-icon><User /></el-icon> 用户账号管理
      </h1>
      <el-button type="primary" :icon="Plus" @click="openUserDialog">添加新账号</el-button>
    </div>

    <!-- Filters -->
    <div class="mb-6 bg-white p-4 rounded-lg shadow-sm border border-gray-100 flex gap-4">
      <el-radio-group v-model="roleFilter" @change="fetchUsers">
        <el-radio-button label="all">全部</el-radio-button>
        <el-radio-button label="student">学生 (Student)</el-radio-button>
        <el-radio-button label="teacher">老师 (Teacher)</el-radio-button>
        <el-radio-button label="admin">管理员 (Admin)</el-radio-button>
      </el-radio-group>
    </div>

    <!-- User Table -->
    <div class="bg-white rounded-xl shadow-sm border border-gray-100 overflow-hidden">
      <el-table :data="filteredUsers" style="width: 100%" v-loading="loadingUsers" stripe>
        <el-table-column prop="id" label="ID" width="80" sortable />
        <el-table-column prop="username" label="用户名">
            <template #default="{ row }">
                <span class="font-medium text-gray-700">{{ row.username }}</span>
                <el-tag v-if="row.username === auth.username" size="small" type="info" class="ml-2">你自己</el-tag>
            </template>
        </el-table-column>
        <el-table-column prop="role" label="角色">
          <template #default="{ row }">
            <el-tag :type="getRoleTagType(row.role)" effect="light" round>
              {{ formatRole(row.role) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" align="right">
          <template #default="{ row }">
             <div v-if="row.username !== 'admin' || auth.username === 'admin'">
                <el-button link type="primary" size="small" @click="handleResetPassword(row)">重置密码</el-button>
                <!-- Prevent deleting yourself or the main admin if you are not main admin (logic simplified) -->
                <el-button 
                    link 
                    type="danger" 
                    size="small" 
                    :disabled="row.username === auth.username"
                    @click="handleDelete(row)"
                >
                    删除
                </el-button>
             </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- Add User Dialog -->
    <el-dialog v-model="showAddUserDialog" title="添加新账号" width="450px" destroy-on-close>
      <el-form :model="newUser" label-width="100px" class="mt-4">
        <el-form-item label="用户名" required>
          <el-input v-model="newUser.username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="初始密码" required>
          <el-input v-model="newUser.password" type="password" show-password placeholder="请输入密码" />
        </el-form-item>
        <el-form-item label="账号角色" required>
          <el-select v-model="newUser.role" placeholder="请选择角色" class="w-full">
            <el-option label="学生 (Student)" value="student" />
            <el-option label="老师 (Teacher)" value="teacher" />
            <el-option label="管理员 (Admin)" value="admin" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="showAddUserDialog = false">取消</el-button>
          <el-button type="primary" @click="handleAddUser" :loading="creatingUser">创建账号</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { Plus, User } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import http from '../utils/http'
import { ElMessage, ElMessageBox } from 'element-plus'

const auth = useAuthStore()

interface UserData {
    id: number;
    username: string;
    role: string;
}

const users = ref<UserData[]>([])
const loadingUsers = ref(false)
const showAddUserDialog = ref(false)
const creatingUser = ref(false)
const roleFilter = ref('all')

const newUser = reactive({
  username: '',
  password: '',
  role: 'student' // default
})

const filteredUsers = computed(() => {
    if (roleFilter.value === 'all') return users.value
    return users.value.filter(u => u.role === roleFilter.value)
})

function getRoleTagType(role: string) {
    switch(role) {
        case 'admin': return 'danger'
        case 'teacher': return 'warning'
        case 'student': return 'success'
        default: return 'info'
    }
}

function formatRole(role: string) {
    switch(role) {
        case 'admin': return '管理员'
        case 'teacher': return '老师'
        case 'student': return '学生'
        default: return role
    }
}

async function fetchUsers() {
  loadingUsers.value = true
  try {
    const res = await http.get('/api/auth/users')
    users.value = res.data
  } catch (e) {
    console.error(e)
    ElMessage.error('无法获取用户列表')
  } finally {
    loadingUsers.value = false
  }
}

function openUserDialog() {
    // If filter is specific (not 'all'), use it as default for new user
    if (roleFilter.value !== 'all') {
        newUser.role = roleFilter.value
    } else {
        newUser.role = 'student' // Default fallback
    }
    showAddUserDialog.value = true
}

async function handleAddUser() {
  if (!newUser.username || !newUser.password) {
    ElMessage.warning('请填写完整信息')
    return
  }
  creatingUser.value = true
  try {
    await http.post('/api/auth/register', newUser)
    ElMessage.success('用户添加成功')
    showAddUserDialog.value = false
    newUser.username = ''
    newUser.password = ''
    // Reset to default
    newUser.role = 'student'
    fetchUsers()
  } catch (e: any) {
    // Check if backend returns specific message
    const msg = e.response?.data?.message || '添加失败 (可能用户名已存在)'
    ElMessage.error(msg)
  } finally {
    creatingUser.value = false
  }
}

function handleResetPassword(row: UserData) {
    ElMessage.info('重置密码功能开发中...')
}

function handleDelete(row: UserData) {
     ElMessageBox.confirm(
    `确定要删除用户 "${row.username}" 吗?`,
    '警告',
    {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    }
  )
    .then(async () => {
      // Backend needs delete endpoint, mocking frontend removal for now or implementing backend
      // Let's just show a message since I haven't exposed DELETE /api/auth/users/{id} yet
      ElMessage.warning('后端删除接口尚未开放，请稍候')
      // If you added delete endpoint, call it here
    })
    .catch(() => {})
}

onMounted(() => {
  fetchUsers()
})
</script>
