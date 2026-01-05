import { defineStore } from 'pinia'
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../utils/http'

export const useAuthStore = defineStore('auth', () => {
    const router = useRouter()
    const accessToken = ref(localStorage.getItem('accessToken') || '')
    const refreshToken = ref(localStorage.getItem('refreshToken') || '')
    const username = ref(localStorage.getItem('username') || '')
    const role = ref(localStorage.getItem('role') || 'student') // Default to student

    function setTokens(access: string, refresh: string) {
        accessToken.value = access
        refreshToken.value = refresh
        localStorage.setItem('accessToken', access)
        localStorage.setItem('refreshToken', refresh)
    }

    function setUser(name: string, userRole: string) {
        username.value = name
        role.value = userRole
        localStorage.setItem('username', name)
        localStorage.setItem('role', userRole)
    }

    async function login(user: string, pass: string) {
        try {
            const response = await http.post('/api/auth/login', { username: user, password: pass })
            setTokens(response.data.accessToken, response.data.refreshToken)
            // Backend returns role now: (user, role)
            // Adjust based on your AuthController update
            setUser(user, response.data.role || 'student')
            return true
        } catch (error) {
            console.error('Login failed', error)
            return false
        }
    }

    function logout() {
        accessToken.value = ''
        refreshToken.value = ''
        username.value = ''
        role.value = ''
        localStorage.removeItem('accessToken')
        localStorage.removeItem('refreshToken')
        localStorage.removeItem('username')
        localStorage.removeItem('role')
        window.location.href = '/login' // Force full reload or use router
    }

    return { accessToken, refreshToken, username, role, login, logout, setTokens }
})
