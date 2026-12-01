package com.gzhu.zkadmission.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * 梯度表工具：把 G1 / Δ / L 三个参数展开成一条条"分数带"。
 *
 * 规则（任务书第三章第 1 节）：
 * - 第 1 梯度：总分 ≥ G1；
 * - 第 k 梯度（k≥2）：G1-(k-1)Δ ≤ 总分 < G1-(k-2)Δ；
 * - 最后一档截至 L，低于 L 不参与录取；
 * - 恰好等于某条梯度线的分数，归入较高的那一档（即左闭右开区间的"左"）。
 *
 * 本类已完整实现，作为全项目第一个"可运行样例"，
 * 配套测试见 src/test 下的 GradientTableTest（含 T04 边界与 V9 非法参数用例）。
 */
public final class GradientTable {

    private GradientTable() {
    }

    /**
     * 一条梯度带。
     *
     * @param index        梯度序号（1 = 最高梯度，越大越低）
     * @param minInclusive 下界（含）
     * @param maxExclusive 上界（不含）；第一梯度上不封顶时为 null
     */
    public record GradientBand(int index, int minInclusive, Integer maxExclusive) {

        /** 判断某分数是否落在这条带内（左闭右开：等于下界算本带，等于上界算更高一档） */
        public boolean contains(int score) {
            return score >= minInclusive && (maxExclusive == null || score < maxExclusive);
        }
    }

    /**
     * 构建梯度表（从高到低）。
     * 例：build(700, 40, 600) → [700,∞) [660,700) [620,660) [600,620)，共 4 档。
     *
     * @throws IllegalArgumentException 参数非法（Δ≤0 或 G1<L，对应校验 V9）
     */
    public static List<GradientBand> build(int g1, int delta, int l) {
        if (delta <= 0) {
            throw new IllegalArgumentException("Δ 必须为正数: " + delta);
        }
        if (g1 < l) {
            throw new IllegalArgumentException("G1 不能低于 L: g1=" + g1 + ", l=" + l);
        }

        List<GradientBand> bands = new ArrayList<>();
        bands.add(new GradientBand(1, g1, null)); // 第一梯度：上不封顶

        int upper = g1; // 当前正在处理的"上界"（即上一档的下界）
        int index = 2;
        // 每次往下扣一个 Δ，直到下一档的下界撞上 L
        while (upper - delta > l) {
            bands.add(new GradientBand(index, upper - delta, upper));
            upper = upper - delta;
            index++;
        }
        // 最后一档：从 L 开始，到上一个下界为止（L == upper 时不再补空档）
        if (l < upper) {
            bands.add(new GradientBand(index, l, upper));
        }
        return bands;
    }

    /**
     * 查询某分数属于第几梯度；返回 -1 表示低于 L（不参与录取）。
     */
    public static int bandOf(int score, List<GradientBand> bands) {
        for (GradientBand band : bands) {
            if (band.contains(score)) {
                return band.index();
            }
        }
        return -1;
    }
}
