package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;

/**
 * 第一批：自主招生处理器。
 *
 * 规则（docs/01 §3.1，与统招完全不同：不看梯度、不按志愿轮次）：
 * 1. 候选 = 填报该校第一批志愿 ∧ 在该校资格名单内 ∧ 总分 ≥ 该计划控制线；
 * 2. 按考核排名（rankNo）升序录取，直到计划满额；
 * 3. 批末结转：第一批剩余名额同样并入本校第三批统招计划
 *    （任务书第三章第 4 节：第一、二批结束后未完成名额并入第三批，只结转一次）。
 *
 * 伪代码：
 * for 每个 SELF_ENROLL 计划 P（高中 H）:
 *     控制线 = max(P.controlLine == 0 ? 全局L : P.controlLine, 全局L)
 *     候选 = 志愿(batch=1, 高中H) 的考生
 *            ∩ 资格(高中H) 的考生
 *            ∩ 总分 >= 控制线
 *     候选 按 rankNo 升序（同一高中内唯一，校验 V8 已保证）
 *     for 考生 in 候选:
 *         if 计划已满(state.planBalance): 记录跳过(QUOTA_FULL, balanceAt)
 *         else: 录取（state.admissions.add + markAdmitted + 余额-1 + allocateAdmitSeq）
 *     补写跳过日志：填报了但不在名单(NOT_QUALIFIED)/不过线(BELOW_PLAN_LINE/BELOW_L)
 * // 批末结转（只一次）：本计划剩余 > 0 时，
 * //   找到该校 UNIFIED_THIRD 计划 T，记 transfer 并把余额加到 T（与第二批结转同规则）
 */
public class BatchOneSelfEnrollProcessor {

    public void process(EngineContext ctx, BatchState state) {
        // TODO: 实现上述伪代码。
        // 提示：
        // - 找计划：ctx.plans() 里 category == SELF_ENROLL；
        // - 找资格：ctx.qualifications() 里 highSchoolId 匹配的 (studentId, rankNo)；
        // - 找志愿：ctx.volunteers() 里 batch == 1 且 highSchoolId 匹配；
        // - 余额从 state.planBalance 取（引擎入口已放入 initialQuota）。
    }
}
