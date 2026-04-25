import request from '@/utils/request'

export function getDeviceList(params) {
  return request({
    url: '/devices',
    method: 'get',
    params
  })
}

export function getDevice(id) {
  return request({
    url: `/devices/${id}`,
    method: 'get'
  })
}

export function createDevice(data) {
  return request({
    url: '/devices',
    method: 'post',
    data
  })
}

export function updateDevice(id, data) {
  return request({
    url: `/devices/${id}`,
    method: 'put',
    data
  })
}

export function deleteDevice(id) {
  return request({
    url: `/devices/${id}`,
    method: 'delete'
  })
}

export function updateDeviceStatus(id, status) {
  return request({
    url: `/devices/${id}/status`,
    method: 'put',
    params: { status }
  })
}

export function getAvailableDevices() {
  return request({
    url: '/devices/available',
    method: 'get'
  })
}
