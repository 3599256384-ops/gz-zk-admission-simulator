package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQualification;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import com.gzhu.zkadmission.engine.model.TransferOutcome;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 第一批：自主招生处理器（docs/01 §3.1）。
 *
 * 与统招完全不同：不看梯度、不按志愿轮次，只看两样——
 * 1. 是否在学校的资格名单里；
 * 2. 名单上的考核排名（rankNo），按排名升序录到名额满。
 * 此外总分必须达到计划控制线。
 *
 * 批末结转：第一批剩余名额并入本校第三批统招计划
 * （任务书第三章第 4 节：第一、二批结束后未完成名额并入第三批，只结转一次）。
 */
public class BatchOneSelfEnrollProcessor {

    public void process(EngineContext ctx, BatchState state) {
        // ---------- 准备查询索引 ----------
        // 考生表
        Map<Long, SnapshotStudent> studentById = new HashMap<>();
        for (SnapshotStudent s : ctx.students()) {
            studentById.put(s.id(), s);
        }

        // 资格名单按高中分组：highSchoolId -> (studentId -> rankNo)
        Map<Long, Map<Long, Integer>> rankBySchool = new HashMap<>();
        for (SnapshotQualification q : ctx.qualifications()) {
            rankBySchool.computeIfAbsent(q.highSchoolId(), k -> new HashMap<>())
                    .put(q.studentId(), q.rankNo());
        }

        // 第一批志愿按高中分组（V4 已保证同一考生同批不重复报同校，
        // 所以可以直接用 studentId -> 志愿 的映射）
        Map<Long, Map<Long, SnapshotVolunteer>> volBySchool = new HashMap<>();
        for (SnapshotVolunteer v : ctx.volunteers()) {
            if (v.batch() == 1) {
                volBySchool.computeIfAbsent(v.highSchoolId(), k -> new HashMap<>())
                        .put(v.studentId(), v);
            }
        }

        // ---------- 逐个自招计划处理 ----------
        for (SnapshotPlan plan : ctx.plans()) {
            if (plan.category() != SnapshotPlan.PlanCategory.SELF_ENROLL) {
                continue;
            }
            // 控制线：0 是哨兵值，表示直接用全局 L
            int line = plan.controlLine() == 0 ? ctx.params().l() : plan.controlLine();
            Map<Long, Integer> ranks = rankBySchool.getOrDefault(plan.highSchoolId(), Map.of());
            Map<Long, SnapshotVolunteer> vols = volBySchool.getOrDefault(plan.highSchoolId(), Map.of());

            // 1) 逐人判定填报了该校第一批的考生
            List<SnapshotQualification> eligible = new ArrayList<>();
            for (SnapshotVolunteer v : vols.values()) {
                SnapshotStudent s = studentById.get(v.studentId());
                if (s == null) {
                    continue;
                }
                if (state.isAdmitted(s.id())) {
                    continue;   // 防御性判断：第一批理论上是首个批次，无人已被录取
                }
                Integer rank = ranks.get(s.id());
                if (rank == null) {
                    // 填报了但不在资格名单 → 不录取（T05）
                    state.skips.add(new SkipOutcome(
                            s.id(), plan.id(), 1, v.seq(), SkipReason.NOT_QUALIFIED, null));
                    continue;
                }
                if (s.totalScore() < line) {
                    // 在名单但分数不够控制线 → 不录取
                    state.skips.add(new SkipOutcome(
                            s.id(), plan.id(), 1, v.seq(), SkipReason.BELOW_PLAN_LINE, null));
                    continue;
                }
                // 过关者进入候选，录取顺序只看考核排名
                eligible.add(new SnapshotQualification(s.id(), plan.highSchoolId(), rank));
            }

            // 2) 按考核排名升序录取（rankNo 越小越靠前；同一高中内唯一，V8 已保证）
            eligible.sort(Comparator.comparingInt(SnapshotQualification::rankNo));
            for (SnapshotQualification q : eligible) {
                SnapshotStudent s = studentById.get(q.studentId());
                int balance = state.planBalance.getOrDefault(plan.id(), 0);
                if (balance <= 0) {
                    state.skips.add(new SkipOutcome(
                            s.id(), plan.id(), 1, vols.get(s.id()).seq(), SkipReason.QUOTA_FULL, 0));
                    continue;
                }
                // 录取动作四件套：扣名额 → 标记已录取 → 领投档序号 → 记录取结果
                state.planBalance.put(plan.id(), balance - 1);
                state.markAdmitted(s.id());
                state.admissions.add(new AdmissionOutcome(
                        s.id(), s.studentNo(), s.name(),
                        plan.highSchoolId(), plan.id(), 1,
                        vols.get(s.id()).seq(),
                        state.allocateAdmitSeq(), s.totalScore(), s.tieBreakNo()));
            }

            // 3) 批末结转：剩余名额一次性转入本校第三批统招计划
            int remaining = state.planBalance.getOrDefault(plan.id(), 0);
            if (remaining > 0) {
                SnapshotPlan target = null;
                for (SnapshotPlan t : ctx.plans()) {
                    if (t.highSchoolId() == plan.highSchoolId()
                            && t.category() == SnapshotPlan.PlanCategory.UNIFIED_THIRD) {
                        target = t;
                        break;
                    }
                }
                if (target != null) {
                    state.planBalance.put(target.id(),
                            state.planBalance.getOrDefault(target.id(), 0) + remaining);
                    state.planBalance.put(plan.id(), 0);
                    state.transfers.add(new TransferOutcome(plan.id(), 1, null, target.id(), remaining));
                }
            }
        }
    }
}
