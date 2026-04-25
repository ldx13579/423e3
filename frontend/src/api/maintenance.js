import request from '@/utils/request'

export function getMaintenanceList(params) {
  return request({
    url: '/maintenance',
    method: 'get',
    params
  })
}

export function getMaintenance(id) {
  return request({
    url: `/maintenance/${id}`,
    method: 'get'
  })
}

export function getMaintenanceByDevice(deviceId) {
  return request({
    url: `/maintenance/device/${deviceId}`,
    method: 'get'
  })
}

export function createMaintenance(data) {
  return request({
    url: '/maintenance',
    method: 'post',
    data
  })
}

export function updateMaintenance(id, data) {
  return request({
    url: `/maintenance/${id}`,
    method: 'put',
    data
  })
}

export function startMaintenance(id) {
  return request({
    url: `/maintenance/${id}/start`,
    method: 'put'
  })
}

export function completeMaintenance(id, data) {
  return request({
    url: `/maintenance/${id}/complete`,
    method: 'put',
    data
  })
}

export function cancelMaintenance(id, reason) {
  return request({
    url: `/maintenance/${id}/cancel`,
    method: 'put',
    data: { reason }
  })
}
