package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 滑档案例对照验证（任务书必做功能 5，docs/03 §9）：
 * 对滑档考生只调整志愿顺序/学校，重新完整投档，验证"滑档能否避免"，
 * 并观察连锁反应（名额让出后谁补位）。
 */
class SlidingCaseTest {

    private final AdmissionEngine engine = new DefaultAdmissionEngine();

    /**
     * 案例1（docs/03 §9）：S14 第三批 [HF-1, SY-2] → [SY-1, HF-2]。
     * 预期：S14 在 SY 的 G2 第 1 志愿轮与 S11 竞争，690 > 680 → S14 录取（滑档避免）、
     * S11 落选；S14 不再占 LZ 名额 → S08（680）补位 LZ。
     */
    @Test
    void case1PuttingSyFirstAvoidsSliding() {
        EngineContext modified = TestDataFactory.withVolunteersReplaced(
                TestDataFactory.smallDataset(), 14,
                List.of(
                        TestDataFactory.v(14, 3, 1, 2),   // 三批 1 志愿改报 SY
                        TestDataFactory.v(14, 3, 2, 1),   // 三批 2 志愿改报 HF
                        TestDataFactory.v(14, 4, 1, 4))); // 四批 LZ 不变

        EngineResult r = engine.run(modified);
        assertTrue(r.valid());

        // S14 被 SY（计划 4）录取 → 滑档避免
        assertTrue(r.admissions().stream()
                .anyMatch(a -> a.studentNo().equals("S14") && a.planId() == 4));
        // S11 在 SY 同轮输给 S14 → 落选（docs/03 §9 案例1 预期）
        assertFalse(r.admissions().stream().anyMatch(a -> a.studentNo().equals("S11")));
        // 连锁反应：LZ 名额让出，S08 补位
        assertTrue(r.admissions().stream()
                .anyMatch(a -> a.studentNo().equals("S08") && a.planId() == 6));
        // 录取总人数不变
        assertEquals(13, r.admissions().size());
    }

    /**
     * 案例2（docs/03 §9）：S08 第三批 [HF-1] → [GY-1]。
     * 预期：S08 在 GY 的 G2 第 1 志愿轮 680 > 675（S06）→ S08 录取（滑档避免）。
     *
     * 注意：被挤掉的是 S15 而不是 docs/03 原文写的 S06——
     * GY 在 G2 第 1 志愿轮还剩 2 个名额，S08 与 S06 都能录取；
     * S15 在 G2 第 2 志愿轮到 GY 时名额已满 → S15 落榜，S06 仍录取。
     * 文档 §9 案例2 的"被挤掉者"表述待修正（见 §13 修订记录）。
     */
    @Test
    void case2ChoosingGyAvoidsSliding() {
        EngineContext modified = TestDataFactory.withVolunteersReplaced(
                TestDataFactory.smallDataset(), 8,
                List.of(
                        TestDataFactory.v(8, 1, 1, 1),   // 第一批 HF 自招不变
                        TestDataFactory.v(8, 3, 1, 3),   // 三批改报 GY
                        TestDataFactory.v(8, 4, 1, 4))); // 四批 LZ 不变

        EngineResult r = engine.run(modified);
        assertTrue(r.valid());

        // S08 被 GY（计划 5）录取 → 滑档避免
        assertTrue(r.admissions().stream()
                .anyMatch(a -> a.studentNo().equals("S08") && a.planId() == 5));
        // S06 仍被 GY 录取（与 docs/03 原表述不同，推演依据见类注释）
        assertTrue(r.admissions().stream()
                .anyMatch(a -> a.studentNo().equals("S06") && a.planId() == 5));
        // 实际被挤掉的是 S15：G2 第 2 志愿轮到 GY 时名额已满
        assertFalse(r.admissions().stream().anyMatch(a -> a.studentNo().equals("S15")));
        // 录取总人数不变
        assertEquals(13, r.admissions().size());
    }

    /** 兜底：未做任何调整的原始数据，两个案例考生确实处于滑档/落榜状态（对照基准） */
    @Test
    void baselineSlidingExists() {
        EngineResult r = engine.run(TestDataFactory.smallDataset());
        // 案例1：S14 三批全部落空，靠四批 LZ 兜底
        assertTrue(r.admissions().stream()
                .anyMatch(a -> a.studentNo().equals("S14") && a.planId() == 6));
        // 案例2：S08 全部批次结束后仍未录取
        assertFalse(r.admissions().stream().anyMatch(a -> a.studentNo().equals("S08")));
        // S14 第三批确实没有任何录取记录（滑档事实）
        assertTrue(r.admissions().stream()
                .noneMatch(a -> a.studentNo().equals("S14") && a.batch() == 3));
    }
}
