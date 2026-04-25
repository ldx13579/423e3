import { defineStore } from 'pinia'
import { login, getUserInfo } from '@/api/auth'
import { getUnreadCount } from '@/api/notification'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    user: null,
    unreadCount: 0
  }),

  actions: {
    async login(username, password) {
      const res = await login({ username, password })
      if (res.code === 200) {
        this.token = res.data.token
        localStorage.setItem('token', res.data.token)
        await this.getUserInfo()
        return true
      }
      return false
    },

    async getUserInfo() {
      const res = await getUserInfo()
      if (res.code === 200) {
        this.user = res.data
        await this.fetchUnreadCount()
      }
    },

    async fetchUnreadCount() {
      const res = await getUnreadCount()
      if (res.code === 200) {
        this.unreadCount = res.data.count
      }
    },

    logout() {
      this.token = ''
      this.user = null
      this.unreadCount = 0
      localStorage.removeItem('token')
    }
  }
})
