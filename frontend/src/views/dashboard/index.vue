<template>
  <div class="dashboard">
    <el-row :gutter="20">
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-icon blue">
              <el-icon :size="30"><Monitor /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.totalDevices }}</div>
              <div class="stat-label">设备总数</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-icon green">
              <el-icon :size="30"><CircleCheck /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.availableDevices }}</div>
              <div class="stat-label">可用设备</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-icon orange">
              <el-icon :size="30"><Calendar /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.pendingReservations }}</div>
              <div class="stat-label">待审批预约</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-icon red">
              <el-icon :size="30"><Warning /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.overdueBorrowings }}</div>
              <div class="stat-label">逾期借用</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px">
      <el-col :span="12">
        <el-card shadow="hover">
          <template #header>
            <span>快捷操作</span>
          </template>
          <el-row :gutter="20">
            <el-col :span="8">
              <div class="quick-action" @click="$router.push('/devices')">
                <el-icon :size="40" color="#409EFF"><Monitor /></el-icon>
                <span>设备管理</span>
              </div>
            </el-col>
            <el-col :span="8">
              <div class="quick-action" @click="$router.push('/reservations')">
                <el-icon :size="40" color="#67C23A"><Calendar /></el-icon>
                <span>预约管理</span>
              </div>
            </el-col>
            <el-col :span="8">
              <div class="quick-action" @click="$router.push('/usage')">
                <el-icon :size="40" color="#E6A23C"><Document /></el-icon>
                <span>使用登记</span>
              </div>
            </el-col>
          </el-row>
          <el-row :gutter="20" style="margin-top: 20px">
            <el-col :span="8">
              <div class="quick-action" @click="$router.push('/maintenance')">
                <el-icon :size="40" color="#F56C6C"><Tools /></el-icon>
                <span>维修保养</span>
              </div>
            </el-col>
            <el-col :span="8">
              <div class="quick-action" @click="$router.push('/borrowings')">
                <el-icon :size="40" color="#909399"><Box /></el-icon>
                <span>借用管理</span>
              </div>
            </el-col>
          </el-row>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="hover">
          <template #header>
            <span>系统说明</span>
          </template>
          <div class="system-info">
            <el-descriptions :column="1" border>
              <el-descriptions-item label="当前用户">
                {{ userStore.user?.name || userStore.user?.username }}
              </el-descriptions-item>
              <el-descriptions-item label="用户角色">
                <el-tag v-for="role in userRoles" :key="role" style="margin-right: 5px">
                  {{ roleName(role) }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="系统功能">
                <ul>
                  <li>设备档案管理</li>
                  <li>设备预约审批</li>
                  <li>设备使用登记</li>
                  <li>维修保养提醒</li>
                  <li>借用归还管理</li>
                </ul>
              </el-descriptions-item>
            </el-descriptions>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useUserStore } from '@/stores/user'
import { getDeviceList, getAvailableDevices } from '@/api/device'
import { getReservationList } from '@/api/reservation'
import { getBorrowingList } from '@/api/borrowing'

const userStore = useUserStore()

const stats = ref({
  totalDevices: 0,
  availableDevices: 0,
  pendingReservations: 0,
  overdueBorrowings: 0
})

const userRoles = computed(() => {
  return userStore.user?.roles?.map(r => r.name) || []
})

const roleName = (name) => {
  const map = {
    'ADMIN': '系统管理员',
    'MANAGER': '设备管理员',
    'USER': '普通用户'
  }
  return map[name] || name
}

const loadStats = async () => {
  try {
    const [devicesRes, availableRes, reservationsRes, borrowingsRes] = await Promise.all([
      getDeviceList({ page: 0, size: 1 }),
      getAvailableDevices(),
      getReservationList({ page: 0, size: 1, status: 'PENDING' }),
      getBorrowingList({ page: 0, size: 1, status: 'OVERDUE' })
    ])
    
    stats.value.totalDevices = devicesRes.data?.totalElements || 0
    stats.value.availableDevices = availableRes.data?.length || 0
    stats.value.pendingReservations = reservationsRes.data?.totalElements || 0
    stats.value.overdueBorrowings = borrowingsRes.data?.totalElements || 0
  } catch (e) {
    console.error('加载统计数据失败', e)
  }
}

onMounted(() => {
  loadStats()
})
</script>

<style scoped>
.dashboard {
  padding: 0;
}

.stat-card {
  cursor: pointer;
}

.stat-content {
  display: flex;
  align-items: center;
  gap: 20px;
}

.stat-icon {
  width: 60px;
  height: 60px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
}

.stat-icon.blue {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.stat-icon.green {
  background: linear-gradient(135deg, #11998e 0%, #38ef7d 100%);
}

.stat-icon.orange {
  background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%);
}

.stat-icon.red {
  background: linear-gradient(135deg, #fa709a 0%, #fee140 100%);
}

.stat-value {
  font-size: 28px;
  font-weight: bold;
  color: #303133;
}

.stat-label {
  font-size: 14px;
  color: #909399;
  margin-top: 5px;
}

.quick-action {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 20px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.3s;
}

.quick-action:hover {
  background: #f5f7fa;
}

.system-info ul {
  margin: 0;
  padding-left: 20px;
}

.system-info li {
  line-height: 1.8;
}
</style>
