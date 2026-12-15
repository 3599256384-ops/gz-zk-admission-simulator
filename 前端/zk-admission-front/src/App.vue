<template>
  <!-- 路由页面统一由 Layout 承载，这里只保留出口 -->
  <router-view />
</template>

<script setup>
</script>

<style>
/* 去掉浏览器默认外边距，避免整页出现滚动白条 */
body {
  margin: 0;
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'Microsoft YaHei', sans-serif;
}
</style>
