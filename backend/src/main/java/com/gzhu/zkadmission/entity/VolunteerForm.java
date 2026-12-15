
package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 考生志愿实体类
 */
@Data
@TableName("volunteer_form")
public class VolunteerForm {

    /**
     * 志愿ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 学生ID
     */
    private Long studentId;

    /**
     * 高中ID
     */
    private Long schoolId;

    /**
     * 批次：
     * 0 自主招生
     * 1 名额分配
     * 2 第三批统招
     * 3 第四批统招
     */
    private Integer batch;

    /**
     * 志愿序号
     */
    private Integer sort;

    /**
     * 中考年份
     */
    private Integer examYear;

    /**
     * 对应招生计划ID
     */
    private Long admissionPlanId;
}
