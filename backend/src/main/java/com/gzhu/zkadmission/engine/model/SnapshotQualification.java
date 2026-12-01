package com.gzhu.zkadmission.engine.model;

/**
 * 自主招生资格快照（对应 self_enroll_qualification 表）。
 * 录取条件：填报该校第一批志愿 ∧ 在该校资格名单内 ∧ 总分≥计划控制线。
 * 按 rankNo 升序录取至满额；同一高中内排名唯一（校验 V8）。
 */
public record SnapshotQualification(
        long studentId,
        long highSchoolId,
        int rankNo
) {
}
