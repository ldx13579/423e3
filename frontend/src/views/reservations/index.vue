<template>
  <div class="reservations-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>预约列表</span>
          <el-button type="primary" @click="handleAdd">
            <el-icon><Plus /></el-icon>
            新建预约
          </el-button>
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item label="预约状态">
          <el-select v-model="searchForm.status" placeholder="请选择状态" clearable>
            <el-option label="待审批" value="PENDING" />
            <el-option label="已批准" value="APPROVED" />
            <el-option label="已拒绝" value="REJECTED" />
            <el-option label="已取消" value="CANCELLED" />
            <el-option label="已完成" value="COMPLETED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="reservationList" v-loading="loading" stripe>
        <el-table-column prop="device.name" label="设备名称" min-width="120" />
        <el-table-column prop="user.name" label="预约人" width="100" />
        <el-table-column prop="startTime" label="开始时间" width="180">
          <template #default="scope">
            {{ formatTime(scope.row.startTime) }}
          </template>
        </el-table-column>
        <el-table-column prop="endTime" label="结束时间" width="180">
          <template #default="scope">
            {{ formatTime(scope.row.endTime) }}
          </template>
        </el-table-column>
        <el-table-column prop="purpose" label="用途" min-width="150" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="getStatusType(scope.row.status)">
              {{ getStatusName(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="scope">
            <template v-if="scope.row.status === 'PENDING' && isAdminOrManager">
              <el-button link type="success" @click="handleApprove(scope.row)">批准</el-button>
              <el-button link type="danger" @click="handleReject(scope.row)">拒绝</el-button>
            </template>
            <template v-if="scope.row.status === 'PENDING' || scope.row.status === 'APPROVED'">
              <el-button link type="warning" @click="handleCancel(scope.row)">取消</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="pagination.page"
        v-model:page-size="pagination.size"
        :page-sizes="[10, 20, 50]"
        :total="pagination.total"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="loadData"
        @current-change="loadData"
      />
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      title="新建预约"
      width="500px"
      :close-on-click-modal="false"
    >
      <el-form
        ref="reservationFormRef"
        :model="reservationForm"
        :rules="reservationRules"
        label-width="100px"
      >
        <el-form-item label="选择设备" prop="deviceId">
          <el-select
            v-model="reservationForm.deviceId"
            placeholder="请选择设备"
            style="width: 100%"
            filterable
          >
            <el-option
              v-for="device in availableDevices"
              :key="device.id"
              :label="`${device.name} (${device.deviceCode})`"
              :value="device.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="开始时间" prop="startTime">
          <el-date-picker
            v-model="reservationForm.startTime"
            type="datetime"
            placeholder="选择开始时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="结束时间" prop="endTime">
          <el-date-picker
            v-model="reservationForm.endTime"
            type="datetime"
            placeholder="选择结束时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="用途" prop="purpose">
          <el-input
            v-model="reservationForm.purpose"
            type="textarea"
            placeholder="请输入预约用途"
            :rows="3"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">
          确定
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="rejectVisible" title="拒绝原因" width="400px">
      <el-input
        v-model="rejectReason"
        type="textarea"
        placeholder="请输入拒绝原因"
        :rows="3"
      />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmReject">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useUserStore } from '@/stores/user'
import { getReservationList, createReservation, approveReservation, rejectReservation, cancelReservation } from '@/api/reservation'
import { getAvailableDevices } from '@/api/device'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'

const userStore = useUserStore()

const isAdminOrManager = computed(() => 
  userStore.user?.roles?.some(r => r.name === 'ADMIN' || r.name === 'MANAGER')
)

const loading = ref(false)
const submitLoading = ref(false)
const reservationList = ref([])
const availableDevices = ref([])
const dialogVisible = ref(false)
const rejectVisible = ref(false)
const currentReservation = ref(null)
const rejectReason = ref('')

const searchForm = reactive({
  status: ''
})

const pagination = reactive({
  page: 1,
  size: 10,
  total: 0
})

const reservationForm = reactive({
  deviceId: null,
  startTime: '',
  endTime: '',
  purpose: ''
})

const reservationRules = {
  deviceId: [{ required: true, message: '请选择设备', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
  purpose: [{ required: true, message: '请输入用途', trigger: 'blur' }]
}

const getStatusType = (status) => {
  const map = {
    'PENDING': 'warning',
    'APPROVED': 'success',
    'REJECTED': 'danger',
    'CANCELLED': 'info',
    'COMPLETED': ''
  }
  return map[status] || 'info'
}

const getStatusName = (status) => {
  const map = {
    'PENDING': '待审批',
    'APPROVED': '已批准',
    'REJECTED': '已拒绝',
    'CANCELLED': '已取消',
    'COMPLETED': '已完成'
  }
  return map[status] || status
}

const formatTime = (time) => {
  return dayjs(time).format('YYYY-MM-DD HH:mm')
}

const loadData = async () => {
  loading.value = true
  try {
    const params = {
      page: pagination.page - 1,
      size: pagination.size,
      ...searchForm
    }
    if (!params.status) delete params.status
    
    const res = await getReservationList(params)
    if (res.code === 200) {
      reservationList.value = res.data.content
      pagination.total = res.data.totalElements
    }
  } finally {
    loading.value = false
  }
}

const loadAvailableDevices = async () => {
  const res = await getAvailableDevices()
  if (res.code === 200) {
    availableDevices.value = res.data
  }
}

const handleSearch = () => {
  pagination.page = 1
  loadData()
}

const handleReset = () => {
  searchForm.status = ''
  pagination.page = 1
  loadData()
}

const resetForm = () => {
  reservationForm.deviceId = null
  reservationForm.startTime = ''
  reservationForm.endTime = ''
  reservationForm.purpose = ''
}

const handleAdd = () => {
  resetForm()
  loadAvailableDevices()
  dialogVisible.value = true
}

const handleApprove = (row) => {
  ElMessageBox.confirm('确定要批准该预约吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'success'
  }).then(async () => {
    const res = await approveReservation(row.id)
    if (res.code === 200) {
      ElMessage.success('已批准')
      loadData()
    }
  }).catch(() => {})
}

const handleReject = (row) => {
  currentReservation.value = row
  rejectReason.value = ''
  rejectVisible.value = true
}

const confirmReject = async () => {
  if (!rejectReason.value.trim()) {
    ElMessage.warning('请输入拒绝原因')
    return
  }
  const res = await rejectReservation(currentReservation.value.id, rejectReason.value)
  if (res.code === 200) {
    ElMessage.success('已拒绝')
    rejectVisible.value = false
    loadData()
  }
}

const handleCancel = (row) => {
  ElMessageBox.confirm('确定要取消该预约吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    const res = await cancelReservation(row.id)
    if (res.code === 200) {
      ElMessage.success('已取消')
      loadData()
    }
  }).catch(() => {})
}

const handleSubmit = async () => {
  submitLoading.value = true
  try {
    const data = {
      ...reservationForm,
      startTime: dayjs(reservationForm.startTime).toISOString(),
      endTime: dayjs(reservationForm.endTime).toISOString()
    }
    
    const res = await createReservation(data)
    if (res.code === 200) {
      ElMessage.success('预约成功')
      dialogVisible.value = false
      loadData()
    }
  } finally {
    submitLoading.value = false
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.reservations-page {
  padding: 0;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.search-form {
  margin-bottom: 20px;
}
</style>
