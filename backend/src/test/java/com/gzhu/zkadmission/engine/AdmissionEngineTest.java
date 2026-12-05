package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.PlanStateOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.TransferOutcome;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 投档引擎全流程对照测试（核心验收）：
 * 数据 = TestDataFactory.smallDataset()（docs/03 小数据集，与 sql/seed-small.sql 逐行一致），
 * 断言 = docs/03 §7 人工推演预期（13 人录取、4 人未录取、1 人不参与）。
 *
 * 这是全课设最重要的测试：引擎的输出与"先于引擎完成的人工推演"逐行对照，
 * 通过即证明规则实现正确（任务书要求的验收方式）。
 */
class AdmissionEngineTest {

    private final AdmissionEngine engine = new DefaultAdmissionEngine();

    private static List<String> planAdmitNos(EngineResult r, long planId) {
        return r.admissions().stream()
                .filter(a -> a.planId() == planId)
                .map(AdmissionOutcome::studentNo)
                .toList();
    }

    /** 总验收：13 人录取、逐计划名单与顺序一致 */
    @Test
    void fullRunMatchesManualExpectation() {
        EngineResult r = engine.run(TestDataFactory.smallDataset());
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
        EngineResult r = engine.run(TestDataFactory.smallDataset());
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
        EngineResult r = engine.run(TestDataFactory.smallDataset());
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
        EngineResult r = engine.run(TestDataFactory.smallDataset());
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
        assertEquals(engine.run(TestDataFactory.smallDataset()),
                engine.run(TestDataFactory.smallDataset()));
    }

    /** 无效输入被拒绝：复制 S01 制造重复考生编号 → valid=false 且报 V1 */
    @Test
    void invalidDataIsRejectedBeforeRunning() {
        EngineContext ctx = TestDataFactory.smallDataset();
        List<SnapshotStudent> withDup = new ArrayList<>(ctx.students());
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
        EngineResult r = engine.run(TestDataFactory.smallDataset());
        for (PlanStateOutcome p : r.planStates()) {
            assertEquals(p.initialQuota() + p.transferredIn() - p.transferredOut(),
                    p.admitted() + p.remaining(),
                    "计划 " + p.planId() + " 账本不平衡");
        }
    }
}
