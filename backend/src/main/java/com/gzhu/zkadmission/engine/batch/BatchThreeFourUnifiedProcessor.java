package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.GradientTable;
import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 第三/四批：统招处理器（两批规则完全一致，只是计划集合不同）。
 *
 * 处理顺序（任务书核心算法）：
 * for 梯度带 in 梯度表:            ← 高梯度优先（T01）
 *     for 志愿序号 in 1..6:        ← 同梯度内志愿优先（T02）
 *         for 计划 in 本批计划:     ← 各计划独立竞争，互不影响
 *             候选 = 志愿(batch=本批, seq=当前, 该高中)
 *                    ∩ 总分落在当前梯度带
 *                    ∩ 未录取
 *                    ∩ 总分 >= 计划控制线
 *             按总分降序、同分序号升序，依序录取至计划满额（T03）
 *
 * 【最易错的点】任务书明令禁止"按考生总分排序后逐个扫描其全部志愿"，
 * 必须严格按 梯度 → 志愿序号 的双层顺序处理——本类就是按这个顺序写的。
 *
 * 边界说明：
 * - 第三批的余额是"初始 + 结转转入"（第一/二批处理器已加进 state.planBalance）；
 * - 第三、四批剩余名额不互转，直接保留为未完成计划；
 * - 低于 L 的考生不会落在任何梯度带里，天然不参与；
 *   他们的"不参与"原因（BELOW_L）由引擎收尾步骤统一补记，避免每轮重复写日志。
 */
public class BatchThreeFourUnifiedProcessor {

    /**
     * 执行本批投档。
     *
     * @param batch 3 或 4（决定筛哪些计划：UNIFIED_THIRD / UNIFIED_FOURTH）
     */
    public void process(EngineContext ctx, BatchState state, int batch) {
        // ---------- 准备阶段：梯度表 + 本批计划 + 查询用索引 ----------
        List<GradientTable.GradientBand> bands =
                GradientTable.build(ctx.params().g1(), ctx.params().delta(), ctx.params().l());

        List<SnapshotPlan> batchPlans = new ArrayList<>();
        for (SnapshotPlan p : ctx.plans()) {
            if (p.batch() == batch) {
                batchPlans.add(p);
            }
        }

        // 索引一：考生 id -> 考生（录取时取姓名/总分/同分序号）
        Map<Long, SnapshotStudent> studentById = new HashMap<>();
        for (SnapshotStudent s : ctx.students()) {
            studentById.put(s.id(), s);
        }

        // 索引二：schoolId#seq -> 该位置的全部志愿
        // 注意：不同考生可以填报同一个位置（同校同序号），所以值是"列表"；
        // 同一考生重复填报由 V4 拦截，这里不用防。
        Map<String, List<SnapshotVolunteer>> volunteersByKey = new HashMap<>();
        for (SnapshotVolunteer v : ctx.volunteers()) {
            if (v.batch() == batch) {
                volunteersByKey
                        .computeIfAbsent(v.highSchoolId() + "#" + v.seq(), k -> new ArrayList<>())
                        .add(v);
            }
        }

        // ---------- 核心三层循环：梯度 → 志愿序号 → 计划 ----------
        for (GradientTable.GradientBand band : bands) {
            for (int seq = 1; seq <= 6; seq++) {
                for (SnapshotPlan plan : batchPlans) {

                    // 1) 找到本计划本轮（当前志愿序号）的全部志愿；没人报直接跳过
                    List<SnapshotVolunteer> vols =
                            volunteersByKey.get(plan.highSchoolId() + "#" + seq);
                    if (vols == null) {
                        continue;
                    }

                    // 2) 收集候选：志愿匹配 ∧ 分数在当前梯度带 ∧ 未录取 ∧ 过控制线
                    List<SnapshotStudent> candidates = new ArrayList<>();
                    for (SnapshotVolunteer v : vols) {
                        SnapshotStudent s = studentById.get(v.studentId());
                        if (s == null) {
                            continue;   // V5 已保证志愿引用存在，这里只是兜底
                        }
                        if (!band.contains(s.totalScore())) {
                            continue;   // 分数必须落在当前梯度带，否则等下一梯度再考虑
                        }
                        if (state.isAdmitted(s.id())) {
                            continue;   // 前批次已录取，退出竞争
                        }
                        // 控制线：0 是哨兵值，表示直接用全局 L
                        int line = plan.controlLine() == 0 ? ctx.params().l() : plan.controlLine();
                        if (s.totalScore() < line) {
                            continue;
                        }
                        candidates.add(s);
                    }

                    // 3) 排序：总分降序；总分相同则同分序号升序（T03）
                    candidates.sort(Comparator
                            .comparingInt(SnapshotStudent::totalScore).reversed()
                            .thenComparingInt(SnapshotStudent::tieBreakNo));

                    // 4) 依序录取至名额满
                    for (SnapshotStudent s : candidates) {
                        int balance = state.planBalance.getOrDefault(plan.id(), 0);
                        if (balance <= 0) {
                            // 名额已满：记录跳过原因（结果查询页面的"未录取原因"数据来源）
                            state.skips.add(new SkipOutcome(
                                    s.id(), plan.id(), batch, seq, SkipReason.QUOTA_FULL, 0));
                            continue;
                        }
                        // 录取动作四件套：扣名额 → 标记已录取 → 领投档序号 → 记录取结果
                        state.planBalance.put(plan.id(), balance - 1);
                        state.markAdmitted(s.id());
                        state.admissions.add(new AdmissionOutcome(
                                s.id(), s.studentNo(), s.name(),
                                plan.highSchoolId(), plan.id(), batch, seq,
                                state.allocateAdmitSeq(), s.totalScore(), s.tieBreakNo()));
                    }
                }
            }
        }
    }
}
