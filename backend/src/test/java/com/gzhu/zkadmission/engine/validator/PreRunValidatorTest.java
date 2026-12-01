package com.gzhu.zkadmission.engine.validator;

import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.RuleParams;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.ValidationError;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 运行前校验的示例测试（V1 / V2 / V9 三个示范，其余七项由组员C 按 T11 补齐）。
 *
 * 关键技巧——"测试底座"模式：
 * 先构造一个"参数合法、数据为空"的 EngineContext 作为底座，
 * 然后只往要触发的那项校验里塞坏数据。
 * 这样每个测试只验证一个校验项，失败时一眼就知道是哪项校验的问题（测试隔离原则）。
 */
class PreRunValidatorTest {

    private final PreRunValidator validator = new PreRunValidator();

    /** 底座：合法参数 + 空数据，只把考生列表留给测试用例自己填 */
    private EngineContext base(List<SnapshotStudent> students) {
        return new EngineContext(
                new RuleParams(600, 700, 40, 2026, "R1", "v1"),
                List.of(),   // schools 空
                students,    // 只给考生
                List.of(),   // plans 空
                List.of(),   // qualifications 空
                List.of()    // volunteers 空
        );
    }

    /** V1：两个考生编号相同 → 恰好报 1 条 V1 错误，且其余校验不误报 */
    @Test
    void v1DuplicateStudentNoRejected() {
        EngineContext ctx = base(List.of(
                new SnapshotStudent(1, "S01", "考生甲", 1, 700, 1),
                new SnapshotStudent(2, "S01", "考生乙", 1, 690, 1)
        ));
        List<ValidationError> errors = validator.validate(ctx);
        assertEquals(1, errors.size());
        assertEquals("V1", errors.get(0).code());
    }

    /** V2：总分 999 超出 0~810 → 报 V2；同批的 700 分考生不误报 */
    @Test
    void v2IllegalScoreRejected() {
        EngineContext ctx = base(List.of(
                new SnapshotStudent(1, "S01", "考生甲", 1, 999, 1),
                new SnapshotStudent(2, "S02", "考生乙", 1, 700, 1)
        ));
        List<ValidationError> errors = validator.validate(ctx);
        assertEquals(1, errors.size());
        assertEquals("V2", errors.get(0).code());
    }

    /** V9：Δ=0 与 G1<L 两个问题同时存在 → 一次性收集 2 条 V9，不半途而废 */
    @Test
    void v9InvalidParamsRejected() {
        EngineContext ctx = new EngineContext(
                new RuleParams(600, 500, 0, 2026, "R1", "v1"),
                List.of(), List.of(), List.of(), List.of(), List.of()
        );
        List<ValidationError> errors = validator.validate(ctx);
        assertEquals(2, errors.size());
        assertTrue(errors.stream().allMatch(e -> e.code().equals("V9")));
    }
}
