import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import Antd from 'ant-design-vue'
import AppHeader from '../AppHeader.vue'

describe('AppHeader', () => {
  it('renders the product name and tagline', () => {
    const wrapper = mount(AppHeader, {
      global: { plugins: [Antd] }
    })
    expect(wrapper.text()).toContain('Roomly')
    expect(wrapper.text()).toContain('会议室预约')
  })
})
