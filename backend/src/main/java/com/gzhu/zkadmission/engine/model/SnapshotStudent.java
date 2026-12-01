package com.gzhu.zkadmission.engine.model;

/**
 * 考生快照（对应 student 表）。
 *
 * @param id             物理主键
 * @param studentNo      考生编号（业务唯一）
 * @param name           虚构姓名
 * @param juniorSchoolId 所属初中（决定第二批名额分配竞争范围，T07）
 * @param totalScore     中考总分，直接作为投档分（简化规则：不考虑加分与等级）
 * @param tieBreakNo     同分序号：同一总分内唯一，数值越小越优先
 */
public record SnapshotStudent(
        long id,
        String studentNo,
        String name,
        long juniorSchoolId,
        int totalScore,
        int tieBreakNo
) {
}
