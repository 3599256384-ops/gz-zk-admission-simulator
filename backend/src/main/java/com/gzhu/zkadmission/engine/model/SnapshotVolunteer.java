package com.gzhu.zkadmission.engine.model;

/**
 * 志愿快照（对应 volunteer 表）。
 * 投档顺序：批次 → 梯度 → 志愿序号 → 计划，同一计划内总分降序、同分序号升序。
 * 同一批次内同一高中不能重复填报（校验 V4）。
 */
public record SnapshotVolunteer(
        long studentId,
        int batch,
        int seq,
        long highSchoolId
) {
}
