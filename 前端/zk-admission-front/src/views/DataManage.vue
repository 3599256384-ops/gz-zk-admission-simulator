<template>
  <div>
      <el-tabs v-model="activeTab">
        <!-- ================= 学生管理 ================= -->
        <el-tab-pane label="学生管理" name="student">
          <el-button type="primary" @click="openAddStudent">新增学生</el-button>
          <el-table :data="studentList" border style="margin-top:10px">
            <el-table-column prop="id" label="学号" width="100" />
            <el-table-column prop="name" label="姓名" />
            <el-table-column prop="score" label="总分" />
            <el-table-column prop="tieBreakNo" label="同分序号" />
            <el-table-column label="操作" width="150">
              <template #default="scope">
                <el-button link type="primary" @click="openEditStudent(scope.row)">编辑</el-button>
                <el-button link type="danger" @click="delStudent(scope.row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ================= 学校管理 ================= -->
        <el-tab-pane label="学校管理" name="school">
          <el-button type="primary" @click="openAddSchool">新增学校</el-button>
          <el-table :data="schoolList" border style="margin-top:10px">
            <el-table-column prop="id" label="学校ID" width="100" />
            <el-table-column prop="schoolName" label="学校名称" />
            <el-table-column prop="planZz" label="自招计划" width="100" />
            <el-table-column prop="planMefp" label="名额分配" width="100" />
            <el-table-column prop="planBatch3" label="第三批计划" width="100" />
            <el-table-column prop="planBatch4" label="第四批计划" width="100" />
            <el-table-column label="操作" width="150">
              <template #default="scope">
                <el-button link type="primary" @click="openEditSchool(scope.row)">编辑</el-button>
                <el-button link type="danger" @click="delSchool(scope.row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ================= 志愿管理 ================= -->
        <el-tab-pane label="志愿管理" name="volunteer">
          <el-button type="primary" @click="openAddVolunteer">新增志愿</el-button>
          <el-table :data="volunteerList" border style="margin-top:10px">
            <el-table-column prop="id" label="志愿ID" width="100" />
            <el-table-column prop="studentId" label="学生ID" width="120" />
            <el-table-column prop="schoolId" label="学校ID" width="120" />
            <el-table-column label="批次">
              <template #default="scope">
                <span v-if="scope.row.batch === 0">自主招生</span>
                <span v-else-if="scope.row.batch === 1">名额分配</span>
                <span v-else-if="scope.row.batch === 2">第三批统招</span>
                <span v-else-if="scope.row.batch === 3">第四批统招</span>
              </template>
            </el-table-column>
            <el-table-column prop="sort" label="志愿序号" width="100" />
            <el-table-column label="操作" width="150">
              <template #default="scope">
                <el-button link type="primary" @click="openEditVolunteer(scope.row)">编辑</el-button>
                <el-button link type="danger" @click="delVolunteer(scope.row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>

      <!-- ================= 学生弹窗 ================= -->
      <el-dialog :title="studentForm.id ? '编辑学生' : '新增学生'" v-model="studentDialogVisible" width="400px">
        <el-form :model="studentForm" label-width="80px">
          <el-form-item label="姓名">
            <el-input v-model="studentForm.name" />
          </el-form-item>
          <el-form-item label="总分">
            <el-input-number v-model="studentForm.score" :min="0" :max="800" />
          </el-form-item>
          <el-form-item label="同分序号">
            <el-input-number v-model="studentForm.tieBreakNo" :min="1" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="studentDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveStudent">保存</el-button>
        </template>
      </el-dialog>

      <!-- ================= 学校弹窗 ================= -->
      <el-dialog :title="schoolForm.id ? '编辑学校' : '新增学校'" v-model="schoolDialogVisible" width="500px">
        <el-form :model="schoolForm" label-width="120px">
          <el-form-item label="学校名称">
            <el-input v-model="schoolForm.schoolName" />
          </el-form-item>
          <el-form-item label="自主招生计划">
            <el-input-number v-model="schoolForm.planZz" :min="0" />
          </el-form-item>
          <el-form-item label="名额分配计划">
            <el-input-number v-model="schoolForm.planMefp" :min="0" />
          </el-form-item>
          <el-form-item label="第三批统招计划">
            <el-input-number v-model="schoolForm.planBatch3" :min="0" />
          </el-form-item>
          <el-form-item label="第四批统招计划">
            <el-input-number v-model="schoolForm.planBatch4" :min="0" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="schoolDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveSchool">保存</el-button>
        </template>
      </el-dialog>

      <!-- ================= 志愿弹窗 ================= -->
      <el-dialog :title="volunteerForm.id ? '编辑志愿' : '新增志愿'" v-model="volunteerDialogVisible" width="500px">
        <el-form :model="volunteerForm" label-width="120px">
          <el-form-item label="学生ID">
            <el-input-number v-model="volunteerForm.studentId" :min="1" />
          </el-form-item>
          <el-form-item label="学校ID">
            <el-input-number v-model="volunteerForm.schoolId" :min="1" />
          </el-form-item>
          <el-form-item label="批次">
            <el-select v-model="volunteerForm.batch" placeholder="请选择批次">
              <el-option label="自主招生" :value="0" />
              <el-option label="名额分配" :value="1" />
              <el-option label="第三批统招" :value="2" />
              <el-option label="第四批统招" :value="3" />
            </el-select>
          </el-form-item>
          <el-form-item label="志愿序号">
            <el-input-number v-model="volunteerForm.sort" :min="1" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="volunteerDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveVolunteer">保存</el-button>
        </template>
      </el-dialog>

  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

const activeTab = ref('student')

// ======== 学生相关 ========
const studentList = ref([])
const loadStudent = async () => {
  const res = await request.get('/student/list')
  studentList.value = res.data
}
const studentDialogVisible = ref(false)
const studentForm = ref({ id: null, name: '', score: null, tieBreakNo: 1 })

const openAddStudent = () => {
  studentForm.value = { id: null, name: '', score: null, tieBreakNo: 1 }
  studentDialogVisible.value = true
}
const openEditStudent = (row) => {
  studentForm.value = { ...row }
  studentDialogVisible.value = true
}
const saveStudent = async () => {
  if (!studentForm.value.name || studentForm.value.score === null) {
    return ElMessage.warning('请填写完整信息')
  }
  if (studentForm.value.id) {
    await request.put('/student/update', studentForm.value)
    ElMessage.success('修改成功')
  } else {
    await request.post('/student/add', studentForm.value)
    ElMessage.success('新增成功')
  }
  studentDialogVisible.value = false
  loadStudent()
}
const delStudent = async (id) => {
  try {
    await ElMessageBox.confirm('确定要删除该学生吗？', '提示', { type: 'warning' })
    await request.delete(`/student/${id}`)
    ElMessage.success('删除成功')
    loadStudent()
  } catch (e) {}
}

// ======== 学校相关 ========
const schoolList = ref([])
const loadSchool = async () => {
  const res = await request.get('/school/list')
  schoolList.value = res.data
}
const schoolDialogVisible = ref(false)
const schoolForm = ref({ id: null, schoolName: '', planZz: 0, planMefp: 0, planBatch3: 0, planBatch4: 0 })

const openAddSchool = () => {
  schoolForm.value = { id: null, schoolName: '', planZz: 0, planMefp: 0, planBatch3: 0, planBatch4: 0 }
  schoolDialogVisible.value = true
}
const openEditSchool = (row) => {
  schoolForm.value = { ...row }
  schoolDialogVisible.value = true
}
const saveSchool = async () => {
  if (!schoolForm.value.schoolName) {
    return ElMessage.warning('请填写学校名称')
  }
  if (schoolForm.value.id) {
    await request.put('/school/update', schoolForm.value)
    ElMessage.success('修改成功')
  } else {
    await request.post('/school/add', schoolForm.value)
    ElMessage.success('新增成功')
  }
  schoolDialogVisible.value = false
  loadSchool()
}
const delSchool = async (id) => {
  try {
    await ElMessageBox.confirm('确定要删除该学校吗？', '提示', { type: 'warning' })
    await request.delete(`/school/${id}`)
    ElMessage.success('删除成功')
    loadSchool()
  } catch (e) {}
}

// ======== 志愿相关 ========
const volunteerList = ref([])
const loadVolunteer = async () => {
  const res = await request.get('/volunteer/list')
  volunteerList.value = res.data
}
const volunteerDialogVisible = ref(false)
const volunteerForm = ref({ id: null, studentId: null, schoolId: null, batch: 2, sort: 1 })

const openAddVolunteer = () => {
  volunteerForm.value = { id: null, studentId: null, schoolId: null, batch: 2, sort: 1 }
  volunteerDialogVisible.value = true
}
const openEditVolunteer = (row) => {
  volunteerForm.value = { ...row }
  volunteerDialogVisible.value = true
}
const saveVolunteer = async () => {
  if (!volunteerForm.value.studentId || !volunteerForm.value.schoolId) {
    return ElMessage.warning('请填写学生ID和学校ID')
  }
  if (volunteerForm.value.id) {
    await request.put('/volunteer/update', volunteerForm.value)
    ElMessage.success('修改成功')
  } else {
    await request.post('/volunteer/add', volunteerForm.value)
    ElMessage.success('新增成功')
  }
  volunteerDialogVisible.value = false
  loadVolunteer()
}
const delVolunteer = async (id) => {
  try {
    await ElMessageBox.confirm('确定要删除该志愿吗？', '提示', { type: 'warning' })
    await request.delete(`/volunteer/${id}`)
    ElMessage.success('删除成功')
    loadVolunteer()
  } catch (e) {}
}

onMounted(() => {
  loadStudent()
  loadSchool()
  loadVolunteer()
})
</script>