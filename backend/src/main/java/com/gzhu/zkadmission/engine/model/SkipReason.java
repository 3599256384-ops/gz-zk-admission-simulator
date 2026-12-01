package com.gzhu.zkadmission.engine.model;

/**
 * 跳过（未录取）原因编码，与 docs/02 §3 一致。
 * 结果查询功能靠它解释"为什么没录上"。
 */
public enum SkipReason {

    /** 低于全市最低控制线 L，不参与录取 */
    BELOW_L("低于全市最低控制线"),

    /** 低于计划控制线 */
    BELOW_PLAN_LINE("低于计划控制线"),

    /** 不在自主招生资格名单 */
    NOT_QUALIFIED("不在自主招生资格名单"),

    /** 名额已满 */
    QUOTA_FULL("名额已满"),

    /** 前批次已录取，退出后续批次 */
    ALREADY_ADMITTED("前批次已录取"),

    /** 未填报该计划 */
    NOT_APPLIED("未填报该计划");

    private final String description;

    SkipReason(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
