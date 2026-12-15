import { createRouter, createWebHistory } from 'vue-router'
import Layout from '../layout/Layout.vue'
import DataManage from '../views/DataManage.vue'
import Progress from '../views/Progress.vue'
import ResultDetail from '../views/ResultDetail.vue'
import ProcessLog from '../views/ProcessLog.vue'
import Query from '../views/Query.vue'
import Statistics from '../views/Statistics.vue'

// 所有页面都挂在统一布局 Layout 下，左侧菜单只在 Layout 里维护一份
const routes = [
  {
    path: '/',
    component: Layout,
    redirect: '/data-manage',
    children: [
      { path: 'data-manage', name: '数据管理', component: DataManage, meta: { title: '基础数据管理' } },
      { path: 'progress', name: '投档模拟', component: Progress, meta: { title: '投档模拟执行' } },
      { path: 'result', name: '录取详情', component: ResultDetail, meta: { title: '整体录取详情' } },
      { path: 'logs', name: '投档日志', component: ProcessLog, meta: { title: '投档推理日志' } },
      { path: 'query', name: '录取查询', component: Query, meta: { title: '考生录取查询' } },
      { path: 'statistics', name: '统计分析', component: Statistics, meta: { title: '录取统计分析' } },
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
