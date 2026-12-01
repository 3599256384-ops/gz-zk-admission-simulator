package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.PlanStateOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.TransferOutcome;
import com.gzhu.zkadmission.engine.model.ValidationError;

import java.util.List;

/**
 * 引擎输出 = 一次模拟运行的全部结果。
 *
 * @param valid            运行前校验是否通过（false 时只有 validationErrors 有意义）
 * @param validationErrors 校验错误列表（对应规则清单 docs/01 §4 的 V1-V10）
 * @param admissions       录取记录（admitSeq 全局递增，末位考生 = 计划内 admitSeq 最大者）
 * @param planStates       计划账本（初始 + 转入 - 转出 = 已录 + 剩余，任务书约束④）
 * @param transfers        结转流水（第一/二批剩余名额 → 第三批统招）
 * @param skips            跳过日志（每个"为什么没录上"的原因，支撑结果解释功能）
 */
public record EngineResult(
        boolean valid,
        List<ValidationError> validationErrors,
        List<AdmissionOutcome> admissions,
        List<PlanStateOutcome> planStates,
        List<TransferOutcome> transfers,
        List<SkipOutcome> skips
) {
}
