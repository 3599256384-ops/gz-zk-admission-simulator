<template>
  <div>
    <h2 style="margin-top:0;">投档推理日志</h2>
    <el-divider />

    <div style="margin-bottom:16px;display:flex;gap:10px;align-items:center;">
      <el-input
        v-model="studentId"
        placeholder="按学生ID过滤（留空看全部）"
        style="width:260px;"
        clearable
        @keyup.enter="loadLogs"
      />
      <el-button type="primary" @click="loadLogs" :loading="loading">查询日志</el-button>
      <span style="color:#909399;font-size:13px;">
        日志按引擎处理顺序记录：考生在每个志愿上的投档、跳过原因与计划剩余名额。
      </span>
    </div>

    <el-empty v-if="!loading && !logs.length" description="暂无日志，请先执行一次模拟投档" />

    <el-table v-if="logs.length" :data="logs" border size="small" max-height="600">
      <el-table-column type="index" label="序号" width="70" align="center" />
      <el-table-column prop="studentName" label="考生" width="100" />
      <el-table-column prop="score" label="分数" width="70" align="center" />
      <el-table-column prop="batchText" label="批次" width="120" />
      <el-table-column label="志愿" width="80" align="center">
        <template #default="s">
          {{ s.row.volunteerSort ? `第${s.row.volunteerSort}志愿` : '—' }}
        </template>
      </el-table-column>
      <el-table-column prop="planName" label="招生计划" min-width="180" />
      <el-table-column label="动作" width="90" align="center">
        <template #default="s">
          <el-tag :type="s.row.actionStatus === 1 ? 'success' : 'info'" size="small">
            {{ s.row.actionText }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="reasonCode" label="原因码" width="150">
        <template #default="s">
          <span style="font-family:monospace;color:#909399;">{{ s.row.reasonCode }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="reasonDetail" label="详细说明" min-width="240" />
      <el-table-column label="操作后剩余名额" width="120" align="center">
        <template #default="s">{{ s.row.quotaAfter ?? '—' }}</template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

const loading = ref(false)
const studentId = ref('')
const logs = ref([])

const loadLogs = async () => {
  loading.value = true
  try {
    const params = {}
    if (studentId.value) params.studentId = studentId.value
    const res = await request.get('/admission/logs', { params })
    if (res.data.code === 200) {
      logs.value = res.data.data || []
    }
  } catch (e) {
    ElMessage.error('加载日志失败')
  } finally {
    loading.value = false
  }
}

onMounted(loadLogs)
</script>
