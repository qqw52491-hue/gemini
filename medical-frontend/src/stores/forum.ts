import { defineStore } from 'pinia'
import { ref } from 'vue'
import http from '../utils/http'
import { useAuthStore } from './auth'

export interface ForumPost {
    id: number
    title: string
    content: string
    author: string
    status: 'PENDING' | 'APPROVED' | 'REJECTED'
    teacherComment?: string
    createdAt: string
}

export const useForumStore = defineStore('forum', () => {
    const posts = ref<ForumPost[]>([])
    const myPosts = ref<ForumPost[]>([])
    const totalPosts = ref(0)
    const totalMyPosts = ref(0)
    const nextPostsCursor = ref<number | null>(null)
    const nextMyPostsCursor = ref<number | null>(null)
    const hasMorePosts = ref(true)
    const hasMoreMyPosts = ref(true)
    const isLoading = ref(false)

    async function fetchAllPosts(cursor: number | null = null, size = 10) {
        isLoading.value = true
        try {
            const params: any = { size }
            if (cursor !== null) {
                params.cursor = cursor
            }
            const res = await http.get('/api/forum/all', { params })

            if (cursor === null) {
                // Refresh: Replace list
                posts.value = res.data.list
            } else {
                // Load More: Append list
                posts.value = [...posts.value, ...res.data.list]
            }

            totalPosts.value = res.data.total
            nextPostsCursor.value = res.data.nextCursor
            hasMorePosts.value = res.data.hasMore
        } catch (e) {
            console.error(e)
        } finally {
            isLoading.value = false
        }
    }

    async function fetchMyPosts(cursor: number | null = null, size = 10) {
        isLoading.value = true
        const auth = useAuthStore()
        try {
            const params: any = { author: auth.username, size }
            if (cursor !== null) {
                params.cursor = cursor
            }
            const res = await http.get('/api/forum/my', { params })

            if (cursor === null) {
                myPosts.value = res.data.list
            } else {
                myPosts.value = [...myPosts.value, ...res.data.list]
            }

            totalMyPosts.value = res.data.total
            nextMyPostsCursor.value = res.data.nextCursor
            hasMoreMyPosts.value = res.data.hasMore
        } catch (e) {
            console.error(e)
        } finally {
            isLoading.value = false
        }
    }

    async function createPost(title: string, content: string) {
        const auth = useAuthStore()
        try {
            // Simple UUID generator for idempotency
            const requestId = 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
                var r = Math.random() * 16 | 0, v = c == 'x' ? r : (r & 0x3 | 0x8);
                return v.toString(16);
            });
            await http.post('/api/forum/create', { title, content, author: auth.username, requestId })
            return true
        } catch (e) {
            console.error(e)
            return false
        }
    }

    async function auditPost(id: number, status: string, comment: string) {
        try {
            await http.put(`/api/forum/${id}/audit`, { status, comment })
            // Update local state to reflect change immediately
            const post = posts.value.find(p => p.id === id)
            if (post) {
                post.status = status as 'PENDING' | 'APPROVED' | 'REJECTED'
                post.teacherComment = comment
            }
            return true
        } catch (e) {
            console.error(e)
            return false
        }
    }

    return {
        posts, myPosts, totalPosts, totalMyPosts,
        nextPostsCursor, nextMyPostsCursor,
        hasMorePosts, hasMoreMyPosts,
        isLoading, fetchAllPosts, fetchMyPosts, createPost, auditPost
    }
})
