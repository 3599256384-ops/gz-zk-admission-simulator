package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投档过程日志实体（对应 admission_log 表）。
 * 记录某考生在某批次/志愿/计划上“录取或被跳过”的具体原因与当时余额，
 * 是前端“投档推理日志”页的数据来源。
 */
@Data
@TableName("admission_log")
public class AdmissionLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long runId;

    private Long studentId;

    private Long volunteerId;

    private Long planId;

    private Integer batch;

    private Integer volunteerSort;

    /** 处理顺序 */
    private Integer processOrder;

    /** 0跳过/未录取 1录取 */
    private Integer actionStatus;

    /** 原因代码（如 QUOTA_FULL / BELOW_L / NOT_QUALIFIED） */
    private String reasonCode;

    /** 人类可读原因 */
    private String reasonDetail;

    private Integer quotaBefore;

    private Integer quotaAfter;

    private LocalDateTime createdAt;
}
