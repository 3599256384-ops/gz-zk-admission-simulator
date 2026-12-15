<template>
  <div>
    <h2 style="margin-top: 0;">投档模拟执行</h2>
    <el-divider />

    <div style="margin-bottom: 20px;">
      <el-button type="primary" size="large" :loading="loading" @click="startAdmission">
        开始模拟投档
      </el-button>
      <span style="margin-left: 15px; color: #909399; font-size: 14px;">
        系统会读取当前考生、学校、计划与志愿数据，按 自招→名额分配→第三批→第四批 依次投档。
      </span>
    </div>

    <!-- 输入数据校验未通过：展示 V1~V10 错误，不写录取结果 -->
    <el-alert
      v-if="validationErrors.length"
      type="error"
      title="输入数据校验未通过，本次未执行投档"
      :closable="false"
      style="margin-bottom: 16px;"
    >
      <ul style="margin: 8px 0 0; padding-left: 18px;">
        <li v-for="(e, i) in validationErrors" :key="i">
          <b>{{ e.code }}</b>：{{ e.message }}
        </li>
      </ul>
    </el-alert>

    <!-- 执行成功后的汇总 -->
    <template v-if="hasRun">
      <el-row :gutter="16" style="margin-bottom: 20px;">
        <el-col :span="6">
          <el-card shadow="hover">
            <div class="stat-title">考生总数</div>
            <div class="stat-value">{{ summary.total ?? '-' }}</div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover">
            <div class="stat-title">录取人数</div>
            <div class="stat-value" style="color: #67c23a;">{{ summary.admitted ?? '-' }}</div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover">
            <div class="stat-title">未录取人数</div>
            <div class="stat-value" style="color: #f56c6c;">{{ summary.unadmitted ?? '-' }}</div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover">
            <div class="stat-title">低于最低控制线</div>
            <div class="stat-value" style="color: #e6a23c;">{{ summary.belowLine ?? '-' }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-card shadow="hover">
        <template #header>
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <span style="font-weight:bold;">各批次录取进度（运行编号 #{{ runId }}）</span>
            <div>
              <el-button size="small" @click="goDetail">查看整体录取详情</el-button>
              <el-button size="small" type="primary" plain @click="goLogs">查看投档推理日志</el-button>
            </div>
          </div>
        </template>
        <el-timeline>
          <el-timeline-item
            v-for="item in activities"
            :key="item.title"
            :type="item.type"
            :timestamp="item.time"
            placement="top"
          >
            <h4 style="margin:0 0 4px;">{{ item.title }}</h4>
            <p style="margin:0;color:#606266;">{{ item.content }}</p>
          </el-timeline-item>
        </el-timeline>
      </el-card>
    </template>

    <el-empty v-else-if="!loading && !validationErrors.length" description="尚未执行模拟，点击上方按钮开始" />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

const router = useRouter()
const loading = ref(false)
const hasRun = ref(false)
const runId = ref(null)
const summary = ref({})
const activities = ref([])
const validationErrors = ref([])

// 库批次编码：0 自招 / 1 名额分配 / 2 第三批 / 3 第四批
const BATCH_META = [
  { key: 'batch0Count', title: '第一批：自主招生', type: 'primary' },
  { key: 'batch1Count', title: '第二批：名额分配', type: 'primary' },
  { key: 'batch2Count', title: '第三批：统招（含名额结转）', type: 'success' },
  { key: 'batch3Count', title: '第四批：统招', type: 'success' }
]

const startAdmission = async () => {
  loading.value = true
  validationErrors.value = []
  try {
    const res = await request.post('/admission/run')
    const body = res.data

    if (body.code === 400 || body.data?.valid === false) {
      // 引擎运行前校验失败
      validationErrors.value = body.data?.errors || [{ code: 'ERROR', message: body.msg }]
      hasRun.value = false
      ElMessage.error('数据校验未通过')
      return
    }

    if (body.code === 200) {
      const data = body.data
      runId.value = data.runId
      summary.value = data.summary || {}
      hasRun.value = true
      const now = new Date().toLocaleTimeString()
      activities.value = BATCH_META.map(m => ({
        title: m.title,
        type: m.type,
        time: now,
        content: `本批次共录取 ${data.batchCounts?.[m.key] ?? 0} 人。`
      }))
      ElMessage.success('投档模拟执行完成，结果已入库')
    }
  } catch (e) {
    console.error(e)
    ElMessage.error('投档请求失败，请确认后端服务与数据库已启动')
  } finally {
    loading.value = false
  }
}

const goDetail = () => router.push('/result')
const goLogs = () => router.push('/logs')
</script>

<style scoped>
.stat-title { font-size: 13px; color: #909399; }
.stat-value { font-size: 26px; font-weight: bold; margin-top: 6px; }
</style>
