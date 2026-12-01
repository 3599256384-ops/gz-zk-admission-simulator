package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.PlanStateOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQualification;
import com.gzhu.zkadmission.engine.model.SnapshotQuotaAllocation;
import com.gzhu.zkadmission.engine.model.SnapshotSchool;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import com.gzhu.zkadmission.engine.model.TransferOutcome;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 投档引擎全流程对照测试（核心验收）：
 * 数据 = docs/03 小数据集（与 sql/seed-small.sql 逐行一致），
 * 断言 = docs/03 §7 人工推演预期（13 人录取、4 人未录取、1 人不参与）。
 *
 * 这是全课设最重要的测试：引擎的输出与"先于引擎完成的人工推演"逐行对照，
 * 通过即证明规则实现正确（任务书要求的验收方式）。
 */
class AdmissionEngineTest {

    private final AdmissionEngine engine = new DefaultAdmissionEngine();

    // ------------------------------------------------------------------
    // 数据构造：把 seed-small.sql 的数据手工搬成快照对象
    // ------------------------------------------------------------------

    private static SnapshotVolunteer v(long studentId, int batch, int seq, long schoolId) {
        return new SnapshotVolunteer(studentId, batch, seq, schoolId);
    }

    private EngineContext smallDataset() {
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

    private static List<String> planAdmitNos(EngineResult r, long planId) {
        return r.admissions().stream()
                .filter(a -> a.planId() == planId)
                .map(AdmissionOutcome::studentNo)
                .toList();
    }

    // ------------------------------------------------------------------
    // 断言：与 docs/03 §7 人工推演逐行对照
    // ------------------------------------------------------------------

    /** 总验收：13 人录取、逐计划名单与顺序一致 */
    @Test
    void fullRunMatchesManualExpectation() {
        EngineResult r = engine.run(smallDataset());
        assertTrue(r.valid(), "校验应通过");
        assertEquals(13, r.admissions().size());

        assertEquals(List.of("S03", "S12"), planAdmitNos(r, 1));   // P1 自招
        assertEquals(List.of("S01", "S13"), planAdmitNos(r, 2));   // P2 名额分配
        assertEquals(List.of("S10", "S02"), planAdmitNos(r, 3));   // P3 华附三批
        assertEquals(List.of("S09", "S05", "S11"), planAdmitNos(r, 4)); // P4 实验
        assertEquals(List.of("S16", "S06", "S15"), planAdmitNos(r, 5)); // P5 广雅
        assertEquals(List.of("S14"), planAdmitNos(r, 6));          // P6 六中四批

        // 未录取 4 人不在名单内
        Set<String> unadmitted = Set.of("S04", "S07", "S08", "S18");
        for (AdmissionOutcome a : r.admissions()) {
            assertFalse(unadmitted.contains(a.studentNo()), a.studentNo() + " 不应被录取");
        }
    }

    /** T08：结转恰好一次——P2 B中余 1 → P3；P3 有效名额 2 用完 */
    @Test
    void transferHappensExactlyOnce() {
        EngineResult r = engine.run(smallDataset());
        assertEquals(1, r.transfers().size());
        TransferOutcome t = r.transfers().get(0);
        assertEquals(2, t.fromBatch());
        assertEquals(2, t.fromPlanId());
        assertEquals(3, t.toPlanId());
        assertEquals(1, t.quota());

        PlanStateOutcome p3 = r.planStates().stream()
                .filter(p -> p.planId() == 3).findFirst().orElseThrow();
        assertEquals(1, p3.transferredIn());
        assertEquals(0, p3.remaining());   // 1 + 1 = 2，录满
    }

    /** T10：GY 末位考生 S15(690) ≠ 最低分 S06(675) */
    @Test
    void gyLastAdmitDiffersFromLowestScore() {
        EngineResult r = engine.run(smallDataset());
        List<AdmissionOutcome> gy = r.admissions().stream()
                .filter(a -> a.planId() == 5).toList();

        int lowest = gy.stream().mapToInt(AdmissionOutcome::totalScore).min().orElseThrow();
        assertEquals(675, lowest);   // 最低录取分 = S06

        AdmissionOutcome last = gy.stream()
                .max(Comparator.comparingInt(AdmissionOutcome::admitSeq)).orElseThrow();
        assertEquals("S15", last.studentNo());  // 末位考生 = S15
        assertEquals(690, last.totalScore());
        assertEquals(2, last.volunteerSeq());
        assertEquals(15, last.tieBreakNo());
    }

    /** 未录取 4 人各有跳过记录；S17 标记 BELOW_L；S08 自招未过线；S10 不在名单 */
    @Test
    void unadmittedStudentsHaveSkipLogs() {
        EngineResult r = engine.run(smallDataset());
        Set<Long> admittedIds = r.admissions().stream()
                .map(AdmissionOutcome::studentId).collect(Collectors.toSet());
        Set<Long> skipIds = r.skips().stream()
                .map(SkipOutcome::studentId).collect(Collectors.toSet());

        for (long id : new long[]{4, 7, 8, 18}) {
            assertFalse(admittedIds.contains(id), "考生 " + id + " 不应被录取");
            assertTrue(skipIds.contains(id), "考生 " + id + " 应有跳过记录");
        }
        assertTrue(r.skips().stream().anyMatch(s ->
                s.studentId() == 17 && s.reason() == SkipReason.BELOW_L));
        assertTrue(r.skips().stream().anyMatch(s ->
                s.studentId() == 8 && s.reason() == SkipReason.BELOW_PLAN_LINE));
        assertTrue(r.skips().stream().anyMatch(s ->
                s.studentId() == 10 && s.reason() == SkipReason.NOT_QUALIFIED));
    }

    /** T12：同一快照运行两次，结果必须逐字段一致（可重复运行） */
    @Test
    void sameSnapshotProducesIdenticalResults() {
        assertEquals(engine.run(smallDataset()), engine.run(smallDataset()));
    }

    /** 无效输入被拒绝：复制 S01 制造重复考生编号 → valid=false 且报 V1 */
    @Test
    void invalidDataIsRejectedBeforeRunning() {
        EngineContext ctx = smallDataset();
        List<SnapshotStudent> withDup = new java.util.ArrayList<>(ctx.students());
        withDup.add(new SnapshotStudent(999, "S01", "复制考生", 1, 700, 99));
        EngineContext bad = new EngineContext(ctx.params(), ctx.schools(), withDup,
                ctx.plans(), ctx.qualifications(), ctx.volunteers());

        EngineResult r = engine.run(bad);
        assertFalse(r.valid());
        assertTrue(r.validationErrors().stream().anyMatch(e -> e.code().equals("V1")));
        assertTrue(r.admissions().isEmpty());
    }

    /** 计划账本平衡：每个计划都满足 初始 + 转入 - 转出 = 已录 + 剩余（约束④） */
    @Test
    void everyPlanLedgerIsBalanced() {
        EngineResult r = engine.run(smallDataset());
        for (PlanStateOutcome p : r.planStates()) {
            assertEquals(p.initialQuota() + p.transferredIn() - p.transferredOut(),
                    p.admitted() + p.remaining(),
                    "计划 " + p.planId() + " 账本不平衡");
        }
    }
}
