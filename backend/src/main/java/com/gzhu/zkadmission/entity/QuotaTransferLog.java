package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 计划结转日志实体（对应 quota_transfer_log 表）。
 * 第一/二批未用完的名额结转到本校第三批统招计划时留痕。
 */
@Data
@TableName("quota_transfer_log")
public class QuotaTransferLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long runId;

    /** 转出计划ID */
    private Long sourcePlanId;

    /** 转出的名额分配明细ID（可空） */
    private Long sourceAllocationId;

    /** 来源初中ID（可空） */
    private Long juniorSchoolId;

    /** 接收计划ID */
    private Long targetPlanId;

    /** 实际结转名额 */
    private Integer transferredQuota;

    private String transferReason;

    private LocalDateTime createdAt;
}
