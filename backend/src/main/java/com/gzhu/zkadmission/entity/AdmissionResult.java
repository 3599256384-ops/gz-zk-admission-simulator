package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 每次运行的录取结果实体（对应 admission_result 表）。
 * 唯一键 (run_id, student_id)：一次运行内每名考生恰好一行。
 */
@Data
@TableName("admission_result")
public class AdmissionResult {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long runId;

    private Long studentId;

    /** 是否录取：true录取 false未录取。显式指定列名，避免 is 前缀命名歧义 */
    @TableField("is_admit")
    private Boolean isAdmit;

    /** 命中计划ID（未录取可空） */
    private Long planId;

    /** 命中志愿ID（未录取可空） */
    private Long volunteerId;

    /** 录取/处理批次（库编码 0~3） */
    private Integer batch;

    /** 命中志愿序号 */
    private Integer volunteerSort;

    /** 投档录取顺序号（全局递增） */
    private Integer admitOrder;

    private Integer scoreSnapshot;

    private Integer tieBreakSnapshot;

    /** 结果原因（录取说明或未录取原因） */
    private String resultReason;

    private LocalDateTime createdAt;
}
