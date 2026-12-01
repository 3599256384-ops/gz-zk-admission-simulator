package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.RuleParams;
import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQualification;
import com.gzhu.zkadmission.engine.model.SnapshotSchool;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 第一批自主招生处理器单元测试（独立构造场景，与 docs/03 数据无关）。
 * 覆盖：考核排名优先于总分、控制线过滤、不在名单不录、批末结转。
 */
class BatchOneSelfEnrollProcessorTest {

    private final BatchOneSelfEnrollProcessor processor = new BatchOneSelfEnrollProcessor();

    private static SnapshotVolunteer v(long sid, long schoolId) {
        return new SnapshotVolunteer(sid, 1, 1, schoolId);
    }

    /**
     * 场景一：HF 自招名额 2、控制线 700，另有第三批计划 P3 名额 1。
     * 资格名单：S05(r1,750)、S08(r2,680)、S20(r3,680)；S99(720) 不在名单。
     * 预期：仅 S05 录取；S08/S20 不过线、S99 不在名单；P1 余 1 → 结转 P3。
     */
    @Test
    void admitsByRankFiltersByLineAndTransfersLeftover() {
        SnapshotSchool hf = new SnapshotSchool(1, "H001", "华附",
                SnapshotSchool.SchoolType.DEMONSTRATION, 3, true, true);
        SnapshotPlan p1 = new SnapshotPlan(1, 1, 1,
                SnapshotPlan.PlanCategory.SELF_ENROLL, 2, 700, List.of());
        SnapshotPlan p3 = new SnapshotPlan(3, 1, 3,
                SnapshotPlan.PlanCategory.UNIFIED_THIRD, 1, 600, List.of());

        List<SnapshotStudent> students = List.of(
                new SnapshotStudent(5, "S05", "考生五", 1, 750, 1),
                new SnapshotStudent(8, "S08", "考生八", 1, 680, 2),
                new SnapshotStudent(20, "S20", "考生二十", 1, 680, 3),
                new SnapshotStudent(99, "S99", "考生九九", 1, 720, 4)
        );
        List<SnapshotQualification> quals = List.of(
                new SnapshotQualification(5, 1, 1),
                new SnapshotQualification(8, 1, 2),
                new SnapshotQualification(20, 1, 3)
        );
        List<SnapshotVolunteer> vols = List.of(v(5, 1), v(8, 1), v(20, 1), v(99, 1));

        EngineContext ctx = new EngineContext(
                new RuleParams(600, 700, 40, 2026, "R1", "v1"),
                List.of(hf), students, List.of(p1, p3), quals, vols);

        BatchState state = new BatchState();
        state.planBalance.put(1L, 2);
        state.planBalance.put(3L, 1);
        processor.process(ctx, state);

        // 仅 S05 录取
        assertEquals(1, state.admissions.size());
        assertEquals("S05", state.admissions.get(0).studentNo());
        // 跳过原因齐全：2 个不过线 + 1 个不在名单
        assertEquals(3, state.skips.size());
        assertTrue(state.skips.stream().anyMatch(s ->
                s.studentId() == 8 && s.reason() == SkipReason.BELOW_PLAN_LINE));
        assertTrue(state.skips.stream().anyMatch(s ->
                s.studentId() == 20 && s.reason() == SkipReason.BELOW_PLAN_LINE));
        assertTrue(state.skips.stream().anyMatch(s ->
                s.studentId() == 99 && s.reason() == SkipReason.NOT_QUALIFIED));
        // 结转：P1 余 1 → P3；P3 余额变 2
        assertEquals(1, state.transfers.size());
        assertEquals(1, state.transfers.get(0).fromPlanId());
        assertEquals(3, state.transfers.get(0).toPlanId());
        assertEquals(1, state.transfers.get(0).quota());
        assertEquals(2, state.planBalance.get(3L));
    }

    /**
     * 场景二：考核排名优先于总分（自招特有规则）。
     * 名额 2，三人过线：S05(r1,700)、S21(r2,720)、S22(r3,750)。
     * 预期：录取顺序 S05 → S21（按排名！），S22 名额满被跳过。
     */
    @Test
    void rankBeatsScore() {
        SnapshotSchool hf = new SnapshotSchool(1, "H001", "华附",
                SnapshotSchool.SchoolType.DEMONSTRATION, 3, true, false);
        SnapshotPlan p1 = new SnapshotPlan(1, 1, 1,
                SnapshotPlan.PlanCategory.SELF_ENROLL, 2, 600, List.of());
        List<SnapshotStudent> students = List.of(
                new SnapshotStudent(5, "S05", "考生五", 1, 700, 1),
                new SnapshotStudent(21, "S21", "考生二一", 1, 720, 2),
                new SnapshotStudent(22, "S22", "考生二二", 1, 750, 3)
        );
        List<SnapshotQualification> quals = List.of(
                new SnapshotQualification(5, 1, 1),
                new SnapshotQualification(21, 1, 2),
                new SnapshotQualification(22, 1, 3)
        );
        List<SnapshotVolunteer> vols = List.of(v(5, 1), v(21, 1), v(22, 1));

        EngineContext ctx = new EngineContext(
                new RuleParams(600, 700, 40, 2026, "R1", "v1"),
                List.of(hf), students, List.of(p1), quals, vols);

        BatchState state = new BatchState();
        state.planBalance.put(1L, 2);
        processor.process(ctx, state);

        // 按排名录取：S05(700) 先于 S21(720)，S22(750) 反而落空
        List<String> admittedNos = state.admissions.stream().map(AdmissionOutcome::studentNo).toList();
        assertEquals(List.of("S05", "S21"), admittedNos);
        assertEquals(1, state.skips.size());
        assertTrue(state.skips.get(0).reason() == SkipReason.QUOTA_FULL
                && state.skips.get(0).studentId() == 22);
        // 满额无结转
        assertEquals(0, state.transfers.size());
    }
}
