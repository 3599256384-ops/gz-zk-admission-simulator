package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 自主招生资格实体（对应 admission_qualification 表）。
 */
@Data
@TableName("admission_qualification")
public class AdmissionQualification {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Integer examYear;

    private Long studentId;

    private Long schoolId;

    /** 是否获得资格：true=是 false=否 */
    private Boolean qualified;

    /** 该校自主招生考核排名（升序录取） */
    private Integer examRank;

    private String remark;

    private LocalDateTime createdAt;
}
