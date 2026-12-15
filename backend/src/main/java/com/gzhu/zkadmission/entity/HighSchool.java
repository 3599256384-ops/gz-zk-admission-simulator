
package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 高中实体类
 */
@Data
@TableName("high_school")
public class HighSchool {

    /**
     * 高中ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 高中名称
     */
    private String schoolName;

    /**
     * 自主招生计划
     */
    private Integer planZz;

    /**
     * 名额分配计划
     */
    private Integer planMefp;

    /**
     * 第三批统招计划
     */
    private Integer planBatch3;

    /**
     * 第四批统招计划
     */
    private Integer planBatch4;

    /**
     * 高中类型：1示范性，2非示范性
     */
    private Integer schoolType;

    /**
     * 统招批次：2第三批，3第四批
     */
    private Integer regularBatch;

    /**
     * 学校地址
     */
    private String address;

    /**
     * 备注
     */
    private String remark;
}
