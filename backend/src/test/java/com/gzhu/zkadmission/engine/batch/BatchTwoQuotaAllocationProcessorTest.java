package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.RuleParams;
import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.SkipReason;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQuotaAllocation;
import com.gzhu.zkadmission.engine.model.SnapshotSchool;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 第二批名额分配处理器单元测试（独立构造场景）。
 * 覆盖：高中×初中名额隔离（T07）、单元内排序、批末结转（T08）。
 */
class BatchTwoQuotaAllocationProcessorTest {

    private final BatchTwoQuotaAllocationProcessor processor = new BatchTwoQuotaAllocationProcessor();

    /**
     * 场景：HF 名额分配初始 3 = A中1 + B中2；另有第三批计划 P3 名额 1。
     * A中：A2(700,G1)、A1(680,G2)；B中：B2(690,G2)。
     * 预期：A2 录 A中(1/1)；A1 用不了 B中 的余额 → 跳过（T07）；
     *       B2 录 B中(1/2) → 余 1 → 结转 P3（T08）。
     */
    @Test
    void unitIsolationAndTransfer() {
        SnapshotSchool hf = new SnapshotSchool(1, "H001", "华附",
                SnapshotSchool.SchoolType.DEMONSTRATION, 3, false, true);
        SnapshotPlan p2 = new SnapshotPlan(2, 1, 2,
                SnapshotPlan.PlanCategory.QUOTA_ALLOC, 3, 600,
                List.of(new SnapshotQuotaAllocation(1, 1), new SnapshotQuotaAllocation(2, 2)));
        SnapshotPlan p3 = new SnapshotPlan(3, 1, 3,
                SnapshotPlan.PlanCategory.UNIFIED_THIRD, 1, 600, List.of());

        List<SnapshotStudent> students = List.of(
                new SnapshotStudent(1, "A1", "考生A1", 1, 680, 1),
                new SnapshotStudent(2, "A2", "考生A2", 1, 700, 2),
                new SnapshotStudent(3, "B2", "考生B2", 2, 690, 3)
        );
        List<SnapshotVolunteer> vols = List.of(
                new SnapshotVolunteer(1, 2, 1, 1),
                new SnapshotVolunteer(2, 2, 1, 1),
                new SnapshotVolunteer(3, 2, 1, 1)
        );

        EngineContext ctx = new EngineContext(
                new RuleParams(600, 700, 40, 2026, "R1", "v1"),
                List.of(hf), students, List.of(p2, p3), List.of(), vols);

        BatchState state = new BatchState();
        state.planBalance.put(2L, 3);
        state.planBalance.put(3L, 1);
        state.quotaBalance.put(new BatchState.QuotaKey(2, 1), 1);
        state.quotaBalance.put(new BatchState.QuotaKey(2, 2), 2);
        processor.process(ctx, state);

        // 录取：G1 轮 A2（A中单元），G2 轮 B2（B中单元）
        List<String> admittedNos = state.admissions.stream().map(AdmissionOutcome::studentNo).toList();
        assertEquals(List.of("A2", "B2"), admittedNos);
        // A1：A中 已满，B中 余额不许他用 → QUOTA_FULL
        assertEquals(1, state.skips.size());
        assertTrue(state.skips.get(0).studentId() == 1
                && state.skips.get(0).reason() == SkipReason.QUOTA_FULL);
        // 结转：B中余 1 → P3，P3 余额 1+1=2
        assertEquals(1, state.transfers.size());
        assertEquals(2, state.transfers.get(0).fromBatch());
        assertEquals(3, state.transfers.get(0).toPlanId());
        assertEquals(1, state.transfers.get(0).quota());
        assertEquals(2, state.planBalance.get(3L));
    }
}
