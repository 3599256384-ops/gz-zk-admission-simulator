package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;

/**
 * 第二批：名额分配处理器。
 *
 * 规则（docs/01 §3.2 + §5）：
 * 1. 竞争单元 = 高中名额计划 × 初中（SnapshotQuotaAllocation），
 *    不同初中的名额互相隔离（T07）；
 * 2. 遍历顺序与统招一致：梯度 → 志愿序号 → 计划单元；
 * 3. 单元内候选按总分降序、同分序号升序录取至该单元满额；
 * 4. 批末结转：按高中汇总各初中剩余名额，一次性转入该校第三批统招计划，
 *    只结转一次（T08）。
 *
 * 伪代码：
 * for 梯度带 in 梯度表:
 *     for 志愿序号 in 1..3:
 *         for 每个 QUOTA_ALLOC 计划 P（高中 H）:
 *             for 每个子计划 Q in P.quotaAllocations:
 *                 单元 = QuotaKey(P.id, Q.juniorSchoolId)
 *                 候选 = 志愿(batch=2, seq=当前, 高中H)
 *                        ∩ 考生所属初中 == Q.juniorSchoolId
 *                        ∩ 总分落在当前梯度带
 *                        ∩ 未录取（state.isAdmitted）
 *                        ∩ 总分 >= max(P.controlLine, 全局L)
 *                 按总分降序、同分序号升序，依序录取至 Q.quota 满额
 * // 批末结转（只一次）：
 * for 每个 QUOTA_ALLOC 计划 P:
 *     剩余 = Σ 各单元剩余
 *     if 剩余 > 0:
 *         找到 H 的 UNIFIED_THIRD 计划 T
 *         state.transfers 加一条(fromPlan=P, fromBatch=2, fromJunior=null, toPlan=T, quota=剩余)
 *         state.planBalance[T.id] += 剩余   // 有效计划数 = 初始 + 转入
 */
public class BatchTwoQuotaAllocationProcessor {

    public void process(EngineContext ctx, BatchState state) {
        // TODO: 实现上述伪代码。
        // 提示：
        // - 单元余额存 state.quotaBalance（key = QuotaKey(planId, juniorSchoolId)），
        //   由引擎入口按子计划填入初始值；
        // - 结转"只结转一次"：本处理器每次运行只执行一次批末结转，天然满足；
        //   重复运行会新建 state（T12 通过快照重建保证，不会叠加）。
    }
}
