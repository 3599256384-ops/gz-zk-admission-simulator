package com.gzhu.zkadmission.engine;

/**
 * 投档引擎入口（核心契约）。
 *
 * 设计原则：
 * 1. 纯函数式：输入是内存快照（EngineContext），输出是结果对象（EngineResult），
 *    不读写数据库、不依赖 Spring —— JUnit 可以直接测试，不需要起服务；
 * 2. 确定性：同一 context 多次运行，结果必须完全一致（任务书 T12 可重复运行）；
 * 3. 校验前置：输入非法时返回 valid=false 和错误列表，不执行任何录取。
 *
 * 实现类：{@link DefaultAdmissionEngine}
 */
public interface AdmissionEngine {

    /**
     * 执行一次完整投档：第一批 → 第二批（含结转）→ 第三批 → 第四批。
     *
     * @param context 输入快照（规则参数 + 学校/考生/计划/资格/志愿，全部不可变）
     * @return 运行结果（校验错误 / 录取记录 / 计划余额 / 结转流水 / 跳过日志）
     */
    EngineResult run(EngineContext context);
}
