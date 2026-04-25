import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '首页', icon: 'HomeFilled' }
      },
      {
        path: 'devices',
        name: 'Devices',
        component: () => import('@/views/devices/index.vue'),
        meta: { title: '设备管理', icon: 'Monitor' }
      },
      {
        path: 'reservations',
        name: 'Reservations',
        component: () => import('@/views/reservations/index.vue'),
        meta: { title: '预约管理', icon: 'Calendar' }
      },
      {
        path: 'usage',
        name: 'Usage',
        component: () => import('@/views/usage/index.vue'),
        meta: { title: '使用登记', icon: 'Document' }
      },
      {
        path: 'maintenance',
        name: 'Maintenance',
        component: () => import('@/views/maintenance/index.vue'),
        meta: { title: '维修保养', icon: 'Tools' }
      },
      {
        path: 'borrowings',
        name: 'Borrowings',
        component: () => import('@/views/borrowings/index.vue'),
        meta: { title: '借用管理', icon: 'Box' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to, from, next) => {
  document.title = to.meta.title ? `${to.meta.title} - 实验室设备管理系统` : '实验室设备管理系统'
  
  const userStore = useUserStore()
  const token = localStorage.getItem('token')
  
  if (to.path === '/login') {
    if (token) {
      next('/')
    } else {
      next()
    }
  } else {
    if (token) {
      if (!userStore.user) {
        await userStore.getUserInfo()
      }
      next()
    } else {
      next('/login')
    }
  }
})

export default router
