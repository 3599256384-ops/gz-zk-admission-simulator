package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQualification;
import com.gzhu.zkadmission.engine.model.SnapshotQuotaAllocation;
import com.gzhu.zkadmission.engine.model.SnapshotSchool;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;

import java.util.ArrayList;
import java.util.List;

/**
 * 测试数据工厂：把小数据集（docs/03，与 sql/seed-small.sql 逐行一致）
 * 构造成引擎输入快照，供所有引擎测试共用。
 *
 * 组员C 写 T01-T12 测试时直接复用本类；
 * 大规模演示数据由 C 的数据生成器产出，不放在这里。
 */
public final class TestDataFactory {

    private TestDataFactory() {
    }

    /** 志愿快照的快捷构造 */
    public static SnapshotVolunteer v(long studentId, int batch, int seq, long schoolId) {
        return new SnapshotVolunteer(studentId, batch, seq, schoolId);
    }

    /** 小数据集完整快照（18 考生 / 4 高中 / 6 计划 / 4 资格 / 68 志愿） */
    public static EngineContext smallDataset() {
        List<SnapshotSchool> schools = List.of(
                new SnapshotSchool(1, "H001", "华附", SnapshotSchool.SchoolType.DEMONSTRATION, 3, true, true),
                new SnapshotSchool(2, "H002", "实验", SnapshotSchool.SchoolType.DEMONSTRATION, 3, false, false),
                new SnapshotSchool(3, "H003", "广雅", SnapshotSchool.SchoolType.DEMONSTRATION, 3, false, false),
                new SnapshotSchool(4, "H004", "六中", SnapshotSchool.SchoolType.NON_DEMONSTRATION, 4, false, false));

        List<SnapshotStudent> students = List.of(
                new SnapshotStudent(1, "S01", "陈雨桐", 1, 708, 1),
                new SnapshotStudent(2, "S02", "林浩然", 1, 708, 2),
                new SnapshotStudent(3, "S03", "张梦琪", 1, 705, 3),
                new SnapshotStudent(4, "S04", "王子轩", 1, 660, 4),
                new SnapshotStudent(5, "S05", "李思远", 1, 705, 5),
                new SnapshotStudent(6, "S06", "赵欣怡", 1, 675, 6),
                new SnapshotStudent(7, "S07", "刘子墨", 1, 620, 7),
                new SnapshotStudent(8, "S08", "周嘉豪", 1, 680, 8),
                new SnapshotStudent(9, "S09", "吴若曦", 2, 715, 9),
                new SnapshotStudent(10, "S10", "郑凯文", 2, 720, 10),
                new SnapshotStudent(11, "S11", "孙语嫣", 2, 680, 11),
                new SnapshotStudent(12, "S12", "黄俊杰", 2, 715, 12),
                new SnapshotStudent(13, "S13", "徐梓涵", 2, 700, 13),
                new SnapshotStudent(14, "S14", "何宇飞", 2, 690, 14),
                new SnapshotStudent(15, "S15", "高紫萱", 2, 690, 15),
                new SnapshotStudent(16, "S16", "罗天翊", 2, 700, 16),
                new SnapshotStudent(17, "S17", "梁小满", 1, 599, 17),
                new SnapshotStudent(18, "S18", "谢安然", 1, 600, 18));

        List<SnapshotPlan> plans = List.of(
                new SnapshotPlan(1, 1, 1, SnapshotPlan.PlanCategory.SELF_ENROLL, 2, 700, List.of()),
                new SnapshotPlan(2, 1, 2, SnapshotPlan.PlanCategory.QUOTA_ALLOC, 3, 600,
                        List.of(new SnapshotQuotaAllocation(1, 1), new SnapshotQuotaAllocation(2, 2))),
                new SnapshotPlan(3, 1, 3, SnapshotPlan.PlanCategory.UNIFIED_THIRD, 1, 600, List.of()),
                new SnapshotPlan(4, 2, 3, SnapshotPlan.PlanCategory.UNIFIED_THIRD, 3, 600, List.of()),
                new SnapshotPlan(5, 3, 3, SnapshotPlan.PlanCategory.UNIFIED_THIRD, 3, 600, List.of()),
                new SnapshotPlan(6, 4, 4, SnapshotPlan.PlanCategory.UNIFIED_FOURTH, 1, 600, List.of()));

        List<SnapshotQualification> qualifications = List.of(
                new SnapshotQualification(3, 1, 1),
                new SnapshotQualification(8, 1, 2),
                new SnapshotQualification(12, 1, 3),
                new SnapshotQualification(11, 1, 4));

        List<SnapshotVolunteer> volunteers = List.of(
                // S01
                v(1, 2, 1, 1), v(1, 3, 1, 2), v(1, 4, 1, 4),
                // S02
                v(2, 2, 1, 1), v(2, 3, 1, 1), v(2, 3, 2, 2), v(2, 4, 1, 4),
                // S03（批1 录取后退出，后续志愿不生效）
                v(3, 1, 1, 1), v(3, 3, 1, 2), v(3, 3, 2, 3), v(3, 4, 1, 4),
                // S04（全程落榜）
                v(4, 2, 1, 1), v(4, 3, 1, 2), v(4, 3, 2, 3), v(4, 4, 1, 4),
                // S05（T01：三批 HF-1 落选，SY-2 在 G1 轮录取）
                v(5, 3, 1, 1), v(5, 3, 2, 2), v(5, 4, 1, 4),
                // S06
                v(6, 3, 1, 3), v(6, 3, 2, 1), v(6, 4, 1, 4),
                // S07
                v(7, 3, 1, 2), v(7, 3, 2, 3), v(7, 3, 3, 1), v(7, 4, 1, 4),
                // S08（滑档案例2：三批只报华附）
                v(8, 1, 1, 1), v(8, 3, 1, 1), v(8, 4, 1, 4),
                // S17（低于 L，全程不参与）
                v(17, 3, 1, 3), v(17, 4, 1, 4),
                // S18
                v(18, 3, 1, 3), v(18, 4, 1, 4),
                // S09
                v(9, 3, 1, 2), v(9, 3, 2, 1), v(9, 4, 1, 4),
                // S10（自招不在名单，三批 HF-1 录取）
                v(10, 1, 1, 1), v(10, 3, 1, 1), v(10, 3, 2, 2), v(10, 4, 1, 4),
                // S11（T02：SY-1 录取，挤掉 S14 的 SY-2）
                v(11, 1, 1, 1), v(11, 3, 1, 2), v(11, 3, 2, 3), v(11, 4, 1, 4),
                // S12
                v(12, 1, 1, 1), v(12, 3, 1, 3), v(12, 4, 1, 4),
                // S13
                v(13, 2, 1, 1), v(13, 3, 1, 3), v(13, 4, 1, 4),
                // S14（滑档案例1：三批落空，四批 LZ 录取）
                v(14, 3, 1, 1), v(14, 3, 2, 2), v(14, 4, 1, 4),
                // S15（T10：GY 末位考生，志愿序号 2）
                v(15, 3, 1, 1), v(15, 3, 2, 3), v(15, 4, 1, 4),
                // S16
                v(16, 3, 1, 3), v(16, 3, 2, 1), v(16, 4, 1, 4));

        return new EngineContext(
                new RuleParams(600, 700, 40, 2026, "R1", "v1"),
                schools, students, plans, qualifications, volunteers);
    }

    /**
     * 替换某考生的全部志愿，其余数据不变。
     * 用于滑档案例的"调整志愿 → 重跑 → 对照"（docs/03 §9）。
     */
    public static EngineContext withVolunteersReplaced(
            EngineContext base, long studentId, List<SnapshotVolunteer> newVolunteers) {
        List<SnapshotVolunteer> vols = new ArrayList<>();
        for (SnapshotVolunteer v : base.volunteers()) {
            if (v.studentId() != studentId) {
                vols.add(v);
            }
        }
        vols.addAll(newVolunteers);
        return new EngineContext(base.params(), base.schools(), base.students(),
                base.plans(), base.qualifications(), vols);
    }
}
