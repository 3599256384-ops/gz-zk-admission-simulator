package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 名额分配明细实体（对应 quota_allocation 表）。
 * 一行 = 某高中名额分配计划分给某初中的名额，是第二批的最小竞争单元。
 */
@Data
@TableName("quota_allocation")
public class QuotaAllocation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 名额分配主计划ID（admission_plan.id） */
    private Long planId;

    /** 初中ID */
    private Long juniorSchoolId;

    /** 分配到的名额数 */
    private Integer quota;

    private String remark;

    private LocalDateTime createdAt;
}
