package com.gzhu.zkadmission.engine.model;

/**
 * 一条录取结果（对应 admission_record 表）。
 *
 * @param admitSeq 投档顺序号（全局递增）：录取发生的先后顺序；
 *                 某计划的"末位考生" = 该计划内 admitSeq 最大的那条记录
 *                 （注意：末位考生 ≠ 最低分考生，见 docs/03 §8，T10）
 */
public record AdmissionOutcome(
        long studentId,
        String studentNo,
        String studentName,
        long highSchoolId,
        long planId,
        int batch,
        int volunteerSeq,
        int admitSeq,
        int totalScore,
        int tieBreakNo
) {
}
