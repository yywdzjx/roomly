import { describe, expect, it } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createRouter, createMemoryHistory } from 'vue-router'
import Antd from 'ant-design-vue'
import App from '../App.vue'
import { routes } from '../router/index.js'

async function mountApp(initialPath = '/') {
  const router = createRouter({ history: createMemoryHistory(), routes })
  await router.push(initialPath)
  await router.isReady()
  const wrapper = mount(App, { global: { plugins: [Antd, router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('应用外壳', () => {
  it('侧边栏列出五个导航入口', async () => {
    const { wrapper } = await mountApp('/')
    const items = wrapper.findAll('.ant-menu-item').map((item) => item.text())
    expect(items).toEqual(['概览', '预订', '我的预约', '会议室管理', '统计'])
  })

  it('导航到某个路由时对应菜单项高亮', async () => {
    const { wrapper, router } = await mountApp('/bookings')
    expect(wrapper.find('.ant-menu-item-selected').text()).toBe('我的预约')

    await router.push('/stats')
    await flushPromises()
    expect(wrapper.find('.ant-menu-item-selected').text()).toBe('统计')

    await router.push('/booking')
    await flushPromises()
    expect(wrapper.find('.ant-menu-item-selected').text()).toBe('预订')
  })

  it('五条路由都能解析到页面', () => {
    const router = createRouter({ history: createMemoryHistory(), routes })
    for (const path of ['/', '/booking', '/bookings', '/rooms', '/stats']) {
      expect(router.resolve(path).matched.length).toBeGreaterThan(0)
    }
  })
})
