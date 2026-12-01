package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.batch.BatchOneSelfEnrollProcessor;
import com.gzhu.zkadmission.engine.batch.BatchThreeFourUnifiedProcessor;
import com.gzhu.zkadmission.engine.batch.BatchTwoQuotaAllocationProcessor;
import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.PlanStateOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQuotaAllocation;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import com.gzhu.zkadmission.engine.model.TransferOutcome;
import com.gzhu.zkadmission.engine.model.ValidationError;
import com.gzhu.zkadmission.engine.validator.PreRunValidator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 投档引擎实现：按任务书规则串起 校验 → 四批投档 → 结转 → 汇总 的完整流程。
 *
 * 流程（对应规则清单 docs/01 §2 伪代码）：
 * 1. 运行前校验 V1-V10，不通过立即返回 valid=false，不执行任何录取；
 * 2. 初始化运行状态（计划余额 = 初始名额；第二批单元余额 = 子计划名额）；
 * 3. 第一批 自主招生（资格名单 + 考核排名）+ 批末结转；
 * 4. 第二批 名额分配（高中×初中单元）+ 批末结转（只转第三批、只一次）；
 * 5. 第三批 统招（余额含结转转入）；
 * 6. 第四批 统招；
 * 7. 运行后校验系统约束①-⑤（任务书第五章，违反说明引擎有 bug，应抛异常）；
 * 8. 汇总：低于 L 的未录取考生补记 BELOW_L、生成计划账本、组装结果。
 */
public class DefaultAdmissionEngine implements AdmissionEngine {

    private final PreRunValidator validator = new PreRunValidator();
    private final BatchOneSelfEnrollProcessor batchOne = new BatchOneSelfEnrollProcessor();
    private final BatchTwoQuotaAllocationProcessor batchTwo = new BatchTwoQuotaAllocationProcessor();
    private final BatchThreeFourUnifiedProcessor batchThreeFour = new BatchThreeFourUnifiedProcessor();

    @Override
    public EngineResult run(EngineContext context) {
        // ---------- 第 1 步：运行前校验 ----------
        List<ValidationError> errors = validator.validate(context);
        if (!errors.isEmpty()) {
            return new EngineResult(false, errors, List.of(), List.of(), List.of(), List.of());
        }

        // ---------- 第 2 步：初始化运行状态 ----------
        BatchState state = new BatchState();
        for (SnapshotPlan plan : context.plans()) {
            state.planBalance.put(plan.id(), plan.initialQuota());
            // 第二批的"高中×初中"单元余额：名额分配的真正竞争单位（T07 隔离）
            for (SnapshotQuotaAllocation qa : plan.quotaAllocations()) {
                state.quotaBalance.put(
                        new BatchState.QuotaKey(plan.id(), qa.juniorSchoolId()), qa.quota());
            }
        }

        // ---------- 第 3~6 步：按批次投档 ----------
        batchOne.process(context, state);               // 第一批 自主招生 + 结转
        batchTwo.process(context, state);               // 第二批 名额分配 + 结转
        batchThreeFour.process(context, state, 3);      // 第三批 统招
        batchThreeFour.process(context, state, 4);      // 第四批 统招

        // ---------- 第 7 步：运行后校验系统约束 ----------
        Map<Long, Integer> admittedCount = countAdmissionsByPlan(state);
        Map<Long, Integer> transferIn = new HashMap<>();
        Map<Long, Integer> transferOut = new HashMap<>();
        for (TransferOutcome t : state.transfers) {
            transferIn.merge(t.toPlanId(), t.quota(), Integer::sum);
            transferOut.merge(t.fromPlanId(), t.quota(), Integer::sum);
        }
        verifyPostConditions(context, state, admittedCount, transferIn, transferOut);

        // ---------- 第 8 步：汇总结果 ----------
        // 8.1 低于 L 的未录取考生补记"不参与录取"（避免在每个批次的轮次里重复记录）
        for (SnapshotStudent s : context.students()) {
            if (!state.isAdmitted(s.id()) && s.totalScore() < context.params().l()) {
                state.skips.add(new SkipOutcome(s.id(), null, 0, 0, SkipReason.BELOW_L, null));
            }
        }
        // 8.2 计划账本：初始 + 转入 - 转出 = 已录 + 剩余（约束④，此处只是如实汇总）
        List<PlanStateOutcome> planStates = new ArrayList<>();
        for (SnapshotPlan p : context.plans()) {
            planStates.add(new PlanStateOutcome(
                    p.id(),
                    p.initialQuota(),
                    transferIn.getOrDefault(p.id(), 0),
                    transferOut.getOrDefault(p.id(), 0),
                    admittedCount.getOrDefault(p.id(), 0),
                    state.planBalance.getOrDefault(p.id(), 0)));
        }
        return new EngineResult(
                true, List.of(), state.admissions, planStates, state.transfers, state.skips);
    }

    /** 按计划统计录取人数 */
    private Map<Long, Integer> countAdmissionsByPlan(BatchState state) {
        Map<Long, Integer> count = new HashMap<>();
        for (AdmissionOutcome a : state.admissions) {
            count.merge(a.planId(), 1, Integer::sum);
        }
        return count;
    }

    /**
     * 运行后校验任务书第五章系统约束①-⑤。
     * 这些约束在算法正确时必然成立——一旦违反，说明引擎本身有 bug，
     * 必须抛异常立即暴露，而不是静默返回错误结果。
     */
    private void verifyPostConditions(EngineContext ctx, BatchState state,
                                      Map<Long, Integer> admittedCount,
                                      Map<Long, Integer> transferIn,
                                      Map<Long, Integer> transferOut) {
        // ① 每名考生最多录取一次
        Set<Long> seen = new HashSet<>();
        for (AdmissionOutcome a : state.admissions) {
            if (!seen.add(a.studentId())) {
                throw new IllegalStateException("约束①违反：考生被重复录取 studentId=" + a.studentId());
            }
        }
        // ② 计划余额不为负
        for (Map.Entry<Long, Integer> e : state.planBalance.entrySet()) {
            if (e.getValue() < 0) {
                throw new IllegalStateException("约束②违反：计划余额为负 planId=" + e.getKey());
            }
        }
        // ③ 每条录取都对应一条有效志愿
        Set<String> volKeys = new HashSet<>();
        for (SnapshotVolunteer v : ctx.volunteers()) {
            volKeys.add(v.studentId() + "#" + v.batch() + "#" + v.highSchoolId());
        }
        for (AdmissionOutcome a : state.admissions) {
            if (!volKeys.contains(a.studentId() + "#" + a.batch() + "#" + a.highSchoolId())) {
                throw new IllegalStateException(
                        "约束③违反：录取缺少对应志愿 studentId=" + a.studentId());
            }
        }
        // ④ 账本平衡：初始 + 转入 - 转出 = 已录 + 剩余
        //（⑤ "录取总数 = 各计划录取数之和" 由 admittedCount 的统计方式天然保证）
        for (SnapshotPlan p : ctx.plans()) {
            int initial = p.initialQuota();
            int in = transferIn.getOrDefault(p.id(), 0);
            int out = transferOut.getOrDefault(p.id(), 0);
            int admitted = admittedCount.getOrDefault(p.id(), 0);
            int remaining = state.planBalance.getOrDefault(p.id(), 0);
            if (initial + in - out != admitted + remaining) {
                throw new IllegalStateException("约束④违反：计划账本不平衡 planId=" + p.id());
            }
        }
    }
}
