package com.gzhu.zkadmission.engine.model;

/**
 * 校验错误（对应规则清单 docs/01 §4 的 V1-V10）。
 * 引擎遇到任何一条即拒绝运行：valid=false，不执行录取。
 */
public record ValidationError(
        String code,   // 错误编号，如 "V1"（与规则清单一一对应，便于报告/测试引用）
        String message // 人类可读的提示，可直接展示给用户
) {
}
