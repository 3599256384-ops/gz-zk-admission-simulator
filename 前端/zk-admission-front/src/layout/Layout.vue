<template>
  <!-- 全局统一布局：左侧导航 + 右侧内容区。
       所有页面作为子路由渲染到 <router-view />，避免每个页面各写一份菜单。 -->
  <el-container class="app-container">
    <el-aside width="210px" class="app-aside">
      <div class="app-logo">广州中考录取模拟</div>
      <el-menu
        :default-active="activeMenu"
        router
        background-color="#001529"
        text-color="#c0c4cc"
        active-text-color="#ffffff"
      >
        <el-menu-item index="/data-manage">数据管理</el-menu-item>
        <el-menu-item index="/progress">投档模拟</el-menu-item>
        <el-menu-item index="/result">录取详情</el-menu-item>
        <el-menu-item index="/logs">投档日志</el-menu-item>
        <el-menu-item index="/query">录取查询</el-menu-item>
        <el-menu-item index="/statistics">统计分析</el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="app-header">
        <span>{{ currentTitle }}</span>
      </el-header>
      <el-main class="app-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
// 当前高亮菜单跟随路由路径
const activeMenu = computed(() => route.path)
const currentTitle = computed(() => route.meta?.title || '广州中考公办高中录取模拟系统')
</script>

<style scoped>
.app-container {
  height: 100vh;
}
.app-aside {
  background-color: #001529;
}
.app-logo {
  height: 60px;
  line-height: 60px;
  text-align: center;
  color: #fff;
  font-weight: bold;
  font-size: 15px;
  letter-spacing: 1px;
  border-bottom: 1px solid #1f2d3d;
}
.app-aside .el-menu {
  border-right: none;
}
.app-header {
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  display: flex;
  align-items: center;
  font-size: 17px;
  font-weight: bold;
  color: #303133;
}
.app-main {
  background-color: #f5f7fa;
  padding: 20px;
}
</style>
