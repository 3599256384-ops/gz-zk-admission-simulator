package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.RuleParams;
import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotSchool;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 统招处理器单元测试（独立构造的场景，与 docs/03 小数据集无关；
 * 对 docs/03 全流程的对照测试由组员C 在 AdmissionEngineTest 里完成）。
 *
 * 场景参数：L=600、G1=700、Δ=40 → 梯度带 [700,∞) [660,700) [620,660) [600,620)。
 */
class BatchThreeFourUnifiedProcessorTest {

    private final BatchThreeFourUnifiedProcessor processor = new BatchThreeFourUnifiedProcessor();

    /**
     * 第三批场景：高中 SY，计划 P4 名额 4。
     * S05 700 志1(G1) / S03 710 志2(G1) / S06 680 志1(G2)
     * S08 660 tb1 志1(G2) / S09 660 tb2 志1(G2) / S07 670 志2(G2)
     * 预期录取顺序：S05 → S03 → S06 → S08。
     */
    private BatchState runThirdBatchScenario() {
        SnapshotSchool sy = new SnapshotSchool(2, "SY", "实验中学",
                SnapshotSchool.SchoolType.DEMONSTRATION, 3, false, true);
        SnapshotPlan p4 = new SnapshotPlan(4, 2, 3,
                SnapshotPlan.PlanCategory.UNIFIED_THIRD, 4, 0, List.of());

        List<SnapshotStudent> students = List.of(
                new SnapshotStudent(3, "S03", "考生三", 1, 710, 1),
                new SnapshotStudent(5, "S05", "考生五", 1, 700, 1),
                new SnapshotStudent(6, "S06", "考生六", 1, 680, 1),
                new SnapshotStudent(7, "S07", "考生七", 1, 670, 1),
                new SnapshotStudent(8, "S08", "考生八", 1, 660, 1),
                new SnapshotStudent(9, "S09", "考生九", 1, 660, 2)
        );
        List<SnapshotVolunteer> volunteers = List.of(
                new SnapshotVolunteer(5, 3, 1, 2),   // S05 志1 → SY
                new SnapshotVolunteer(3, 3, 2, 2),   // S03 志2 → SY
                new SnapshotVolunteer(6, 3, 1, 2),   // S06 志1 → SY
                new SnapshotVolunteer(8, 3, 1, 2),   // S08 志1 → SY
                new SnapshotVolunteer(9, 3, 1, 2),   // S09 志1 → SY
                new SnapshotVolunteer(7, 3, 2, 2)    // S07 志2 → SY
        );

        EngineContext ctx = new EngineContext(
                new RuleParams(600, 700, 40, 2026, "R1", "v1"),
                List.of(sy), students, List.of(p4), List.of(), volunteers);

        BatchState state = new BatchState();
        state.planBalance.put(4L, 4);   // 初始余额由引擎入口负责填，测试里手动模拟这一步
        processor.process(ctx, state, 3);
        return state;
    }

    /** 录取顺序必须严格是 梯度 → 志愿序号 → 总分/同分序号 */
    @Test
    void admissionOrderFollowsGradientThenSeqThenScore() {
        BatchState st = runThirdBatchScenario();
        List<String> admittedNos = st.admissions.stream().map(AdmissionOutcome::studentNo).toList();
        assertEquals(List.of("S05", "S03", "S06", "S08"), admittedNos);
        // 顺序拆解（对照 docs/03 §10）：
        // S05(700,志1) 先于 S03(710,志2) → 志愿序号优先于总分（T02）
        // S03(710,G1,志2) 先于 S06(680,G2,志1) → 梯度优先于志愿序号（T01）
        // S08 与 S09 同分 660，tb1 先于 tb2 → S08 录取、S09 落空（T03）
    }

    /** 名额满后：S09（同分靠后）与 S07（G2 志2）都应收到"名额已满"的跳过记录 */
    @Test
    void quotaFullSkipsAreLogged() {
        BatchState st = runThirdBatchScenario();
        assertEquals(2, st.skips.size());
        assertTrue(st.skips.stream().allMatch(k -> k.reason() == SkipReason.QUOTA_FULL));
        List<Long> skippedIds = st.skips.stream().map(s -> s.studentId()).sorted().toList();
        assertEquals(List.of(7L, 9L), skippedIds);
    }

    /** 第四批走同一套逻辑：正常录取 1 人；低于 L（599）的考生不产生任何录取 */
    @Test
    void fourthBatchWorksAndBelowLIsIgnored() {
        SnapshotSchool lz = new SnapshotSchool(4, "LZ", "六中",
                SnapshotSchool.SchoolType.NON_DEMONSTRATION, 4, false, false);
        SnapshotPlan p6 = new SnapshotPlan(6, 4, 4,
                SnapshotPlan.PlanCategory.UNIFIED_FOURTH, 1, 0, List.of());
        List<SnapshotStudent> students = List.of(
                new SnapshotStudent(10, "S10", "考生十", 1, 650, 1),
                new SnapshotStudent(17, "S17", "考生十七", 1, 599, 1)   // 低于 L=600，应被忽略
        );
        List<SnapshotVolunteer> volunteers = List.of(
                new SnapshotVolunteer(10, 4, 1, 4),
                new SnapshotVolunteer(17, 4, 1, 4)
        );
        EngineContext ctx = new EngineContext(
                new RuleParams(600, 700, 40, 2026, "R1", "v1"),
                List.of(lz), students, List.of(p6), List.of(), volunteers);
        BatchState state = new BatchState();
        state.planBalance.put(6L, 1);
        processor.process(ctx, state, 4);
        assertEquals(1, state.admissions.size());
        assertEquals("S10", state.admissions.get(0).studentNo());
    }
}
