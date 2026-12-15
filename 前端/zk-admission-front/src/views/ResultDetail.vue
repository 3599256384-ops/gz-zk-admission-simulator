<template>
  <div>
    <div style="display:flex;justify-content:space-between;align-items:center;">
      <h2 style="margin:0;">整体录取详情</h2>
      <div>
        <el-select
          v-model="runId"
          placeholder="选择运行轮次"
          style="width:240px;margin-right:10px;"
          @change="loadOverview"
        >
          <el-option
            v-for="r in runs"
            :key="r.id"
            :label="`#${r.id} ${r.runName || ''}`"
            :value="r.id"
          />
        </el-select>
        <el-button type="primary" @click="loadAll">刷新</el-button>
      </div>
    </div>
    <el-divider />

    <el-empty v-if="!loading && !data.hasRun" description="还没有成功的模拟运行，请先到“投档模拟”页执行" />

    <template v-if="data.hasRun">
      <!-- 总览数字 -->
      <el-row :gutter="16" style="margin-bottom:18px;">
        <el-col :span="5"><el-card shadow="hover"><div class="t">考生总数</div><div class="v">{{ data.summary?.total }}</div></el-card></el-col>
        <el-col :span="5"><el-card shadow="hover"><div class="t">录取</div><div class="v green">{{ data.summary?.admitted }}</div></el-card></el-col>
        <el-col :span="5"><el-card shadow="hover"><div class="t">未录取</div><div class="v red">{{ data.summary?.unadmitted }}</div></el-card></el-col>
        <el-col :span="5"><el-card shadow="hover"><div class="t">低于控制线</div><div class="v orange">{{ data.summary?.belowLine }}</div></el-card></el-col>
        <el-col :span="4"><el-card shadow="hover"><div class="t">结转次数</div><div class="v">{{ data.transfers?.length || 0 }}</div></el-card></el-col>
      </el-row>

      <!-- 按招生计划：名额/结转/最低分/末位考生 -->
      <el-card shadow="never" style="margin-bottom:18px;">
        <template #header><b>各高中招生计划录取情况</b></template>
        <el-table :data="data.planGroups" border size="small">
          <el-table-column prop="schoolName" label="学校" min-width="140" />
          <el-table-column prop="batchText" label="批次" width="120" />
          <el-table-column prop="initialQuota" label="初始计划" width="80" align="center" />
          <el-table-column prop="transferIn" label="转入" width="70" align="center" />
          <el-table-column prop="transferOut" label="转出" width="70" align="center" />
          <el-table-column prop="admitted" label="已录取" width="80" align="center" />
          <el-table-column prop="remaining" label="剩余" width="70" align="center" />
          <el-table-column prop="minScore" label="录取最低分" width="90" align="center">
            <template #default="s">{{ s.row.minScore ?? '—' }}</template>
          </el-table-column>
          <el-table-column label="末位考生" min-width="170">
            <template #default="s">
              <span v-if="s.row.lastStudentName">
                {{ s.row.lastStudentName }}（{{ s.row.lastScore }}分，第{{ s.row.lastVolunteerSort }}志愿）
              </span>
              <span v-else>—</span>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <!-- 名额结转流水 -->
      <el-card v-if="data.transfers?.length" shadow="never" style="margin-bottom:18px;">
        <template #header><b>名额分配结转流水</b></template>
        <el-table :data="data.transfers" border size="small">
          <el-table-column prop="sourceName" label="来源计划" min-width="180" />
          <el-table-column prop="targetName" label="转入计划" min-width="180" />
          <el-table-column prop="quota" label="结转名额" width="90" align="center" />
          <el-table-column prop="reason" label="说明" min-width="220" />
        </el-table>
      </el-card>

      <!-- 录取 / 未录取名单 -->
      <el-card shadow="never">
        <el-tabs v-model="activeTab">
          <el-tab-pane :label="`录取名单（${data.admitted?.length || 0}）`" name="admitted">
            <el-table :data="data.admitted" border size="small" max-height="420">
              <el-table-column prop="admitOrder" label="投档序号" width="90" align="center" />
              <el-table-column prop="studentName" label="姓名" width="100" />
              <el-table-column prop="score" label="总分" width="80" align="center" />
              <el-table-column prop="tieBreakNo" label="同分序号" width="90" align="center" />
              <el-table-column prop="schoolName" label="录取学校" min-width="140" />
              <el-table-column prop="batchText" label="批次" width="120" />
              <el-table-column label="命中志愿" width="90" align="center">
                <template #default="s">第{{ s.row.volunteerSort }}志愿</template>
              </el-table-column>
              <el-table-column prop="reason" label="说明" min-width="200" />
            </el-table>
          </el-tab-pane>

          <el-tab-pane :label="`未录取名单（${data.unadmitted?.length || 0}）`" name="unadmitted">
            <el-table :data="data.unadmitted" border size="small" max-height="420">
              <el-table-column prop="studentName" label="姓名" width="100" />
              <el-table-column prop="score" label="总分" width="80" align="center" />
              <el-table-column prop="batchText" label="所在批次" width="120" />
              <el-table-column label="尝试志愿" width="90" align="center">
                <template #default="s">
                  {{ s.row.volunteerSort ? `第${s.row.volunteerSort}志愿` : '—' }}
                </template>
              </el-table-column>
              <el-table-column prop="reason" label="未录取原因" min-width="260" />
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </el-card>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

const loading = ref(false)
const runId = ref(null)
const runs = ref([])
const activeTab = ref('admitted')
// 后端 overview 在没有运行时返回 { hasRun:false }
const data = ref({ hasRun: false })

const loadRuns = async () => {
  try {
    const res = await request.get('/admission/runs')
    if (res.data.code === 200) {
      runs.value = res.data.data || []
      // 默认选中最近一次成功运行（列表按 id 倒序，状态 1=成功）
      const latestSuccess = runs.value.find(r => r.status === 1)
      if (!runId.value && latestSuccess) {
        runId.value = latestSuccess.id
      }
    }
  } catch (e) {
    console.error(e)
  }
}

const loadOverview = async () => {
  loading.value = true
  try {
    const params = runId.value ? { runId: runId.value } : {}
    const res = await request.get('/admission/overview', { params })
    if (res.data.code === 200) {
      data.value = res.data.data
      if (data.value.run?.id && !runId.value) runId.value = data.value.run.id
    }
  } catch (e) {
    ElMessage.error('加载录取详情失败')
  } finally {
    loading.value = false
  }
}

const loadAll = async () => {
  await loadRuns()
  await loadOverview()
}

onMounted(loadAll)
</script>

<style scoped>
.t { font-size: 13px; color: #909399; }
.v { font-size: 26px; font-weight: bold; margin-top: 6px; }
.green { color: #67c23a; }
.red { color: #f56c6c; }
.orange { color: #e6a23c; }
</style>
