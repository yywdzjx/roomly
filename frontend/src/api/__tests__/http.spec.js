import { describe, expect, it } from 'vitest'
import { normalizeError } from '../http.js'

describe('normalizeError', () => {
  it('把 Problem Details 响应归一化为含 code、detail 的错误对象', () => {
    const normalized = normalizeError({
      response: {
        status: 409,
        data: {
          type: 'about:blank',
          title: 'Conflict',
          status: 409,
          detail: '会议室名称已存在',
          instance: '/api/rooms',
          code: 'ROOM_NAME_DUPLICATE'
        }
      }
    })

    expect(normalized).toEqual({
      status: 409,
      code: 'ROOM_NAME_DUPLICATE',
      detail: '会议室名称已存在',
      fields: {},
      conflicts: []
    })
  })

  it('保留 fields 字段错误与 conflicts 冲突时段', () => {
    const conflicts = [
      { startTime: '2026-12-29T09:00:00', endTime: '2026-12-29T10:00:00' }
    ]
    const normalized = normalizeError({
      response: {
        status: 400,
        data: {
          detail: '请求参数校验失败',
          code: 'VALIDATION_FAILED',
          fields: { name: '名称不能为空' },
          conflicts
        }
      }
    })

    expect(normalized.status).toBe(400)
    expect(normalized.code).toBe('VALIDATION_FAILED')
    expect(normalized.fields).toEqual({ name: '名称不能为空' })
    expect(normalized.conflicts).toEqual(conflicts)
  })

  it('缺少 detail 时回退到 title，再回退到默认文案', () => {
    expect(
      normalizeError({ response: { status: 404, data: { title: 'Not Found' } } }).detail
    ).toBe('Not Found')
    expect(
      normalizeError({ response: { status: 500, data: 'oops' } }).detail
    ).toBe('请求失败')
  })

  it('没有响应时归为网络错误', () => {
    expect(normalizeError(new Error('Network Error'))).toMatchObject({
      status: 0,
      code: 'NETWORK_ERROR'
    })
  })
})
