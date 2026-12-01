package com.gzhu.zkadmission.engine.model;

/**
 * 名额分配子计划：某高中的名额分配计划分给某初中的名额数（对应 plan_quota 表）。
 * 这是第二批投档的竞争单元——不同初中的名额互相隔离（T07）。
 */
public record SnapshotQuotaAllocation(
        long juniorSchoolId,
        int quota
) {
}
