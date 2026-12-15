package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 招生计划实体（对应 admission_plan 表）。
 * batch 编码：0自招 1名额分配 2第三批 3第四批；
 * planType 编码：0自招 1名额分配 2统招。
 */
@Data
@TableName("admission_plan")
public class AdmissionPlan {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 招生年份 */
    private Integer examYear;

    /** 所属高中ID */
    private Long schoolId;

    /** 批次：0/1/2/3 */
    private Integer batch;

    /** 计划类别：0/1/2 */
    private Integer planType;

    /** 初始名额 */
    private Integer initialQuota;

    /** 计划控制线（可空，空表示取全局最低控制线） */
    private Integer controlLine;

    /** 剩余名额结转目标批次 */
    private Integer transferTargetBatch;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
