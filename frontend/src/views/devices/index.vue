<template>
  <div class="devices-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>设备列表</span>
          <el-button type="primary" @click="handleAdd" v-if="isAdminOrManager">
            <el-icon><Plus /></el-icon>
            新增设备
          </el-button>
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item label="设备名称">
          <el-input v-model="searchForm.name" placeholder="请输入设备名称" clearable />
        </el-form-item>
        <el-form-item label="设备编号">
          <el-input v-model="searchForm.deviceCode" placeholder="请输入设备编号" clearable />
        </el-form-item>
        <el-form-item label="设备状态">
          <el-select v-model="searchForm.status" placeholder="请选择状态" clearable>
            <el-option label="可用" value="AVAILABLE" />
            <el-option label="使用中" value="IN_USE" />
            <el-option label="已预约" value="RESERVED" />
            <el-option label="维修中" value="MAINTENANCE" />
            <el-option label="已借出" value="BORROWED" />
            <el-option label="损坏" value="DAMAGED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="deviceList" v-loading="loading" stripe>
        <el-table-column prop="name" label="设备名称" min-width="120" />
        <el-table-column prop="model" label="型号" min-width="100" />
        <el-table-column prop="deviceCode" label="设备编号" min-width="120" />
        <el-table-column prop="location" label="存放位置" min-width="120" />
        <el-table-column prop="category" label="设备类别" min-width="100" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="getStatusType(scope.row.status)">
              {{ getStatusName(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="累计使用" width="100">
          <template #default="scope">
            {{ formatUsageTime(scope.row.totalUsageMinutes) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="scope">
            <el-button link type="primary" @click="handleEdit(scope.row)">编辑</el-button>
            <el-button link type="primary" @click="handleView(scope.row)">详情</el-button>
            <el-button 
              link 
              type="danger" 
              @click="handleDelete(scope.row)"
              v-if="isAdmin"
            >
              删除
            </el-button>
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
      :title="dialogTitle"
      width="700px"
      :close-on-click-modal="false"
    >
      <el-form
        ref="deviceFormRef"
        :model="deviceForm"
        :rules="deviceRules"
        label-width="100px"
      >
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="设备名称" prop="name">
              <el-input v-model="deviceForm.name" placeholder="请输入设备名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="型号" prop="model">
              <el-input v-model="deviceForm.model" placeholder="请输入型号" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="设备编号" prop="deviceCode">
              <el-input v-model="deviceForm.deviceCode" placeholder="请输入设备编号" :disabled="isEdit" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="存放位置" prop="location">
              <el-input v-model="deviceForm.location" placeholder="请输入存放位置" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="设备类别" prop="category">
              <el-input v-model="deviceForm.category" placeholder="请输入设备类别" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="制造商" prop="manufacturer">
              <el-input v-model="deviceForm.manufacturer" placeholder="请输入制造商" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="购入日期" prop="purchaseDate">
              <el-date-picker
                v-model="deviceForm.purchaseDate"
                type="date"
                placeholder="请选择购入日期"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="价格" prop="price">
              <el-input-number
                v-model="deviceForm.price"
                :min="0"
                :precision="2"
                placeholder="请输入价格"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="规格参数" prop="specification">
              <el-input
                v-model="deviceForm.specification"
                type="textarea"
                placeholder="请输入规格参数"
                :rows="2"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="保养周期(天)" prop="maintenanceIntervalDays">
              <el-input-number
                v-model="deviceForm.maintenanceIntervalDays"
                :min="0"
                placeholder="请输入保养周期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">
          确定
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="设备详情" width="600px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="设备名称">{{ currentDevice.name }}</el-descriptions-item>
        <el-descriptions-item label="型号">{{ currentDevice.model }}</el-descriptions-item>
        <el-descriptions-item label="设备编号">{{ currentDevice.deviceCode }}</el-descriptions-item>
        <el-descriptions-item label="存放位置">{{ currentDevice.location }}</el-descriptions-item>
        <el-descriptions-item label="设备类别">{{ currentDevice.category }}</el-descriptions-item>
        <el-descriptions-item label="制造商">{{ currentDevice.manufacturer }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="getStatusType(currentDevice.status)">
            {{ getStatusName(currentDevice.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="价格">{{ currentDevice.price }}</el-descriptions-item>
        <el-descriptions-item label="规格参数" :span="2">{{ currentDevice.specification }}</el-descriptions-item>
        <el-descriptions-item label="累计使用">{{ formatUsageTime(currentDevice.totalUsageMinutes) }}</el-descriptions-item>
        <el-descriptions-item label="上次保养">{{ currentDevice.lastMaintenanceDate }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useUserStore } from '@/stores/user'
import { getDeviceList, createDevice, updateDevice, deleteDevice } from '@/api/device'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'

const userStore = useUserStore()

const isAdmin = computed(() => 
  userStore.user?.roles?.some(r => r.name === 'ADMIN')
)

const isAdminOrManager = computed(() => 
  userStore.user?.roles?.some(r => r.name === 'ADMIN' || r.name === 'MANAGER')
)

const loading = ref(false)
const submitLoading = ref(false)
const deviceList = ref([])
const dialogVisible = ref(false)
const detailVisible = ref(false)
const isEdit = ref(false)
const currentDevice = ref({})

const searchForm = reactive({
  name: '',
  deviceCode: '',
  status: ''
})

const pagination = reactive({
  page: 1,
  size: 10,
  total: 0
})

const deviceForm = reactive({
  id: null,
  name: '',
  model: '',
  deviceCode: '',
  location: '',
  category: '',
  manufacturer: '',
  specification: '',
  purchaseDate: '',
  price: 0,
  maintenanceIntervalDays: 30
})

const deviceRules = {
  name: [{ required: true, message: '请输入设备名称', trigger: 'blur' }],
  deviceCode: [{ required: true, message: '请输入设备编号', trigger: 'blur' }]
}

const dialogTitle = computed(() => isEdit.value ? '编辑设备' : '新增设备')

const getStatusType = (status) => {
  const map = {
    'AVAILABLE': 'success',
    'IN_USE': 'warning',
    'RESERVED': 'primary',
    'MAINTENANCE': 'info',
    'BORROWED': 'warning',
    'DAMAGED': 'danger'
  }
  return map[status] || 'info'
}

const getStatusName = (status) => {
  const map = {
    'AVAILABLE': '可用',
    'IN_USE': '使用中',
    'RESERVED': '已预约',
    'MAINTENANCE': '维修中',
    'BORROWED': '已借出',
    'DAMAGED': '损坏'
  }
  return map[status] || status
}

const formatUsageTime = (minutes) => {
  if (!minutes) return '0分钟'
  const hours = Math.floor(minutes / 60)
  const mins = minutes % 60
  if (hours > 0) {
    return `${hours}小时${mins}分钟`
  }
  return `${mins}分钟`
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
    
    const res = await getDeviceList(params)
    if (res.code === 200) {
      deviceList.value = res.data.content
      pagination.total = res.data.totalElements
    }
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  pagination.page = 1
  loadData()
}

const handleReset = () => {
  searchForm.name = ''
  searchForm.deviceCode = ''
  searchForm.status = ''
  pagination.page = 1
  loadData()
}

const resetForm = () => {
  deviceForm.id = null
  deviceForm.name = ''
  deviceForm.model = ''
  deviceForm.deviceCode = ''
  deviceForm.location = ''
  deviceForm.category = ''
  deviceForm.manufacturer = ''
  deviceForm.specification = ''
  deviceForm.purchaseDate = ''
  deviceForm.price = 0
  deviceForm.maintenanceIntervalDays = 30
}

const handleAdd = () => {
  isEdit.value = false
  resetForm()
  dialogVisible.value = true
}

const handleEdit = (row) => {
  isEdit.value = true
  Object.assign(deviceForm, row)
  if (row.purchaseDate) {
    deviceForm.purchaseDate = dayjs(row.purchaseDate).format('YYYY-MM-DD HH:mm:ss')
  }
  dialogVisible.value = true
}

const handleView = (row) => {
  currentDevice.value = row
  detailVisible.value = true
}

const handleDelete = (row) => {
  ElMessageBox.confirm('确定要删除该设备吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    const res = await deleteDevice(row.id)
    if (res.code === 200) {
      ElMessage.success('删除成功')
      loadData()
    }
  }).catch(() => {})
}

const handleSubmit = async () => {
  submitLoading.value = true
  try {
    const data = { ...deviceForm }
    if (data.purchaseDate) {
      data.purchaseDate = dayjs(data.purchaseDate).toDate()
    }
    
    let res
    if (isEdit.value) {
      res = await updateDevice(data.id, data)
    } else {
      res = await createDevice(data)
    }
    
    if (res.code === 200) {
      ElMessage.success(isEdit.value ? '更新成功' : '创建成功')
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
.devices-page {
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
