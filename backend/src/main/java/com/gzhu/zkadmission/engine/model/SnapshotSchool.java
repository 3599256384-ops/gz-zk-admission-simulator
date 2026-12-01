package com.gzhu.zkadmission.engine.model;

/**
 * 高中快照（对应 high_school 表）。
 *
 * @param id             物理主键
 * @param schoolNo       学校编号（业务唯一）
 * @param name           学校名称
 * @param type           示范性 / 非示范
 * @param unifiedBatch   统招接收批次：3 = 第三批，4 = 第四批（每校只能其一，校验 V10）
 * @param hasSelfEnroll  是否有第一批自主招生资格
 * @param hasQuotaAlloc  是否有第二批名额分配
 */
public record SnapshotSchool(
        long id,
        String schoolNo,
        String name,
        SchoolType type,
        int unifiedBatch,
        boolean hasSelfEnroll,
        boolean hasQuotaAlloc
) {

    /** 高中类型：示范性高中在第三批统招，非示范高中在第四批统招（任务书简化范围） */
    public enum SchoolType {
        DEMONSTRATION,
        NON_DEMONSTRATION
    }
}
