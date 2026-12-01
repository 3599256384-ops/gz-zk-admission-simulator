package com.gzhu.zkadmission.engine.batch;

import com.gzhu.zkadmission.engine.BatchState;
import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.GradientTable;

import java.util.List;

/**
 * 第三/四批：统招处理器（两批规则完全一致，只是计划集合不同）。
 *
 * 规则（docs/01 §3.2，任务书核心算法）：
 * for 梯度带 in 梯度表:            ← 高梯度优先（T01）
 *     for 志愿序号 in 1..6:        ← 同梯度内志愿优先（T02）
 *         for 计划 in 本批计划:     ← 各计划独立竞争，互不影响
 *             候选 = 志愿(batch=本批, seq=当前, 该高中)
 *                    ∩ 总分落在当前梯度带
 *                    ∩ 未录取
 *                    ∩ 总分 >= max(controlLine, 全局L)
 *             按总分降序、同分序号升序，依序录取至计划满额（T03）
 *
 * 【最易错的点】任务书明令禁止"按考生总分排序后逐个扫描其全部志愿"，
 * 必须严格按 梯度 → 志愿序号 的双层顺序处理。
 *
 * 边界注意：
 * - 第三批的余额是"初始 + 结转转入"（第一/二批处理器已加进 state.planBalance）；
 * - 第三、四批剩余名额不互转，直接保留为未完成计划。
 */
public class BatchThreeFourUnifiedProcessor {

    /**
     * @param batch 3 或 4（决定筛哪些计划：UNIFIED_THIRD / UNIFIED_FOURTH）
     */
    public void process(EngineContext ctx, BatchState state, int batch) {
        // 梯度表（也可以在引擎入口构建一次再传入，二选一；这里演示直接构建）
        List<GradientTable.GradientBand> bands =
                GradientTable.build(ctx.params().g1(), ctx.params().delta(), ctx.params().l());

        // 本批计划：batch 字段匹配即可（batch=3 即 UNIFIED_THIRD，batch=4 即 UNIFIED_FOURTH）
        // TODO: 过滤 ctx.plans() 得到本批计划列表 batchPlans

        // TODO: 三层循环实现上述伪代码：
        //   for band in bands:
        //       for seq in 1..6:
        //           for plan in batchPlans:
        //               1) 筛选候选：志愿(batch, seq, 该校) ∩ 梯度带匹配 ∩ 未录取 ∩ 过控制线
        //               2) 排序：总分降序，同分同则同分序号升序
        //               3) 依序录取至 state.planBalance 满额；
        //                  跳过者写 skips（QUOTA_FULL / ALREADY_ADMITTED / BELOW_L 等）
        // 注意：录取动作 = admissions.add + markAdmitted + 余额-1 + allocateAdmitSeq
    }
}
