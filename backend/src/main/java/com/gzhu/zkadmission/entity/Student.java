
package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 考生实体类
 */
@Data
@TableName("student")
public class Student {

    /**
     * 学生ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 学生姓名
     */
    private String name;

    /**
     * 中考总分
     */
    private Integer score;

    /**
     * 所属初中ID
     */
    private Long juniorSchoolId;

    /**
     * 中考年份
     */
    private Integer examYear;

    /**
     * 同分序号
     */
    private Integer tieBreakNo;
}
