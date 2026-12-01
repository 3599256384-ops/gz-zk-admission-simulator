package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.batch.BatchOneSelfEnrollProcessor;
import com.gzhu.zkadmission.engine.batch.BatchThreeFourUnifiedProcessor;
import com.gzhu.zkadmission.engine.batch.BatchTwoQuotaAllocationProcessor;
import com.gzhu.zkadmission.engine.model.PlanStateOutcome;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.ValidationError;
import com.gzhu.zkadmission.engine.validator.PreRunValidator;

import java.util.ArrayList;
import java.util.List;

/**
 * 投档引擎实现：按任务书规则串起 校验 → 四批投档 → 结转 → 汇总 的完整流程。
 *
 * 流程（对应规则清单 docs/01 §2 伪代码）：
 * 1. 运行前校验 V1-V10，不通过立即返回 valid=false；
 * 2. 初始化运行状态（计划余额 = 初始名额）；
 * 3. 第一批 自主招生（资格名单 + 考核排名，不看梯度）+ 批末结转；
 * 4. 第二批 名额分配（高中×初中单元）+ 批末结转（只转第三批、只一次）；
 * 5. 第三批 统招（余额含结转转入）；
 * 6. 第四批 统招；
 * 7. 运行后校验系统约束①-⑤（任务书第五章，违反说明引擎有 bug，应抛异常）；
 * 8. 汇总计划账本、结转流水、跳过日志，组装 EngineResult。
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
            // TODO: 对 QUOTA_ALLOC 计划，把子计划名额填入 state.quotaBalance
            //       （key = new QuotaKey(plan.id(), allocation.juniorSchoolId())）
        }

        // ---------- 第 3~6 步：按批次投档 ----------
        batchOne.process(context, state);               // 第一批 自主招生 + 结转
        batchTwo.process(context, state);               // 第二批 名额分配 + 结转
        batchThreeFour.process(context, state, 3);      // 第三批 统招
        batchThreeFour.process(context, state, 4);      // 第四批 统招

        // ---------- 第 7 步：运行后校验系统约束 ----------
        // TODO: verifySystemConstraints(context, state)：
        //   ① 每名考生最多录取一次（admittedStudents 天然保证，再按 admissions 复查）
        //   ② 每计划录取数 ≤ 有效名额（余额不为负）
        //   ③ 每条录取对应有效志愿且满足资格与分数（录取时已保证，可抽验）
        //   ④ 初始 + 转入 - 转出 = 已录 + 剩余（逐计划核算）
        //   ⑤ 汇总统计与明细一致（录取总数 = 各计划录取数之和）
        // 违反任何一条说明引擎实现有 bug：throw new IllegalStateException(...)

        // ---------- 第 8 步：汇总结果 ----------
        List<PlanStateOutcome> planStates = new ArrayList<>();
        // TODO: 逐计划生成 PlanStateOutcome：
        //   transferredIn/transferredOut 由 state.transfers 按计划汇总；
        //   admitted 由 state.admissions 按计划计数；
        //   remaining = state.planBalance 当前值；
        //   并核对约束④：initial + in - out == admitted + remaining
        return new EngineResult(
                true,
                List.of(),
                state.admissions,
                planStates,
                state.transfers,
                state.skips
        );
    }
}
