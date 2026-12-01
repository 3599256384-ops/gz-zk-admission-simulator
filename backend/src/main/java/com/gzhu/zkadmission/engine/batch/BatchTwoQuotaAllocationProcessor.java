package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.GradientTable;
import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQuotaAllocation;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import com.gzhu.zkadmission.engine.model.TransferOutcome;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 第二批：名额分配处理器（docs/01 §3.2 + §5）。
 *
 * 与统招的差异只有一点：竞争单元不是整个计划，而是"高中 × 初中"——
 * 每所初中分到的名额互相隔离，A中 的名额满了不能用 B中 的（T07）。
 * 遍历顺序与统招一致：梯度 → 志愿序号 → 计划单元；单元内总分降序、同分序号升序。
 *
 * 批末结转：按高中汇总各初中剩余名额，一次性转入该校第三批统招计划，
 * 只结转一次（T08）。
 */
public class BatchTwoQuotaAllocationProcessor {

    public void process(EngineContext ctx, BatchState state) {
        // ---------- 准备查询索引 ----------
        List<GradientTable.GradientBand> bands =
                GradientTable.build(ctx.params().g1(), ctx.params().delta(), ctx.params().l());

        Map<Long, SnapshotStudent> studentById = new HashMap<>();
        for (SnapshotStudent s : ctx.students()) {
            studentById.put(s.id(), s);
        }

        // 第二批志愿索引：schoolId#seq -> 该位置的全部志愿
        Map<String, List<SnapshotVolunteer>> volsByKey = new HashMap<>();
        for (SnapshotVolunteer v : ctx.volunteers()) {
            if (v.batch() == 2) {
                volsByKey.computeIfAbsent(v.highSchoolId() + "#" + v.seq(), k -> new ArrayList<>())
                        .add(v);
            }
        }

        List<SnapshotPlan> batchTwoPlans = new ArrayList<>();
        for (SnapshotPlan p : ctx.plans()) {
            if (p.category() == SnapshotPlan.PlanCategory.QUOTA_ALLOC) {
                batchTwoPlans.add(p);
            }
        }

        // ---------- 核心循环：梯度 → 志愿序号 → 计划 → 子计划单元 ----------
        for (GradientTable.GradientBand band : bands) {
            for (int seq = 1; seq <= 3; seq++) {
                for (SnapshotPlan plan : batchTwoPlans) {
                    for (SnapshotQuotaAllocation qa : plan.quotaAllocations()) {
                        BatchState.QuotaKey key = new BatchState.QuotaKey(plan.id(), qa.juniorSchoolId());
                        List<SnapshotVolunteer> vols =
                                volsByKey.get(plan.highSchoolId() + "#" + seq);
                        if (vols == null) {
                            continue;
                        }

                        // 收集候选：志愿匹配 ∧ 初中匹配（名额隔离 T07）∧ 梯度带 ∧ 未录取 ∧ 过线
                        List<SnapshotStudent> candidates = new ArrayList<>();
                        for (SnapshotVolunteer v : vols) {
                            SnapshotStudent s = studentById.get(v.studentId());
                            if (s == null) {
                                continue;
                            }
                            if (s.juniorSchoolId() != qa.juniorSchoolId()) {
                                continue;   // 不属于本单元所在初中，跳过
                            }
                            if (!band.contains(s.totalScore())) {
                                continue;
                            }
                            if (state.isAdmitted(s.id())) {
                                continue;
                            }
                            int line = plan.controlLine() == 0 ? ctx.params().l() : plan.controlLine();
                            if (s.totalScore() < line) {
                                continue;
                            }
                            candidates.add(s);
                        }

                        candidates.sort(Comparator
                                .comparingInt(SnapshotStudent::totalScore).reversed()
                                .thenComparingInt(SnapshotStudent::tieBreakNo));

                        // 依序录取至本单元满额
                        for (SnapshotStudent s : candidates) {
                            int unitBalance = state.quotaBalance.getOrDefault(key, 0);
                            if (unitBalance <= 0) {
                                state.skips.add(new SkipOutcome(
                                        s.id(), plan.id(), 2, seq, SkipReason.QUOTA_FULL, 0));
                                continue;
                            }
                            // 单元余额与计划余额同步扣减，保证批末能正确汇总剩余
                            state.quotaBalance.put(key, unitBalance - 1);
                            state.planBalance.put(plan.id(),
                                    state.planBalance.getOrDefault(plan.id(), 0) - 1);
                            state.markAdmitted(s.id());
                            state.admissions.add(new AdmissionOutcome(
                                    s.id(), s.studentNo(), s.name(),
                                    plan.highSchoolId(), plan.id(), 2, seq,
                                    state.allocateAdmitSeq(), s.totalScore(), s.tieBreakNo()));
                        }
                    }
                }
            }
        }

        // ---------- 批末结转（只一次）：按高中汇总各初中剩余 → 本校第三批统招 ----------
        for (SnapshotPlan plan : batchTwoPlans) {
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
                    state.transfers.add(new TransferOutcome(plan.id(), 2, null, target.id(), remaining));
                }
            }
        }
    }
}
