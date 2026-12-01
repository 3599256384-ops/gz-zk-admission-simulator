package com.gzhu.zkadmission.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 梯度表单元测试（示例：全项目第一个测试，演示 JUnit 5 用法）。
 * 数据对应 docs/03 §1：G1=700、Δ=40、L=600，四档梯度。
 * 这些用例同时覆盖必测场景 T04（边界分数）与 T11（V9 非法参数）。
 *
 * JUnit 术语：
 * - @Test：标记一个测试方法；
 * - assertEquals(期望, 实际)：断言相等，不等则测试失败并显示两者差异；
 * - assertThrows(异常类型, lambda)：断言执行 lambda 时抛出指定异常。
 *
 * 运行方式：IDEA 中点击类名左侧绿色箭头 Run，或命令行 mvn test。
 */
class GradientTableTest {

    private final List<GradientTable.GradientBand> bands =
            GradientTable.build(700, 40, 600);

    /** 档位数：700/660/620/600 四条线 → 4 档 */
    @Test
    void bandCountIsFour() {
        assertEquals(4, bands.size());
    }

    /** 第一档：≥700（700 恰好等于 G1 线，归入第一档） */
    @Test
    void score700BelongsToBand1() {
        assertEquals(1, GradientTable.bandOf(700, bands));
    }

    /** 第二档：[660,700)，660 恰好等于第二梯度线，归入较高的第二档（不是第三档） */
    @Test
    void score660BelongsToBand2() {
        assertEquals(2, GradientTable.bandOf(660, bands));
    }

    /** 第三档：[620,660) */
    @Test
    void score620BelongsToBand3() {
        assertEquals(3, GradientTable.bandOf(620, bands));
    }

    /** 第四档：[600,620)，600 恰好等于 L，仍参与录取（最后一档） */
    @Test
    void score600BelongsToBand4() {
        assertEquals(4, GradientTable.bandOf(600, bands));
    }

    /** 低于 L：599 无档位（-1），不参与录取 */
    @Test
    void score599HasNoBand() {
        assertEquals(-1, GradientTable.bandOf(599, bands));
    }

    /** V9：Δ 必须为正数 */
    @Test
    void invalidDeltaThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> GradientTable.build(700, 0, 600));
    }

    /** V9：G1 不能低于 L */
    @Test
    void g1BelowLThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> GradientTable.build(500, 40, 600));
    }
}
