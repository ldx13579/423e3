import request from '@/utils/request'

export function getReservationList(params) {
  return request({
    url: '/reservations',
    method: 'get',
    params
  })
}

export function getReservation(id) {
  return request({
    url: `/reservations/${id}`,
    method: 'get'
  })
}

export function createReservation(data) {
  return request({
    url: '/reservations',
    method: 'post',
    data
  })
}

export function approveReservation(id) {
  return request({
    url: `/reservations/${id}/approve`,
    method: 'put'
  })
}

export function rejectReservation(id, reason) {
  return request({
    url: `/reservations/${id}/reject`,
    method: 'put',
    data: { reason }
  })
}

export function cancelReservation(id) {
  return request({
    url: `/reservations/${id}/cancel`,
    method: 'put'
  })
}
