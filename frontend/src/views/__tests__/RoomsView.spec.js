import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import Antd from 'ant-design-vue'

vi.mock('../../api/http.js', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn()
  },
  normalizeError: (error) => error
}))

import http from '../../api/http.js'
import RoomsView from '../RoomsView.vue'

const activeRoom = {
  id: 1,
  name: '3F-301',
  capacity: 8,
  location: '3F 东侧',
  description: '靠窗，有白板',
  active: true
}
const secondActiveRoom = {
  id: 2,
  name: '3F-302',
  capacity: 4,
  location: '3F 东侧',
  description: null,
  active: true
}
const inactiveRoom = {
  id: 3,
  name: '5F-501',
  capacity: 12,
  location: '5F 中庭',
  description: null,
  active: false
}

function mountView() {
  return mount(RoomsView, { global: { plugins: [Antd] } })
}

function bodyRows(wrapper) {
  return wrapper
    .findAll('tbody tr')
    .filter(
      (row) =>
        !row.classes().includes('ant-table-measure-row') &&
        !row.classes().includes('ant-table-placeholder')
    )
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('会议室管理页', () => {
  it('加载全部会议室并在表格中渲染，显示启用或已停用状态', async () => {
    http.get.mockResolvedValue({ data: [activeRoom, secondActiveRoom, inactiveRoom] })

    const wrapper = mountView()
    await flushPromises()

    expect(http.get).toHaveBeenCalledWith('/rooms', { params: { includeInactive: true } })
    const rows = bodyRows(wrapper)
    expect(rows).toHaveLength(3)
    expect(rows[0].text()).toContain('3F-301')
    expect(rows[0].text()).toContain('8')
    expect(rows[0].text()).toContain('3F 东侧')
    expect(rows[0].text()).toContain('启用')
    expect(rows[0].text()).not.toContain('已停用')
    expect(rows[1].text()).toContain('3F-302')
    expect(rows[2].text()).toContain('5F-501')
    expect(rows[2].text()).toContain('已停用')
  })

  it('新建会议室：提交正确请求体，刷新列表后新行出现且弹窗关闭', async () => {
    const createdRoom = {
      id: 4,
      name: '4F-401',
      capacity: 10,
      location: '4F 西侧',
      description: '新装修',
      active: true
    }
    http.get
      .mockResolvedValueOnce({ data: [] })
      .mockResolvedValueOnce({ data: [createdRoom] })
    http.post.mockResolvedValue({ data: createdRoom })

    const wrapper = mountView()
    await flushPromises()
    expect(bodyRows(wrapper)).toHaveLength(0)

    await wrapper.find('[data-testid="new-room"]').trigger('click')
    await flushPromises()

    await wrapper.find('#room-name').setValue('4F-401')
    await wrapper.find('#room-capacity').setValue('10')
    await wrapper.find('#room-location').setValue('4F 西侧')
    await wrapper.find('#room-description').setValue('新装修')

    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()

    expect(http.post).toHaveBeenCalledWith('/rooms', {
      name: '4F-401',
      capacity: 10,
      location: '4F 西侧',
      description: '新装修'
    })
    expect(http.get).toHaveBeenCalledTimes(2)
    expect(bodyRows(wrapper)).toHaveLength(1)
    expect(bodyRows(wrapper)[0].text()).toContain('4F-401')
    expect(wrapper.find('.ant-modal').exists()).toBe(false)
  })

  it('服务端校验失败时在弹窗内回显字段错误且弹窗不关闭', async () => {
    http.get.mockResolvedValueOnce({ data: [] })
    http.post.mockRejectedValue({
      status: 400,
      code: 'VALIDATION_FAILED',
      detail: '请求参数校验失败',
      fields: { name: '名称不能为空' },
      conflicts: []
    })

    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('[data-testid="new-room"]').trigger('click')
    await flushPromises()
    await wrapper.find('#room-name').setValue('4F-401')
    await wrapper.find('#room-capacity').setValue('8')
    await wrapper.find('#room-location').setValue('4F 西侧')
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()

    expect(wrapper.find('.ant-modal').exists()).toBe(true)
    expect(wrapper.find('.ant-modal').text()).toContain('请求参数校验失败')
    expect(wrapper.find('.ant-modal').text()).toContain('名称不能为空')
  })

  it('名称重复时在弹窗内回显服务端原因且弹窗不关闭', async () => {
    http.get.mockResolvedValueOnce({ data: [activeRoom] })
    http.post.mockRejectedValue({
      status: 409,
      code: 'ROOM_NAME_DUPLICATE',
      detail: '会议室名称已存在',
      fields: {},
      conflicts: []
    })

    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('[data-testid="new-room"]').trigger('click')
    await flushPromises()
    await wrapper.find('#room-name').setValue('3F-301')
    await wrapper.find('#room-capacity').setValue('8')
    await wrapper.find('#room-location').setValue('3F 东侧')
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()

    expect(wrapper.find('.ant-modal').exists()).toBe(true)
    expect(wrapper.find('.ant-modal').text()).toContain('会议室名称已存在')
    expect(bodyRows(wrapper)).toHaveLength(1)
  })

  it('编辑会议室：弹窗预填原值，提交后调用更新接口并刷新列表', async () => {
    const updatedRoom = { ...activeRoom, capacity: 10 }
    http.get
      .mockResolvedValueOnce({ data: [activeRoom] })
      .mockResolvedValueOnce({ data: [updatedRoom] })
    http.put.mockResolvedValue({ data: updatedRoom })

    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('[data-testid="edit-room"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('.ant-modal').text()).toContain('编辑会议室')
    expect(wrapper.find('#room-name').element.value).toBe('3F-301')
    expect(wrapper.find('#room-capacity').element.value).toBe('8')
    expect(wrapper.find('#room-location').element.value).toBe('3F 东侧')
    expect(wrapper.find('#room-description').element.value).toBe('靠窗，有白板')

    await wrapper.find('#room-capacity').setValue('10')
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()

    expect(http.put).toHaveBeenCalledWith('/rooms/1', {
      name: '3F-301',
      capacity: 10,
      location: '3F 东侧',
      description: '靠窗，有白板'
    })
    expect(bodyRows(wrapper)[0].text()).toContain('10')
    expect(wrapper.find('.ant-modal').exists()).toBe(false)
  })

  it('停用会议室：调用停用接口并刷新为已停用', async () => {
    const deactivatedRoom = { ...activeRoom, active: false }
    http.get
      .mockResolvedValueOnce({ data: [activeRoom] })
      .mockResolvedValueOnce({ data: [deactivatedRoom] })
    http.post.mockResolvedValue({ data: deactivatedRoom })

    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('[data-testid="deactivate-room"]').trigger('click')
    await flushPromises()

    expect(http.post).toHaveBeenCalledWith('/rooms/1/deactivate')
    expect(bodyRows(wrapper)[0].text()).toContain('已停用')
  })

  it('启用会议室：调用启用接口并刷新为启用', async () => {
    const activatedRoom = { ...inactiveRoom, active: true }
    http.get
      .mockResolvedValueOnce({ data: [inactiveRoom] })
      .mockResolvedValueOnce({ data: [activatedRoom] })
    http.post.mockResolvedValue({ data: activatedRoom })

    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('[data-testid="activate-room"]').trigger('click')
    await flushPromises()

    expect(http.post).toHaveBeenCalledWith('/rooms/3/activate')
    expect(bodyRows(wrapper)[0].text()).toContain('启用')
    expect(bodyRows(wrapper)[0].text()).not.toContain('已停用')
  })
})
