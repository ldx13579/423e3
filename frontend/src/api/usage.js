import request from '@/utils/request'

export function getUsageList(params) {
  return request({
    url: '/usage',
    method: 'get',
    params
  })
}

export function getUsage(id) {
  return request({
    url: `/usage/${id}`,
    method: 'get'
  })
}

export function checkIn(data) {
  return request({
    url: '/usage/check-in',
    method: 'post',
    data
  })
}

export function checkOut(id, data) {
  return request({
    url: `/usage/check-out/${id}`,
    method: 'post',
    data
  })
}

export function getActiveUsage(deviceId) {
  return request({
    url: `/usage/device/${deviceId}/active`,
    method: 'get'
  })
}
