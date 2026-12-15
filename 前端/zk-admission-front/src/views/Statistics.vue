<template>
  <div>
      <h2 style="margin-top: 0;">录取统计分析</h2>
      <el-divider />

      <el-button type="primary" @click="loadData" :loading="loading">刷新统计数据</el-button>

      <!-- 数据卡片区域 -->
      <el-row :gutter="20" style="margin-top: 20px; max-width: 800px;">
        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-title">考生总数</div>
            <div class="stat-value">{{ stats.total || 0 }}</div>
          </el-card>
        </el-col>

        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-title">已录取人数</div>
            <div class="stat-value" style="color: #67C23A;">{{ stats.admitted || 0 }}</div>
          </el-card>
        </el-col>

        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-title">未录取人数</div>
            <div class="stat-value" style="color: #F56C6C;">{{ stats.unadmitted || 0 }}</div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 录取率进度条 -->
      <el-card shadow="hover" style="margin-top: 20px; max-width: 800px;">
        <div style="margin-bottom: 10px; font-weight: bold;">总体录取率</div>
        <el-progress
            :percentage="stats.rate || 0"
            :stroke-width="20"
            :color="customColor"
            text-inside
        />
      </el-card>

  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

const loading = ref(false)
const stats = ref({ total: 0, admitted: 0, unadmitted: 0, rate: 0 })

const customColor = (percentage) => {
  if (percentage < 30) return '#F56C6C'
  if (percentage < 70) return '#E6A23C'
  return '#67C23A'
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await request.get('/admission/statistics')
    if (res.data.code === 200) {
      stats.value = res.data.data
      ElMessage.success('数据加载成功')
    }
  } catch (error) {
    ElMessage.error('获取统计数据失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.stat-card {
  text-align: center;
  padding: 20px 0;
}
.stat-title {
  font-size: 14px;
  color: #909399;
  margin-bottom: 10px;
}
.stat-value {
  font-size: 28px;
  font-weight: bold;
  color: #303133;
}
</style>