<template>
  <el-container style="height: 100vh">
    <el-aside width="220px" style="background-color: #304156">
      <div class="logo">
        <el-icon :size="24"><Monitor /></el-icon>
        <span>设备管理系统</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        background-color="#304156"
        text-color="#bfcbd9"
        active-text-color="#409EFF"
        router
      >
        <el-menu-item index="/dashboard">
          <el-icon><HomeFilled /></el-icon>
          <span>首页</span>
        </el-menu-item>
        <el-menu-item index="/devices">
          <el-icon><Monitor /></el-icon>
          <span>设备管理</span>
        </el-menu-item>
        <el-menu-item index="/reservations">
          <el-icon><Calendar /></el-icon>
          <span>预约管理</span>
        </el-menu-item>
        <el-menu-item index="/usage">
          <el-icon><Document /></el-icon>
          <span>使用登记</span>
        </el-menu-item>
        <el-menu-item index="/maintenance">
          <el-icon><Tools /></el-icon>
          <span>维修保养</span>
        </el-menu-item>
        <el-menu-item index="/borrowings">
          <el-icon><Box /></el-icon>
          <span>借用管理</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header style="text-align: right; font-size: 12px; border-bottom: 1px solid #eee">
        <div class="header-right">
          <el-badge :value="userStore.unreadCount" :hidden="userStore.unreadCount === 0" class="item">
            <el-button text @click="showNotifications">
              <el-icon :size="20"><Bell /></el-icon>
            </el-button>
          </el-badge>
          <span class="user-info">
            <el-icon><User /></el-icon>
            {{ userStore.user?.name || userStore.user?.username }}
          </span>
          <el-button text @click="handleLogout">
            <el-icon><SwitchButton /></el-icon>
            退出
          </el-button>
        </div>
      </el-header>

      <el-main style="background-color: #f0f2f5">
        <router-view />
      </el-main>
    </el-container>
  </el-container>

  <el-dialog v-model="notificationVisible" title="系统通知" width="500px">
    <el-table :data="notifications" v-loading="notificationLoading">
      <el-table-column prop="title" label="标题" />
      <el-table-column prop="message" label="内容" />
      <el-table-column prop="createdAt" label="时间" width="180">
        <template #default="scope">
          {{ formatTime(scope.row.createdAt) }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="80">
        <template #default="scope">
          <el-tag v-if="scope.row.isRead" type="info">已读</el-tag>
          <el-tag v-else type="danger">未读</el-tag>
        </template>
      </el-table-column>
    </el-table>
    <template #footer>
      <el-button @click="handleMarkAllRead">全部标为已读</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getNotifications, markAllAsRead } from '@/api/notification'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const activeMenu = computed(() => route.path)
const notificationVisible = ref(false)
const notificationLoading = ref(false)
const notifications = ref([])

const formatTime = (time) => {
  return dayjs(time).format('YYYY-MM-DD HH:mm:ss')
}

const showNotifications = async () => {
  notificationVisible.value = true
  notificationLoading.value = true
  try {
    const res = await getNotifications()
    if (res.code === 200) {
      notifications.value = res.data
    }
  } finally {
    notificationLoading.value = false
  }
}

const handleMarkAllRead = async () => {
  const res = await markAllAsRead()
  if (res.code === 200) {
    userStore.unreadCount = 0
    notifications.value.forEach(n => n.isRead = true)
    ElMessage.success('已全部标为已读')
  }
}

const handleLogout = () => {
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped>
.logo {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: #fff;
  font-size: 18px;
  font-weight: bold;
  border-bottom: 1px solid #3a4a5b;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 20px;
  height: 100%;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 14px;
  color: #606266;
}
</style>
