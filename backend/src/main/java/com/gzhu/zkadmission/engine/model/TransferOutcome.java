package com.gzhu.zkadmission.engine.model;

/**
 * 结转流水（对应 transfer_log 表）。
 * 本课设规则：第一/二批剩余名额并入本校第三批统招计划，只结转一次；
 * 第二批先按高中汇总各初中剩余名额，再统一转入。
 *
 * @param fromPlanId         来源计划（第一/二批计划）
 * @param fromBatch          来源批次（1 或 2）
 * @param fromJuniorSchoolId 来源初中（预留字段：如需按初中细分结转时使用；
 *                           本课设按计划汇总结转，固定为 null）
 * @param toPlanId           去向计划（本校第三批统招计划）
 * @param quota              结转名额数
 */
public record TransferOutcome(
        long fromPlanId,
        int fromBatch,
        Long fromJuniorSchoolId,
        long toPlanId,
        int quota
) {
}
