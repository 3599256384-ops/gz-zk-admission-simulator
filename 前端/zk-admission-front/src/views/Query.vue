<template>
  <div>
    <h2 style="margin-top: 0;">录取结果查询</h2>
    <el-divider />

    <div style="display: flex; gap: 10px; margin-bottom: 20px; max-width: 520px;">
      <el-input v-model="searchId" placeholder="请输入学生ID（如：1）" @keyup.enter="handleQuery" />
      <el-button type="primary" @click="handleQuery" :loading="loading">查询</el-button>
    </div>

    <el-card v-if="result" shadow="hover" style="max-width: 640px;">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center;">
          <span style="font-weight: bold;">查询结果</span>
          <el-tag :type="result.isAdmitted ? 'success' : 'danger'">
            {{ result.isAdmitted ? '已录取' : '未录取' }}
          </el-tag>
        </div>
      </template>

      <el-descriptions :column="1" border>
        <el-descriptions-item label="学生姓名">{{ result.studentName }}</el-descriptions-item>
        <el-descriptions-item label="中考总分">{{ result.score }}</el-descriptions-item>

        <template v-if="result.isAdmitted">
          <el-descriptions-item label="录取学校">
            <span style="color: #409EFF; font-weight: bold;">{{ result.admittedSchool }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="录取批次">{{ result.batch }}</el-descriptions-item>
          <el-descriptions-item label="命中志愿">第 {{ result.volunteerSort }} 志愿</el-descriptions-item>
        </template>

        <el-descriptions-item label="结果说明">
          {{ result.reason || (result.isAdmitted ? '已被录取' : '暂无录取结果') }}
        </el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-empty v-else description="输入学生ID后查询；若尚未运行模拟，请先到“投档模拟”页执行" />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

const searchId = ref('')
const loading = ref(false)
const result = ref(null)

const handleQuery = async () => {
  if (!searchId.value) {
    ElMessage.warning('请输入学生ID')
    return
  }

  loading.value = true
  result.value = null
  try {
    const res = await request.get(`/admission/query/${searchId.value}`)
    if (res.data.code === 200) {
      result.value = res.data.data
    } else {
      ElMessage.error(res.data.msg || '未查询到该学生')
    }
  } catch (error) {
    ElMessage.error('查询失败，请检查后端服务是否正常')
  } finally {
    loading.value = false
  }
}
</script>
