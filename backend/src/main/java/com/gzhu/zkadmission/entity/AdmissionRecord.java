
package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 录取记录实体类
 */
@Data
@TableName("admission_record")
public class AdmissionRecord {

    /**
     * 录取记录ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 学生ID
     */
    private Long studentId;

    /**
     * 录取高中ID
     */
    private Long schoolId;

    /**
     * 录取批次
     */
    private Integer batch;

    /**
     * 是否录取：0否，1是。显式指定列名，避免 is 前缀命名歧义
     */
    @TableField("is_admit")
    private Boolean isAdmit;

    /**
     * 中考年份
     */
    private Integer examYear;

    /**
     * 投档运行ID
     */
    private Long runId;

    /**
     * 命中志愿ID
     */
    private Long volunteerId;

    /**
     * 命中招生计划ID
     */
    private Long admissionPlanId;

    /**
     * 录取顺序
     */
    private Integer admitOrder;

    /**
     * 结果原因代码
     */
    private String reasonCode;

    /**
     * 结果说明
     */
    private String reasonDetail;
}
