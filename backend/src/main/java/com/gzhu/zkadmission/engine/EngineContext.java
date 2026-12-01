package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQualification;
import com.gzhu.zkadmission.engine.model.SnapshotSchool;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;

import java.util.List;

/**
 * 引擎输入 = 一次模拟运行的完整数据快照。
 *
 * 为什么用"快照"而不是直接传数据库实体？
 * - 引擎要求输入不可变（record 天然不可变），运行中途数据不会被改；
 * - Service 层负责"从数据库读实体 → 映射成快照 → 调引擎"，引擎与存储方案解耦；
 * - 测试可以直接 new 出这份结构，不需要数据库。
 *
 * @param params         规则参数（L / G1 / Δ / 年度 / 运行编号 / 数据版本）
 * @param schools        高中列表（含类型、统招批次、自招/名额分配标志）
 * @param students       考生列表（总分 + 同分序号）
 * @param plans          招生计划列表（含名额分配子计划）
 * @param qualifications 自主招生资格名单（考生 × 高中 × 考核排名）
 * @param volunteers     志愿列表（考生 × 批次 × 志愿序号 → 高中）
 */
public record EngineContext(
        RuleParams params,
        List<SnapshotSchool> schools,
        List<SnapshotStudent> students,
        List<SnapshotPlan> plans,
        List<SnapshotQualification> qualifications,
        List<SnapshotVolunteer> volunteers
) {
}
