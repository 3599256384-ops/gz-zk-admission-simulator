package com.gzhu.zkadmission.engine.model;

import java.util.List;

/**
 * 招生计划快照（对应 plan 表 + plan_quota 表）。
 *
 * @param id               物理主键
 * @param highSchoolId     所属高中
 * @param batch            批次：1/2/3/4
 * @param category         计划类别（与批次一一对应）
 * @param initialQuota     初始名额
 * @param controlLine      计划控制线（≥L，校验 V7）；0 表示取全局 L
 * @param quotaAllocations 名额分配子计划（仅第二批计划非空：高中×初中→名额数）
 */
public record SnapshotPlan(
        long id,
        long highSchoolId,
        int batch,
        PlanCategory category,
        int initialQuota,
        int controlLine,
        List<SnapshotQuotaAllocation> quotaAllocations
) {

    /** 计划类别：自主招生 / 名额分配 / 第三批统招 / 第四批统招 */
    public enum PlanCategory {
        SELF_ENROLL,
        QUOTA_ALLOC,
        UNIFIED_THIRD,
        UNIFIED_FOURTH
    }
}
