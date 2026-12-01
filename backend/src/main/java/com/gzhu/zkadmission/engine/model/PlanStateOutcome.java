package com.gzhu.zkadmission.engine.model;

/**
 * 计划账本（对应 plan_state 表）。
 * 校验约束④：initialQuota + transferredIn - transferredOut == admitted + remaining。
 */
public record PlanStateOutcome(
        long planId,
        int initialQuota,    // 初始名额
        int transferredIn,   // 转入（结转增加）
        int transferredOut,  // 转出（结转减少）
        int admitted,        // 已录取人数
        int remaining        // 剩余名额
) {
}
