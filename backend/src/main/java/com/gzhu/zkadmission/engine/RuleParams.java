package com.gzhu.zkadmission.engine;

/**
 * 规则参数（对应 sim_run 表的快照头字段）。
 *
 * 为什么用 record：record 是不可变数据载体，自动生成构造器/equals/hashCode/toString。
 * 引擎输入必须不可变——如果输入在运行中途被修改，"可重复运行"（T12）就无法保证。
 *
 * @param l           全市最低控制线 L，低于该分不参与录取
 * @param g1          第一梯度线 G1
 * @param delta       梯度间隔 Δ，默认 40
 * @param year        模拟年度
 * @param runNo       运行编号（sim_run.run_no），用于快照标识
 * @param dataVersion 数据版本号，快照依据（同一版本重复运行结果必须一致）
 */
public record RuleParams(
        int l,
        int g1,
        int delta,
        int year,
        String runNo,
        String dataVersion
) {
}
