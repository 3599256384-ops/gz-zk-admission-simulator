package com.gzhu.zkadmission.engine;

import org.junit.jupiter.api.Disabled;

/**
 * 投档引擎整体测试（组员C 的测试骨架，引擎实现完成后启用）。
 *
 * 测试数据：docs/03 小数据集（sql/seed-small.sql 与之逐行一致）。
 * 建议先写一个 TestDataFactory，把 seed-small 数据 new 成 EngineContext，
 * 然后按下述断言逐条实现：
 *
 * 1. fullRunMatchesManualExpectation：
 *    - admissions.size() == 13，名单恰好为
 *      S01 S02 S03 S05 S06 S09 S10 S11 S12 S13 S14 S15 S16；
 *    - 逐计划核对录取名单与顺序（docs/03 §7 表格）；
 *    - 未录取 4 人（S04 S07 S08 S18）且各有 skip 日志，S17 为 BELOW_L。
 *
 * 2. T01-T12 每场景一个测试方法，断言点见 docs/03 §10：
 *    T01 梯度优先：SY 录取含 S05（G1 志2），不含 S07（G3 志1）；
 *    T02 同梯度志愿优先：SY 录取含 S11（680 志1），不含 S14（690 志2）；
 *    T03 同分序号：P2 A中 单元录 S01（tb1）不录 S02（tb2）；
 *    T07 名额隔离：P2 B中 单元不含任何 A中 考生；
 *    T08 结转：P3 有效名额 = 2，transfer 流水恰好 1 条（B中 → P3，quota=1）；
 *    T10 口径：GY 最低分 675（S06）、末位 S15（690、志2）；
 *    T12 可重复：同一 context 跑两次，两次结果逐字段一致。
 *
 * 3. T11 异常用例：以正常数据为底，做单点变异（docs/03 §11 E1-E10），
 *    断言 run() 返回 valid=false 且错误码匹配（如 E1 → "V1"）。
 */
@Disabled("投档引擎实现完成后启用（预期结果见 docs/03）")
class AdmissionEngineTest {
}
