import request from '@/utils/request'

export function getBorrowingList(params) {
  return request({
    url: '/borrowings',
    method: 'get',
    params
  })
}

export function getBorrowing(id) {
  return request({
    url: `/borrowings/${id}`,
    method: 'get'
  })
}

export function createBorrowing(data) {
  return request({
    url: '/borrowings',
    method: 'post',
    data
  })
}

export function approveBorrowing(id) {
  return request({
    url: `/borrowings/${id}/approve`,
    method: 'put'
  })
}

export function rejectBorrowing(id, reason) {
  return request({
    url: `/borrowings/${id}/reject`,
    method: 'put',
    data: { reason }
  })
}

export function borrowDevice(id) {
  return request({
    url: `/borrowings/${id}/borrow`,
    method: 'put'
  })
}

export function returnDevice(id, data) {
  return request({
    url: `/borrowings/${id}/return`,
    method: 'put',
    data
  })
}

export function cancelBorrowing(id) {
  return request({
    url: `/borrowings/${id}/cancel`,
    method: 'put'
  })
}
