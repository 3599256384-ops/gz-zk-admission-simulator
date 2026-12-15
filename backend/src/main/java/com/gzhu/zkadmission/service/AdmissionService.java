package com.gzhu.zkadmission.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gzhu.zkadmission.engine.AdmissionEngine;
import com.gzhu.zkadmission.engine.DefaultAdmissionEngine;
import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.EngineResult;
import com.gzhu.zkadmission.engine.RuleParams;
import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.PlanStateOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQualification;
import com.gzhu.zkadmission.engine.model.SnapshotQuotaAllocation;
import com.gzhu.zkadmission.engine.model.SnapshotSchool;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import com.gzhu.zkadmission.engine.model.TransferOutcome;
import com.gzhu.zkadmission.engine.model.ValidationError;
import com.gzhu.zkadmission.entity.AdmissionLog;
import com.gzhu.zkadmission.entity.AdmissionPlan;
import com.gzhu.zkadmission.entity.AdmissionQualification;
import com.gzhu.zkadmission.entity.AdmissionRecord;
import com.gzhu.zkadmission.entity.AdmissionResult;
import com.gzhu.zkadmission.entity.AdmissionRun;
import com.gzhu.zkadmission.entity.HighSchool;
import com.gzhu.zkadmission.entity.QuotaAllocation;
import com.gzhu.zkadmission.entity.QuotaTransferLog;
import com.gzhu.zkadmission.entity.Student;
import com.gzhu.zkadmission.entity.VolunteerForm;
import com.gzhu.zkadmission.mapper.AdmissionLogMapper;
import com.gzhu.zkadmission.mapper.AdmissionPlanMapper;
import com.gzhu.zkadmission.mapper.AdmissionQualificationMapper;
import com.gzhu.zkadmission.mapper.AdmissionRecordMapper;
import com.gzhu.zkadmission.mapper.AdmissionResultMapper;
import com.gzhu.zkadmission.mapper.AdmissionRunMapper;
import com.gzhu.zkadmission.mapper.QuotaAllocationMapper;
import com.gzhu.zkadmission.mapper.QuotaTransferLogMapper;
import com.gzhu.zkadmission.mapper.HighSchoolMapper;
import com.gzhu.zkadmission.mapper.StudentMapper;
import com.gzhu.zkadmission.mapper.VolunteerFormMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 模拟投档业务服务（组员B 的核心对接层）。
 *
 * <p>职责：把数据库里的实体读出来 → 映射成投档引擎的不可变快照 →
 * 调用纯 Java 引擎 {@link DefaultAdmissionEngine} → 把录取结果、过程日志、
 * 结转流水落库，并组装前端需要的总览/详情数据。</p>
 *
 * <p>批次编码转换（最容易出错，务必注意）：
 * <ul>
 *   <li>数据库 / 前端：0自招 1名额分配 2第三批 3第四批；</li>
 *   <li>引擎内部 / docs 文档：1自招 2名额分配 3第三批 4第四批；</li>
 *   <li>转换规则：进引擎 +1，出引擎 -1。</li>
 * </ul>
 */
@Service
public class AdmissionService {

    /** 冻结的预测试规则参数（与 docs/03 一致）；后续可改为由前端传入 */
    private static final int L = 600;
    private static final int G1 = 700;
    private static final int DELTA = 40;

    private final StudentMapper studentMapper;
    private final HighSchoolMapper highSchoolMapper;
    private final AdmissionPlanMapper planMapper;
    private final QuotaAllocationMapper quotaAllocationMapper;
    private final AdmissionQualificationMapper qualificationMapper;
    private final VolunteerFormMapper volunteerMapper;
    private final AdmissionRunMapper runMapper;
    private final AdmissionResultMapper resultMapper;
    private final AdmissionLogMapper logMapper;
    private final QuotaTransferLogMapper transferMapper;
    private final AdmissionRecordMapper recordMapper;

    /** 投档引擎是无状态纯 Java 对象，直接 new 即可，不需要 Spring 代理 */
    private final AdmissionEngine engine = new DefaultAdmissionEngine();

    /** 仅用于把规则参数 Map 序列化成 JSON 存入 admission_run.rule_config */
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AdmissionService(StudentMapper studentMapper,
                           HighSchoolMapper highSchoolMapper,
                           AdmissionPlanMapper planMapper,
                           QuotaAllocationMapper quotaAllocationMapper,
                           AdmissionQualificationMapper qualificationMapper,
                           VolunteerFormMapper volunteerMapper,
                           AdmissionRunMapper runMapper,
                           AdmissionResultMapper resultMapper,
                           AdmissionLogMapper logMapper,
                           QuotaTransferLogMapper transferMapper,
                           AdmissionRecordMapper recordMapper) {
        this.studentMapper = studentMapper;
        this.highSchoolMapper = highSchoolMapper;
        this.planMapper = planMapper;
        this.quotaAllocationMapper = quotaAllocationMapper;
        this.qualificationMapper = qualificationMapper;
        this.volunteerMapper = volunteerMapper;
        this.runMapper = runMapper;
        this.resultMapper = resultMapper;
        this.logMapper = logMapper;
        this.transferMapper = transferMapper;
        this.recordMapper = recordMapper;
    }

    // =====================================================================
    // 一、运行一次完整模拟
    // =====================================================================

    /**
     * 执行一次完整投档并落库。
     *
     * @param year 中考年份（null 时默认 2026）
     * @return 前端“投档进度/录取详情”需要的汇总数据（含 runId、各批人数、计划分组、结转）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> runSimulation(Integer year) {
        int examYear = year == null ? 2026 : year;

        // 1) 先建一条“运行中”记录，拿到 runId（即使引擎校验失败也能留下失败原因）
        AdmissionRun run = new AdmissionRun();
        run.setRunName("模拟运行 " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        run.setExamYear(examYear);
        run.setRunMode(0);
        run.setStatus(0);
        run.setStartedAt(LocalDateTime.now());
        Map<String, Object> ruleConfig = new LinkedHashMap<>();
        ruleConfig.put("L", L);
        ruleConfig.put("G1", G1);
        ruleConfig.put("delta", DELTA);
        try {
            run.setRuleConfig(objectMapper.writeValueAsString(ruleConfig));
        } catch (Exception ignored) {
            // JSON 序列化失败不影响投档主流程
        }
        runMapper.insert(run);
        long runId = run.getId();

        // 2) 从数据库加载全部输入。
        //    课程演示为单年度库；数据管理页新增的考生/志愿不会填写 exam_year（为 NULL），
        //    因此这里不按年份硬过滤，避免页面新增数据被漏掉。多年度扩展时再恢复年份条件。
        List<Student> students = studentMapper.selectList(null);
        List<HighSchool> schools = highSchoolMapper.selectList(null);
        List<AdmissionPlan> plans = planMapper.selectList(null);
        List<AdmissionQualification> quals = qualificationMapper.selectList(null);
        List<VolunteerForm> volunteers = volunteerMapper.selectList(null);

        List<Long> planIds = plans.stream().map(AdmissionPlan::getId).toList();
        List<QuotaAllocation> allocations = planIds.isEmpty()
                ? List.of()
                : quotaAllocationMapper.selectList(
                        new QueryWrapper<QuotaAllocation>().in("plan_id", planIds));
        Map<Long, List<QuotaAllocation>> allocByPlan = allocations.stream()
                .collect(Collectors.groupingBy(QuotaAllocation::getPlanId));

        // 3) 映射成引擎快照
        String runNo = "R" + System.currentTimeMillis();
        RuleParams params = new RuleParams(L, G1, DELTA, examYear, runNo, "db-" + examYear);

        List<SnapshotSchool> snapshotSchools = schools.stream()
                .map(this::toSnapshotSchool).toList();
        List<SnapshotStudent> snapshotStudents = students.stream()
                .map(this::toSnapshotStudent).toList();
        List<SnapshotPlan> snapshotPlans = plans.stream()
                .map(p -> toSnapshotPlan(p, allocByPlan.getOrDefault(p.getId(), List.of())))
                .toList();
        List<SnapshotQualification> snapshotQuals = quals.stream()
                .filter(q -> Boolean.TRUE.equals(q.getQualified()) && q.getExamRank() != null)
                .map(q -> new SnapshotQualification(q.getStudentId(), q.getSchoolId(), q.getExamRank()))
                .toList();
        List<SnapshotVolunteer> snapshotVols = volunteers.stream()
                .map(v -> new SnapshotVolunteer(
                        v.getStudentId(),
                        toEngineBatch(v.getBatch()),
                        v.getSort() == null ? 1 : v.getSort(),
                        v.getSchoolId()))
                .toList();

        EngineContext context = new EngineContext(
                params, snapshotSchools, snapshotStudents, snapshotPlans,
                snapshotQuals, snapshotVols);

        // 4) 调用引擎
        EngineResult result = engine.run(context);

        if (!result.valid()) {
            // 运行前校验未通过：标记运行失败，把 V1~V10 错误返回给前端
            String msg = result.validationErrors().stream()
                    .map(ValidationError::code).collect(Collectors.joining(","));
            run.setStatus(2);
            run.setErrorMessage("输入数据校验未通过：" + msg);
            run.setFinishedAt(LocalDateTime.now());
            runMapper.updateById(run);

            Map<String, Object> fail = new LinkedHashMap<>();
            fail.put("runId", runId);
            fail.put("valid", false);
            fail.put("errors", result.validationErrors().stream()
                    .map(e -> Map.of("code", e.code(), "message", e.message())).toList());
            return fail;
        }

        // 5) 建立落库所需的索引
        Map<Long, Student> studentMap = students.stream()
                .collect(Collectors.toMap(Student::getId, s -> s));
        Map<Long, HighSchool> schoolMap = schools.stream()
                .collect(Collectors.toMap(HighSchool::getId, s -> s));
        Map<Long, AdmissionPlan> planMap = plans.stream()
                .collect(Collectors.toMap(AdmissionPlan::getId, p -> p));
        // 志愿ID 查找键：学生|库批次|志愿序号
        Map<String, VolunteerForm> volIndex = new HashMap<>();
        for (VolunteerForm v : volunteers) {
            volIndex.put(volKey(v.getStudentId(), v.getBatch(), v.getSort()), v);
        }

        // 录取结果按学生索引
        Map<Long, AdmissionOutcome> admittedByStudent = result.admissions().stream()
                .collect(Collectors.toMap(AdmissionOutcome::studentId, a -> a, (a, b) -> a));

        // 未录取原因：引擎按处理顺序追加 skip，每名考生取最后一条；
        // 低于控制线的 BELOW_L 在引擎收尾时补记，天然排在最后。
        Map<Long, SkipOutcome> terminalSkip = new LinkedHashMap<>();
        for (SkipOutcome skip : result.skips()) {
            terminalSkip.put(skip.studentId(), skip);
        }

        // 6) 逐考生写 admission_result / admission_log / admission_record
        for (Student stu : students) {
            Long sid = stu.getId();
            AdmissionOutcome admit = admittedByStudent.get(sid);

            AdmissionResult rr = new AdmissionResult();
            rr.setRunId(runId);
            rr.setStudentId(sid);
            rr.setScoreSnapshot(stu.getScore());
            rr.setTieBreakSnapshot(stu.getTieBreakNo());

            AdmissionRecord record = recordMapper.selectOne(
                    new QueryWrapper<AdmissionRecord>().eq("student_id", sid).last("LIMIT 1"));
            if (record == null) {
                record = new AdmissionRecord();
                record.setStudentId(sid);
            }
            record.setExamYear(examYear);
            record.setRunId(runId);

            if (admit != null) {
                int dbBatch = toDbBatch(admit.batch());
                VolunteerForm vol = volIndex.get(volKey(sid, dbBatch, admit.volunteerSeq()));
                HighSchool hs = schoolMap.get(admit.highSchoolId());
                String schoolName = hs == null ? "" : hs.getSchoolName();
                String reason = "被" + schoolName + "录取（" + batchText(dbBatch)
                        + "，第" + admit.volunteerSeq() + "志愿）";

                rr.setIsAdmit(true);
                rr.setPlanId(admit.planId());
                rr.setVolunteerId(vol == null ? null : vol.getId());
                rr.setBatch(dbBatch);
                rr.setVolunteerSort(admit.volunteerSeq());
                rr.setAdmitOrder(admit.admitSeq());
                rr.setResultReason(reason);

                record.setSchoolId(admit.highSchoolId());
                record.setBatch(dbBatch);
                record.setIsAdmit(true);
                record.setVolunteerId(vol == null ? null : vol.getId());
                record.setAdmissionPlanId(admit.planId());
                record.setAdmitOrder(admit.admitSeq());
                record.setReasonCode("ADMITTED");
                record.setReasonDetail(reason);

                writeLog(runId, sid, vol == null ? null : vol.getId(), admit.planId(),
                        dbBatch, admit.volunteerSeq(), admit.admitSeq(), 1,
                        "ADMITTED", reason, null, null);
            } else {
                SkipOutcome skip = terminalSkip.get(sid);
                String code = skip == null ? "NOT_ADMITTED" : skip.reason().name();
                String detail = skip == null
                        ? "未达到录取条件或未填报有效志愿"
                        : skip.reason().getDescription();
                Integer dbBatch = skip == null ? null : toDbBatchOrNull(skip.batch());
                Integer seq = skip == null || skip.volunteerSeq() <= 0 ? null : skip.volunteerSeq();
                Long planId = skip == null ? null : skip.planId();
                VolunteerForm vol = (dbBatch == null || seq == null)
                        ? null : volIndex.get(volKey(sid, dbBatch, seq));

                rr.setIsAdmit(false);
                rr.setPlanId(planId);
                rr.setVolunteerId(vol == null ? null : vol.getId());
                rr.setBatch(dbBatch);
                rr.setVolunteerSort(seq);
                rr.setResultReason(detail);

                record.setSchoolId(null);
                record.setBatch(dbBatch);
                record.setIsAdmit(false);
                record.setVolunteerId(vol == null ? null : vol.getId());
                record.setAdmissionPlanId(planId);
                record.setAdmitOrder(null);
                record.setReasonCode(code);
                record.setReasonDetail(detail);

                writeLog(runId, sid, vol == null ? null : vol.getId(), planId,
                        dbBatch, seq, null, 0, code, detail,
                        skip == null ? null : skip.balanceAt(),
                        skip == null ? null : skip.balanceAt());
            }

            resultMapper.insert(rr);
            if (record.getId() == null) {
                recordMapper.insert(record);
            } else {
                recordMapper.updateById(record);
            }
        }

        // 7) 结转流水落库
        for (TransferOutcome t : result.transfers()) {
            QuotaTransferLog tl = new QuotaTransferLog();
            tl.setRunId(runId);
            tl.setSourcePlanId(t.fromPlanId());
            tl.setJuniorSchoolId(t.fromJuniorSchoolId());
            tl.setTargetPlanId(t.toPlanId());
            tl.setTransferredQuota(t.quota());
            tl.setTransferReason(batchText(toDbBatch(t.fromBatch())) + "剩余名额结转至第三批统招计划");
            transferMapper.insert(tl);
        }

        // 8) 运行标记成功
        run.setStatus(1);
        run.setFinishedAt(LocalDateTime.now());
        runMapper.updateById(run);

        // 9) 组装返回（前端进度页 + 详情页首屏）
        List<AdmissionResult> runResults = resultMapper.selectList(
                new QueryWrapper<AdmissionResult>().eq("run_id", runId));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("runId", runId);
        data.put("valid", true);
        data.put("batchCounts", countByBatch(runResults));
        data.put("summary", buildSummary(runResults, students.size()));
        data.put("planGroups", buildPlanGroups(runId, runResults, plans, schools));
        data.put("transfers", buildTransfers(runId, plans, schools));
        return data;
    }

    // =====================================================================
    // 二、总览 / 日志 / 结转 / 单生查询 / 统计
    // =====================================================================

    /** 运行历史列表 */
    public List<AdmissionRun> listRuns() {
        return runMapper.selectList(new QueryWrapper<AdmissionRun>().orderByDesc("id"));
    }

    /**
     * 录取详情总览：不传 runId 时取最近一次成功运行。
     * 返回 summary / planGroups / admitted / unadmitted / transfers。
     */
    public Map<String, Object> overview(Long runId) {
        AdmissionRun run = resolveRun(runId);
        Map<String, Object> resp = new LinkedHashMap<>();
        if (run == null) {
            resp.put("hasRun", false);
            return resp;
        }
        long rid = run.getId();
        List<AdmissionResult> results = resultMapper.selectList(
                new QueryWrapper<AdmissionResult>().eq("run_id", rid).orderByAsc("id"));
        List<Student> students = studentMapper.selectList(null);
        List<HighSchool> schools = highSchoolMapper.selectList(null);
        List<AdmissionPlan> plans = planMapper.selectList(null);

        Map<Long, Student> stuMap = students.stream()
                .collect(Collectors.toMap(Student::getId, s -> s));
        Map<Long, HighSchool> schMap = schools.stream()
                .collect(Collectors.toMap(HighSchool::getId, s -> s));
        Map<Long, AdmissionPlan> planMap = plans.stream()
                .collect(Collectors.toMap(AdmissionPlan::getId, p -> p));

        resp.put("hasRun", true);
        resp.put("run", run);
        resp.put("summary", buildSummary(results, students.size()));
        resp.put("planGroups", buildPlanGroups(rid, results, plans, schools));
        resp.put("transfers", buildTransfers(rid, plans, schools));

        List<Map<String, Object>> admitted = new ArrayList<>();
        List<Map<String, Object>> unadmitted = new ArrayList<>();
        for (AdmissionResult r : results) {
            Student stu = stuMap.get(r.getStudentId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("studentId", r.getStudentId());
            row.put("studentName", stu == null ? String.valueOf(r.getStudentId()) : stu.getName());
            row.put("score", r.getScoreSnapshot());
            row.put("tieBreakNo", r.getTieBreakSnapshot());
            row.put("batch", r.getBatch());
            row.put("batchText", batchText(r.getBatch()));
            row.put("volunteerSort", r.getVolunteerSort());
            row.put("admitOrder", r.getAdmitOrder());
            row.put("reason", r.getResultReason());
            if (Boolean.TRUE.equals(r.getIsAdmit())) {
                AdmissionPlan p = r.getPlanId() == null ? null : planMap.get(r.getPlanId());
                HighSchool hs = p == null ? null : schMap.get(p.getSchoolId());
                row.put("schoolName", hs == null ? "" : hs.getSchoolName());
                row.put("planId", r.getPlanId());
                admitted.add(row);
            } else {
                unadmitted.add(row);
            }
        }
        // 录取名单按投档顺序排列，末位考生即组内 admitOrder 最大者
        admitted.sort(Comparator.comparingInt(o -> (Integer) o.getOrDefault("admitOrder", 0)));
        resp.put("admitted", admitted);
        resp.put("unadmitted", unadmitted);
        return resp;
    }

    /** 投档过程日志（可按学生过滤），按 id 升序还原处理先后 */
    public List<Map<String, Object>> logs(Long runId, Long studentId) {
        AdmissionRun run = resolveRun(runId);
        if (run == null) {
            return List.of();
        }
        QueryWrapper<AdmissionLog> qw = new QueryWrapper<AdmissionLog>()
                .eq("run_id", run.getId()).orderByAsc("id");
        if (studentId != null) {
            qw.eq("student_id", studentId);
        }
        List<AdmissionLog> logs = logMapper.selectList(qw);

        Map<Long, Student> stuMap = studentMapper.selectList(null).stream()
                .collect(Collectors.toMap(Student::getId, s -> s));
        Map<Long, AdmissionPlan> planMap = planMapper.selectList(null).stream()
                .collect(Collectors.toMap(AdmissionPlan::getId, p -> p));
        Map<Long, HighSchool> schMap = highSchoolMapper.selectList(null).stream()
                .collect(Collectors.toMap(HighSchool::getId, s -> s));

        List<Map<String, Object>> list = new ArrayList<>();
        for (AdmissionLog l : logs) {
            Map<String, Object> row = new LinkedHashMap<>();
            Student stu = stuMap.get(l.getStudentId());
            row.put("id", l.getId());
            row.put("studentId", l.getStudentId());
            row.put("studentName", stu == null ? String.valueOf(l.getStudentId()) : stu.getName());
            row.put("score", stu == null ? null : stu.getScore());
            row.put("actionStatus", l.getActionStatus());
            row.put("actionText", Integer.valueOf(1).equals(l.getActionStatus()) ? "录取" : "跳过");
            row.put("batchText", batchText(l.getBatch()));
            row.put("volunteerSort", l.getVolunteerSort());
            row.put("reasonCode", l.getReasonCode());
            row.put("reasonDetail", l.getReasonDetail());
            row.put("quotaAfter", l.getQuotaAfter());
            AdmissionPlan p = l.getPlanId() == null ? null : planMap.get(l.getPlanId());
            if (p != null) {
                HighSchool hs = schMap.get(p.getSchoolId());
                row.put("planName", (hs == null ? "" : hs.getSchoolName()) + "·" + batchText(p.getBatch()));
            }
            list.add(row);
        }
        return list;
    }

    /** 单个考生查询（保持 Query.vue 使用的字段名不变，并补充原因/计划） */
    public Map<String, Object> queryStudent(Long studentId) {
        Student student = studentMapper.selectById(studentId);
        Map<String, Object> data = new LinkedHashMap<>();
        if (student == null) {
            return null;
        }
        data.put("studentName", student.getName());
        data.put("score", student.getScore());

        AdmissionRun latest = resolveRun(null);
        AdmissionResult rr = null;
        if (latest != null) {
            rr = resultMapper.selectOne(new QueryWrapper<AdmissionResult>()
                    .eq("run_id", latest.getId())
                    .eq("student_id", studentId).last("LIMIT 1"));
        }

        boolean admitted = rr != null && Boolean.TRUE.equals(rr.getIsAdmit());
        data.put("hasResult", rr != null);
        data.put("isAdmitted", admitted);

        if (rr != null) {
            data.put("batch", batchText(rr.getBatch()));
            data.put("volunteerSort", rr.getVolunteerSort() == null ? 1 : rr.getVolunteerSort());
            data.put("reason", rr.getResultReason());
            if (admitted && rr.getPlanId() != null) {
                AdmissionPlan p = planMapper.selectById(rr.getPlanId());
                if (p != null) {
                    HighSchool hs = highSchoolMapper.selectById(p.getSchoolId());
                    data.put("admittedSchool", hs == null ? "未知学校" : hs.getSchoolName());
                }
            } else {
                data.put("admittedSchool", "");
            }
        } else {
            // 还没跑过模拟：回退展示 admission_record（若有）
            AdmissionRecord record = recordMapper.selectOne(
                    new QueryWrapper<AdmissionRecord>().eq("student_id", studentId).last("LIMIT 1"));
            if (record != null && Boolean.TRUE.equals(record.getIsAdmit())) {
                data.put("isAdmitted", true);
                HighSchool hs = record.getSchoolId() == null ? null
                        : highSchoolMapper.selectById(record.getSchoolId());
                data.put("admittedSchool", hs == null ? "未知学校" : hs.getSchoolName());
                data.put("batch", batchText(record.getBatch()));
                // admission_record 只存了志愿ID，志愿序号要回查 volunteer_form
                Integer sort = 1;
                if (record.getVolunteerId() != null) {
                    VolunteerForm hitVol = volunteerMapper.selectById(record.getVolunteerId());
                    if (hitVol != null && hitVol.getSort() != null) {
                        sort = hitVol.getSort();
                    }
                }
                data.put("volunteerSort", sort);
                data.put("reason", record.getReasonDetail());
            } else {
                data.put("admittedSchool", "");
                data.put("batch", "");
                data.put("volunteerSort", 1);
                data.put("reason", "尚未运行模拟或该生未被录取");
            }
        }
        return data;
    }

    /** 统计：优先取最近一次运行结果，没有运行记录时回退 admission_record */
    public Map<String, Object> statistics() {
        long total = studentMapper.selectCount(null);
        AdmissionRun latest = resolveRun(null);
        long admitted;
        if (latest != null) {
            admitted = resultMapper.selectCount(new QueryWrapper<AdmissionResult>()
                    .eq("run_id", latest.getId()).eq("is_admit", true));
        } else {
            admitted = recordMapper.selectCount(
                    new QueryWrapper<AdmissionRecord>().eq("is_admit", true));
        }
        long unadmitted = total - admitted;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", total);
        data.put("admitted", admitted);
        data.put("unadmitted", Math.max(unadmitted, 0));
        data.put("rate", total == 0 ? 0 : Math.round((double) admitted / total * 100));
        data.put("runId", latest == null ? null : latest.getId());
        return data;
    }

    // =====================================================================
    // 三、私有辅助：映射 / 汇总 / 编码转换
    // =====================================================================

    private AdmissionRun resolveRun(Long runId) {
        if (runId != null) {
            return runMapper.selectById(runId);
        }
        return runMapper.selectOne(new QueryWrapper<AdmissionRun>()
                .eq("status", 1).orderByDesc("id").last("LIMIT 1"));
    }

    private void writeLog(long runId, long studentId, Long volunteerId, Long planId,
                          Integer dbBatch, Integer seq, Integer processOrder, int action,
                          String code, String detail, Integer before, Integer after) {
        AdmissionLog log = new AdmissionLog();
        log.setRunId(runId);
        log.setStudentId(studentId);
        log.setVolunteerId(volunteerId);
        log.setPlanId(planId);
        log.setBatch(dbBatch);
        log.setVolunteerSort(seq);
        log.setProcessOrder(processOrder);
        log.setActionStatus(action);
        log.setReasonCode(code);
        log.setReasonDetail(detail);
        log.setQuotaBefore(before);
        log.setQuotaAfter(after);
        logMapper.insert(log);
    }

    private Map<String, Object> buildSummary(List<AdmissionResult> results, int totalStudents) {
        long admitted = results.stream().filter(r -> Boolean.TRUE.equals(r.getIsAdmit())).count();
        // admission_result 只存中文原因，低于控制线的考生原因固定含“最低控制线”
        long belowLine = results.stream()
                .filter(r -> !Boolean.TRUE.equals(r.getIsAdmit())
                        && r.getResultReason() != null
                        && r.getResultReason().contains("最低控制线"))
                .count();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", totalStudents);
        summary.put("resultRows", results.size());
        summary.put("admitted", admitted);
        summary.put("unadmitted", results.size() - admitted);
        summary.put("belowLine", belowLine);
        return summary;
    }

    /** 按库批次 0~3 统计录取人数，返回 batch0Count..batch3Count */
    private Map<String, Integer> countByBatch(List<AdmissionResult> results) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (int b = 0; b <= 3; b++) {
            final int bb = b;
            counts.put("batch" + b + "Count",
                    (int) results.stream()
                            .filter(r -> Boolean.TRUE.equals(r.getIsAdmit())
                                    && r.getBatch() != null && r.getBatch() == bb)
                            .count());
        }
        return counts;
    }

    /** 按计划聚合：名额、转入转出、录取数、最低分、末位考生 */
    private List<Map<String, Object>> buildPlanGroups(
            long runId, List<AdmissionResult> results,
            List<AdmissionPlan> plans, List<HighSchool> schools) {
        Map<Long, HighSchool> schMap = schools.stream()
                .collect(Collectors.toMap(HighSchool::getId, s -> s));

        List<QuotaTransferLog> transfers = transferMapper.selectList(
                new QueryWrapper<QuotaTransferLog>().eq("run_id", runId));
        Map<Long, Integer> transferIn = new HashMap<>();
        Map<Long, Integer> transferOut = new HashMap<>();
        for (QuotaTransferLog t : transfers) {
            transferIn.merge(t.getTargetPlanId(), t.getTransferredQuota(), Integer::sum);
            transferOut.merge(t.getSourcePlanId(), t.getTransferredQuota(), Integer::sum);
        }

        // 学生分数/姓名索引（最低分、末位展示用）
        Map<Long, Student> stuMap = studentMapper.selectList(null).stream()
                .collect(Collectors.toMap(Student::getId, s -> s));

        List<Map<String, Object>> groups = new ArrayList<>();
        for (AdmissionPlan p : plans) {
            List<AdmissionResult> admitted = results.stream()
                    .filter(r -> Boolean.TRUE.equals(r.getIsAdmit())
                            && p.getId().equals(r.getPlanId()))
                    .toList();

            int admittedCount = admitted.size();
            int in = transferIn.getOrDefault(p.getId(), 0);
            int out = transferOut.getOrDefault(p.getId(), 0);
            int remaining = p.getInitialQuota() + in - out - admittedCount;

            Integer minScore = admitted.stream()
                    .map(AdmissionResult::getScoreSnapshot)
                    .filter(java.util.Objects::nonNull)
                    .min(Integer::compareTo).orElse(null);

            // 末位考生 = 该计划内 admitOrder 最大者（注意：不一定是最低分）
            AdmissionResult last = admitted.stream()
                    .filter(r -> r.getAdmitOrder() != null)
                    .max(Comparator.comparingInt(AdmissionResult::getAdmitOrder))
                    .orElse(null);

            HighSchool hs = schMap.get(p.getSchoolId());
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("planId", p.getId());
            g.put("schoolName", hs == null ? "" : hs.getSchoolName());
            g.put("batch", p.getBatch());
            g.put("batchText", batchText(p.getBatch()));
            g.put("initialQuota", p.getInitialQuota());
            g.put("transferIn", in);
            g.put("transferOut", out);
            g.put("admitted", admittedCount);
            g.put("remaining", remaining);
            g.put("minScore", minScore);
            if (last != null) {
                Student lastStu = stuMap.get(last.getStudentId());
                g.put("lastStudentName", lastStu == null ? "" : lastStu.getName());
                g.put("lastScore", last.getScoreSnapshot());
                g.put("lastVolunteerSort", last.getVolunteerSort());
            }
            groups.add(g);
        }
        return groups;
    }

    /** 结转流水（带学校/批次名） */
    private List<Map<String, Object>> buildTransfers(
            long runId, List<AdmissionPlan> plans, List<HighSchool> schools) {
        Map<Long, AdmissionPlan> planMap = plans.stream()
                .collect(Collectors.toMap(AdmissionPlan::getId, p -> p));
        Map<Long, HighSchool> schMap = schools.stream()
                .collect(Collectors.toMap(HighSchool::getId, s -> s));

        List<QuotaTransferLog> list = transferMapper.selectList(
                new QueryWrapper<QuotaTransferLog>().eq("run_id", runId).orderByAsc("id"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (QuotaTransferLog t : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", t.getId());
            row.put("quota", t.getTransferredQuota());
            row.put("reason", t.getTransferReason());
            row.put("sourceName", planDisplayName(t.getSourcePlanId(), planMap, schMap));
            row.put("targetName", planDisplayName(t.getTargetPlanId(), planMap, schMap));
            rows.add(row);
        }
        return rows;
    }

    private String planDisplayName(Long planId, Map<Long, AdmissionPlan> planMap,
                                   Map<Long, HighSchool> schMap) {
        if (planId == null) {
            return "";
        }
        AdmissionPlan p = planMap.get(planId);
        if (p == null) {
            return "计划#" + planId;
        }
        HighSchool hs = schMap.get(p.getSchoolId());
        return (hs == null ? "" : hs.getSchoolName()) + "·" + batchText(p.getBatch());
    }

    // ---- 实体 → 引擎快照 ----

    private SnapshotSchool toSnapshotSchool(HighSchool s) {
        // regular_batch 库编码 2=第三批 3=第四批；引擎 unifiedBatch 用 3/4
        int unified;
        if (s.getRegularBatch() != null) {
            unified = s.getRegularBatch() + 1; // 2→3, 3→4
        } else {
            unified = Integer.valueOf(2).equals(s.getSchoolType()) ? 4 : 3;
        }
        SnapshotSchool.SchoolType type = Integer.valueOf(2).equals(s.getSchoolType())
                ? SnapshotSchool.SchoolType.NON_DEMONSTRATION
                : SnapshotSchool.SchoolType.DEMONSTRATION;
        // 是否有自招/名额计划由 admission_plan 决定，这里给 true 不影响引擎（引擎按计划类别筛选）
        return new SnapshotSchool(s.getId(), String.valueOf(s.getId()),
                s.getSchoolName(), type, unified, true, true);
    }

    private SnapshotStudent toSnapshotStudent(Student s) {
        return new SnapshotStudent(
                s.getId(),
                String.valueOf(s.getId()),
                s.getName(),
                s.getJuniorSchoolId() == null ? 0L : s.getJuniorSchoolId(),
                s.getScore() == null ? 0 : s.getScore(),
                s.getTieBreakNo() == null ? 0 : s.getTieBreakNo());
    }

    private SnapshotPlan toSnapshotPlan(AdmissionPlan p, List<QuotaAllocation> allocations) {
        int engineBatch = toEngineBatch(p.getBatch());
        SnapshotPlan.PlanCategory category = switch (engineBatch) {
            case 1 -> SnapshotPlan.PlanCategory.SELF_ENROLL;
            case 2 -> SnapshotPlan.PlanCategory.QUOTA_ALLOC;
            case 3 -> SnapshotPlan.PlanCategory.UNIFIED_THIRD;
            default -> SnapshotPlan.PlanCategory.UNIFIED_FOURTH;
        };
        List<SnapshotQuotaAllocation> qa = allocations.stream()
                .map(a -> new SnapshotQuotaAllocation(a.getJuniorSchoolId(), a.getQuota()))
                .toList();
        return new SnapshotPlan(
                p.getId(),
                p.getSchoolId(),
                engineBatch,
                category,
                p.getInitialQuota() == null ? 0 : p.getInitialQuota(),
                p.getControlLine() == null ? 0 : p.getControlLine(),
                qa);
    }

    // ---- 编码/文案 ----

    /** 库批次(0~3) → 引擎批次(1~4)；null 按 0 处理仅用于志愿等非空场景 */
    private int toEngineBatch(Integer dbBatch) {
        return (dbBatch == null ? 0 : dbBatch) + 1;
    }

    /** 引擎批次(1~4) → 库批次(0~3) */
    private int toDbBatch(int engineBatch) {
        return engineBatch - 1;
    }

    private Integer toDbBatchOrNull(int engineBatch) {
        // 引擎 BELOW_L 等场景用 batch=0 占位，转换后为 -1，此时返回 null
        int db = engineBatch - 1;
        return db < 0 ? null : db;
    }

    private String volKey(long studentId, Integer dbBatch, Integer sort) {
        return studentId + "|" + dbBatch + "|" + sort;
    }

    /** 库批次编码转中文（前端展示统一口径） */
    public static String batchText(Integer dbBatch) {
        if (dbBatch == null) {
            return "未参与";
        }
        return switch (dbBatch) {
            case 0 -> "自主招生";
            case 1 -> "名额分配";
            case 2 -> "第三批统招";
            case 3 -> "第四批统招";
            default -> "批次" + dbBatch;
        };
    }
}
