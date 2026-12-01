package com.gzhu.zkadmission.engine.model;

/**
 * 跳过日志（对应 skip_log 表）。
 * 记录"某考生在某志愿上为什么没被录取"，以及当时的计划余额，
 * 用于结果查询页面的"未录取原因"展示。
 *
 * @param planId     涉及计划（NOT_APPLIED 时可为 null）
 * @param balanceAt  当时该计划剩余名额（名额已满时为 0）
 */
public record SkipOutcome(
        long studentId,
        Long planId,
        int batch,
        int volunteerSeq,
        SkipReason reason,
        Integer balanceAt
) {
}
