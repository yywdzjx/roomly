import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import Antd from 'ant-design-vue'
import dayjs from 'dayjs'

vi.mock('../../api/http.js', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn()
  },
  normalizeError: (error) => error
}))

import http from '../../api/http.js'
import BookingCreateModal from '../../components/BookingCreateModal.vue'
import BookingView from '../BookingView.vue'

const roomA = {
  id: 1,
  name: '3F-301',
  capacity: 8,
  location: '3F 东侧',
  description: '靠窗，有白板',
  active: true
}
const roomB = {
  id: 2,
  name: '3F-302',
  capacity: 4,
  location: '3F 东侧',
  description: null,
  active: true
}

function confirmedBooking(overrides = {}) {
  return {
    id: 11,
    roomId: 1,
    roomName: '3F-301',
    booker: '王芳',
    purpose: '周会',
    attendees: 6,
    startTime: '2026-12-29T09:00:00',
    endTime: '2026-12-29T10:30:00',
    status: 'CONFIRMED',
    createdAt: '2026-12-20T10:00:00',
    cancelledAt: null,
    ...overrides
  }
}

function cancelledBooking(overrides = {}) {
  return confirmedBooking({
    id: 12,
    purpose: '取消的会',
    startTime: '2026-12-29T14:00:00',
    endTime: '2026-12-29T15:00:00',
    status: 'CANCELLED',
    cancelledAt: '2026-12-20T12:00:00',
    ...overrides
  })
}

function mountView() {
  return mount(BookingView, { global: { plugins: [Antd] } })
}

async function openBookingAndSubmit(
  wrapper,
  { booker = '王芳', purpose = '周会', attendees = '4', start = '09:00', end = '10:00' } = {}
) {
  await wrapper.find('[data-testid="room-schedule-1"] [data-testid="open-booking"]').trigger('click')
  await flushPromises()
  await wrapper.find('#booking-booker').setValue(booker)
  await wrapper.find('#booking-purpose').setValue(purpose)
  await wrapper.find('#booking-attendees').setValue(attendees)
  const modalComponent = wrapper.findComponent(BookingCreateModal)
  modalComponent.findComponent({ ref: 'startSelect' }).vm.$emit('update:value', start)
  modalComponent.findComponent({ ref: 'endSelect' }).vm.$emit('update:value', end)
  await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
  await flushPromises()
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('预订页', () => {
  it('按日期展示各启用会议室当日时间轴，仅已确认预约占位', async () => {
    const today = dayjs().format('YYYY-MM-DD')
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA, roomB] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [confirmedBooking(), cancelledBooking()] })
      }
      if (url === '/rooms/2/bookings') {
        return Promise.resolve({ data: [] })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    expect(http.get).toHaveBeenCalledWith('/rooms', { params: {} })
    expect(http.get).toHaveBeenCalledWith('/rooms/1/bookings', { params: { date: today } })
    expect(http.get).toHaveBeenCalledWith('/rooms/2/bookings', { params: { date: today } })

    const roomOne = wrapper.find('[data-testid="room-schedule-1"]')
    const roomTwo = wrapper.find('[data-testid="room-schedule-2"]')
    expect(roomOne.exists()).toBe(true)
    expect(roomOne.text()).toContain('3F-301')
    expect(roomOne.text()).toContain('8')
    expect(roomOne.text()).toContain('08:00')
    expect(roomOne.text()).toContain('12:00')
    expect(roomOne.text()).toContain('20:00')

    const blocks = roomOne.findAll('[data-testid="booking-block"]')
    expect(blocks).toHaveLength(1)
    expect(blocks[0].text()).toContain('09:00–10:30')
    expect(blocks[0].text()).toContain('周会')
    expect(roomOne.text()).not.toContain('取消的会')
    expect(parseFloat(blocks[0].element.style.left)).toBeCloseTo((60 / 720) * 100, 2)
    expect(parseFloat(blocks[0].element.style.width)).toBeCloseTo((90 / 720) * 100, 2)

    expect(roomTwo.exists()).toBe(true)
    expect(roomTwo.findAll('[data-testid="booking-block"]')).toHaveLength(0)
  })

  it('默认加载今天，切换日期后重新请求各启用会议室当日预约并刷新时间轴', async () => {
    const today = dayjs().format('YYYY-MM-DD')
    http.get.mockImplementation((url, config) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA, roomB] })
      }
      if (url === '/rooms/1/bookings') {
        if (config.params.date === '2026-12-30') {
          return Promise.resolve({
            data: [
              confirmedBooking({
                id: 21,
                purpose: '次日评审',
                startTime: '2026-12-30T15:00:00',
                endTime: '2026-12-30T16:00:00'
              })
            ]
          })
        }
        return Promise.resolve({ data: [confirmedBooking()] })
      }
      if (url === '/rooms/2/bookings') {
        return Promise.resolve({ data: [] })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    expect(http.get).toHaveBeenCalledWith('/rooms/1/bookings', { params: { date: today } })
    expect(wrapper.find('[data-testid="room-schedule-1"]').text()).toContain('周会')

    wrapper.findComponent({ ref: 'datePicker' }).vm.$emit('update:value', '2026-12-30')
    await flushPromises()

    expect(http.get).toHaveBeenCalledWith('/rooms/1/bookings', { params: { date: '2026-12-30' } })
    expect(http.get).toHaveBeenCalledWith('/rooms/2/bookings', { params: { date: '2026-12-30' } })
    const roomOne = wrapper.find('[data-testid="room-schedule-1"]')
    expect(roomOne.text()).toContain('次日评审')
    expect(roomOne.text()).not.toContain('周会')
  })

  it('按时间段与最低参会人数查询可用会议室，展示可用状态与冲突时段', async () => {
    const today = dayjs().format('YYYY-MM-DD')
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA, roomB] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [confirmedBooking()] })
      }
      if (url === '/rooms/2/bookings') {
        return Promise.resolve({ data: [] })
      }
      if (url === '/rooms/availability') {
        return Promise.resolve({
          data: {
            start: '2026-12-29T09:00:00',
            end: '2026-12-29T10:00:00',
            rooms: [
              {
                room: roomA,
                available: false,
                conflicts: [
                  { startTime: '2026-12-29T09:30:00', endTime: '2026-12-29T10:00:00' }
                ]
              },
              { room: roomB, available: true, conflicts: [] }
            ]
          }
        })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    wrapper.findComponent({ ref: 'startSelect' }).vm.$emit('update:value', '09:00')
    wrapper.findComponent({ ref: 'endSelect' }).vm.$emit('update:value', '10:00')
    await wrapper.find('#min-capacity').setValue('4')
    await wrapper.find('[data-testid="query-availability"]').trigger('click')
    await flushPromises()

    expect(http.get).toHaveBeenCalledWith('/rooms/availability', {
      params: {
        start: `${today}T09:00:00`,
        end: `${today}T10:00:00`,
        minCapacity: 4
      }
    })

    const items = wrapper.findAll('[data-testid="availability-room"]')
    expect(items).toHaveLength(2)
    expect(items[0].text()).toContain('3F-301')
    expect(items[0].find('[data-testid="availability-status"]').text()).toBe('不可用')
    const conflictSlots = items[0].findAll('[data-testid="conflict-slot"]')
    expect(conflictSlots).toHaveLength(1)
    expect(conflictSlots[0].text()).toContain('09:30–10:00')

    expect(items[1].text()).toContain('3F-302')
    expect(items[1].find('[data-testid="availability-status"]').text()).toBe('可用')
    expect(items[1].findAll('[data-testid="conflict-slot"]')).toHaveLength(0)

    await wrapper.find('#min-capacity').setValue('')
    wrapper.findComponent({ ref: 'startSelect' }).vm.$emit('update:value', '10:00')
    wrapper.findComponent({ ref: 'endSelect' }).vm.$emit('update:value', '11:00')
    await wrapper.find('[data-testid="query-availability"]').trigger('click')
    await flushPromises()

    const availabilityCalls = http.get.mock.calls.filter(
      ([url]) => url === '/rooms/availability'
    )
    const lastParams = availabilityCalls[availabilityCalls.length - 1][1].params
    expect(lastParams.start).toBe(`${today}T10:00:00`)
    expect(lastParams.end).toBe(`${today}T11:00:00`)
    expect(lastParams).not.toHaveProperty('minCapacity')
  })

  it('未选择开始或结束时间时提示且不发查询请求', async () => {
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [] })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('[data-testid="query-availability"]').trigger('click')
    await flushPromises()

    expect(http.get).not.toHaveBeenCalledWith('/rooms/availability', expect.anything())
    expect(wrapper.find('.query-error').text()).toContain('请选择开始时间和结束时间')
  })

  it('可用性查询被拒或请求失败时回显原因', async () => {
    let availabilityError = {
      status: 400,
      code: 'INVALID_BOOKING_TIME',
      detail: '开始时间必须早于结束时间',
      fields: {},
      conflicts: []
    }
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [] })
      }
      if (url === '/rooms/availability') {
        return Promise.reject(availabilityError)
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    wrapper.findComponent({ ref: 'startSelect' }).vm.$emit('update:value', '10:00')
    wrapper.findComponent({ ref: 'endSelect' }).vm.$emit('update:value', '09:00')
    await wrapper.find('[data-testid="query-availability"]').trigger('click')
    await flushPromises()

    expect(http.get).toHaveBeenCalledWith('/rooms/availability', {
      params: expect.objectContaining({
        start: expect.stringContaining('T10:00:00'),
        end: expect.stringContaining('T09:00:00')
      })
    })
    expect(wrapper.find('.query-error').exists()).toBe(true)
    expect(wrapper.find('.query-error').text()).toContain('开始时间必须早于结束时间')

    availabilityError = {
      status: 0,
      code: 'NETWORK_ERROR',
      detail: '网络异常，请稍后重试',
      fields: {},
      conflicts: []
    }
    await wrapper.find('[data-testid="query-availability"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('.query-error').text()).toContain('网络异常，请稍后重试')
  })

  it('加载中显示加载状态，完成后进入空状态', async () => {
    let resolveRooms
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return new Promise((resolve) => {
          resolveRooms = resolve
        })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-testid="timeline-loading"]').exists()).toBe(true)
    expect(wrapper.text()).not.toContain('暂无启用会议室')

    resolveRooms({ data: [] })
    await flushPromises()
    expect(wrapper.find('[data-testid="timeline-loading"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('暂无启用会议室')
  })

  it('没有启用会议室时显示空状态且不请求当日预约', async () => {
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [] })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    expect(http.get).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('暂无启用会议室')
  })

  it('加载启用会议室失败时显示错误原因', async () => {
    http.get.mockRejectedValueOnce({
      status: 0,
      code: 'NETWORK_ERROR',
      detail: '网络异常，请稍后重试',
      fields: {},
      conflicts: []
    })

    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('.rooms-error').text()).toContain('网络异常，请稍后重试')
    expect(wrapper.text()).not.toContain('暂无启用会议室')
  })

  it('某房当日预约加载失败时显示原因且不影响其他会议室', async () => {
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA, roomB] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [confirmedBooking()] })
      }
      if (url === '/rooms/2/bookings') {
        return Promise.reject({
          status: 500,
          code: 'UNKNOWN_ERROR',
          detail: '服务器开小差了',
          fields: {},
          conflicts: []
        })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('[data-testid="room-schedule-1"]').text()).toContain('周会')
    expect(wrapper.find('[data-testid="room-schedule-2"]').text()).toContain('服务器开小差了')
    expect(wrapper.find('.rooms-error').exists()).toBe(false)
  })

  it('查询结果没有满足条件的会议室时显示空状态', async () => {
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [] })
      }
      if (url === '/rooms/availability') {
        return Promise.resolve({
          data: {
            start: '2026-12-29T09:00:00',
            end: '2026-12-29T10:00:00',
            rooms: []
          }
        })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    wrapper.findComponent({ ref: 'startSelect' }).vm.$emit('update:value', '09:00')
    wrapper.findComponent({ ref: 'endSelect' }).vm.$emit('update:value', '10:00')
    await wrapper.find('[data-testid="query-availability"]').trigger('click')
    await flushPromises()

    expect(wrapper.findAll('[data-testid="availability-room"]')).toHaveLength(0)
    expect(wrapper.text()).toContain('没有满足条件的会议室')
  })

  it('在预订弹窗提交预约：发送正确请求体、关闭弹窗并刷新时间轴', async () => {
    const today = dayjs().format('YYYY-MM-DD')
    const created = confirmedBooking({
      id: 31,
      booker: '张伟',
      purpose: '项目评审',
      attendees: 5,
      startTime: `${today}T09:00:00`,
      endTime: `${today}T10:00:00`
    })
    let roomOneBookingCalls = 0
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA, roomB] })
      }
      if (url === '/rooms/1/bookings') {
        roomOneBookingCalls += 1
        return Promise.resolve({ data: roomOneBookingCalls === 1 ? [] : [created] })
      }
      if (url === '/rooms/2/bookings') {
        return Promise.resolve({ data: [] })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })
    http.post.mockResolvedValue({ data: created })

    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('[data-testid="room-schedule-1"] [data-testid="open-booking"]').trigger('click')
    await flushPromises()
    const modal = wrapper.find('.ant-modal')
    expect(modal.exists()).toBe(true)
    expect(modal.text()).toContain('预订 3F-301')

    await wrapper.find('#booking-booker').setValue('张伟')
    await wrapper.find('#booking-purpose').setValue('项目评审')
    await wrapper.find('#booking-attendees').setValue('5')
    const modalComponent = wrapper.findComponent(BookingCreateModal)
    modalComponent.findComponent({ ref: 'startSelect' }).vm.$emit('update:value', '09:00')
    modalComponent.findComponent({ ref: 'endSelect' }).vm.$emit('update:value', '10:00')
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()

    expect(http.post).toHaveBeenCalledWith('/bookings', {
      roomId: 1,
      booker: '张伟',
      purpose: '项目评审',
      attendees: 5,
      startTime: `${today}T09:00:00`,
      endTime: `${today}T10:00:00`
    })
    expect(wrapper.find('.ant-modal').exists()).toBe(false)
    expect(roomOneBookingCalls).toBe(2)
    expect(wrapper.find('[data-testid="room-schedule-1"]').text()).toContain('项目评审')
  })

  it('下单成功后按相同条件刷新已展示的可用性查询结果', async () => {
    const today = dayjs().format('YYYY-MM-DD')
    const created = confirmedBooking({
      id: 32,
      startTime: `${today}T09:00:00`,
      endTime: `${today}T10:00:00`
    })
    let availabilityCalls = 0
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA, roomB] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [] })
      }
      if (url === '/rooms/2/bookings') {
        return Promise.resolve({ data: [] })
      }
      if (url === '/rooms/availability') {
        availabilityCalls += 1
        if (availabilityCalls === 1) {
          return Promise.resolve({
            data: {
              start: `${today}T09:00:00`,
              end: `${today}T10:00:00`,
              rooms: [
                { room: roomA, available: true, conflicts: [] },
                { room: roomB, available: true, conflicts: [] }
              ]
            }
          })
        }
        return Promise.resolve({
          data: {
            start: `${today}T09:00:00`,
            end: `${today}T10:00:00`,
            rooms: [
              {
                room: roomA,
                available: false,
                conflicts: [{ startTime: `${today}T09:00:00`, endTime: `${today}T10:00:00` }]
              },
              { room: roomB, available: true, conflicts: [] }
            ]
          }
        })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })
    http.post.mockResolvedValue({ data: created })

    const wrapper = mountView()
    await flushPromises()

    wrapper.findComponent({ ref: 'startSelect' }).vm.$emit('update:value', '09:00')
    wrapper.findComponent({ ref: 'endSelect' }).vm.$emit('update:value', '10:00')
    await wrapper.find('[data-testid="query-availability"]').trigger('click')
    await flushPromises()
    expect(
      wrapper.findAll('[data-testid="availability-room"]')[0].find('[data-testid="availability-status"]').text()
    ).toBe('可用')

    await wrapper.find('[data-testid="room-schedule-1"] [data-testid="open-booking"]').trigger('click')
    await flushPromises()
    await wrapper.find('#booking-booker').setValue('王芳')
    await wrapper.find('#booking-purpose').setValue('周会')
    await wrapper.find('#booking-attendees').setValue('4')
    const modalComponent = wrapper.findComponent(BookingCreateModal)
    modalComponent.findComponent({ ref: 'startSelect' }).vm.$emit('update:value', '09:00')
    modalComponent.findComponent({ ref: 'endSelect' }).vm.$emit('update:value', '10:00')
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()

    expect(availabilityCalls).toBe(2)
    const availabilityRequests = http.get.mock.calls.filter(([url]) => url === '/rooms/availability')
    expect(availabilityRequests[1][1]).toEqual(availabilityRequests[0][1])
    const items = wrapper.findAll('[data-testid="availability-room"]')
    expect(items[0].find('[data-testid="availability-status"]').text()).toBe('不可用')
    expect(items[0].find('[data-testid="conflict-slot"]').text()).toContain('09:00–10:00')
    expect(items[1].find('[data-testid="availability-status"]').text()).toBe('可用')
  })

  it('下单弹窗必填项未填时提示且不发送请求', async () => {
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [] })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })

    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('[data-testid="room-schedule-1"] [data-testid="open-booking"]').trigger('click')
    await flushPromises()
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()

    expect(http.post).not.toHaveBeenCalled()
    const modal = wrapper.find('.ant-modal')
    expect(modal.exists()).toBe(true)
    expect(modal.text()).toContain('请填写预约人')
    expect(modal.text()).toContain('请填写会议主题')
    expect(modal.text()).toContain('请填写参会人数')
    expect(modal.text()).toContain('请选择开始时间和结束时间')

    await wrapper.find('#booking-booker').setValue('王芳')
    await wrapper.find('#booking-purpose').setValue('周会')
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()

    expect(http.post).not.toHaveBeenCalled()
    expect(wrapper.find('.ant-modal').text()).toContain('请填写参会人数')
    expect(wrapper.find('.ant-modal').text()).not.toContain('请填写预约人')
    expect(wrapper.find('.ant-modal').text()).not.toContain('请填写会议主题')
  })

  it('时间冲突 409 时在弹窗内显示冲突时段且不关闭弹窗', async () => {
    const today = dayjs().format('YYYY-MM-DD')
    let roomOneCalls = 0
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA, roomB] })
      }
      if (url === '/rooms/1/bookings') {
        roomOneCalls += 1
        return Promise.resolve({ data: [] })
      }
      if (url === '/rooms/2/bookings') {
        return Promise.resolve({ data: [] })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })
    http.post.mockRejectedValue({
      status: 409,
      code: 'BOOKING_CONFLICT',
      detail: '所选时间段与已有预约冲突',
      fields: {},
      conflicts: [
        { startTime: `${today}T09:30:00`, endTime: `${today}T10:00:00` },
        { startTime: `${today}T10:30:00`, endTime: `${today}T11:00:00` }
      ]
    })

    const wrapper = mountView()
    await flushPromises()
    await openBookingAndSubmit(wrapper)

    const modal = wrapper.find('.ant-modal')
    expect(modal.exists()).toBe(true)
    expect(modal.text()).toContain('所选时间段与已有预约冲突')
    const slots = modal.findAll('[data-testid="booking-conflict-slot"]')
    expect(slots).toHaveLength(2)
    expect(slots[0].text()).toContain('09:30–10:00')
    expect(slots[1].text()).toContain('10:30–11:00')
    expect(roomOneCalls).toBe(1)
  })

  it('其它错误码提示服务端原因，字段校验错误回显到对应字段', async () => {
    http.get.mockImplementation((url) => {
      if (url === '/rooms') {
        return Promise.resolve({ data: [roomA] })
      }
      if (url === '/rooms/1/bookings') {
        return Promise.resolve({ data: [] })
      }
      return Promise.reject(new Error(`unexpected GET ${url}`))
    })
    let rejection = {
      status: 400,
      code: 'ATTENDEES_EXCEED_CAPACITY',
      detail: '参会人数超过会议室容量',
      fields: {},
      conflicts: []
    }
    http.post.mockImplementation(() => Promise.reject(rejection))

    const wrapper = mountView()
    await flushPromises()
    await openBookingAndSubmit(wrapper, { attendees: '9' })

    expect(wrapper.find('.ant-modal').exists()).toBe(true)
    expect(wrapper.find('.ant-modal').text()).toContain('参会人数超过会议室容量')

    rejection = {
      status: 409,
      code: 'ROOM_INACTIVE',
      detail: '会议室已停用，无法预约',
      fields: {},
      conflicts: []
    }
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()
    expect(wrapper.find('.ant-modal').text()).toContain('会议室已停用，无法预约')

    rejection = {
      status: 400,
      code: 'VALIDATION_FAILED',
      detail: '请求参数校验失败',
      fields: { purpose: '会议主题不能超过 100 字' },
      conflicts: []
    }
    await wrapper.find('.ant-modal-footer .ant-btn-primary').trigger('click')
    await flushPromises()
    const modal = wrapper.find('.ant-modal')
    expect(modal.exists()).toBe(true)
    expect(modal.text()).toContain('请求参数校验失败')
    expect(modal.text()).toContain('会议主题不能超过 100 字')
  })
})
