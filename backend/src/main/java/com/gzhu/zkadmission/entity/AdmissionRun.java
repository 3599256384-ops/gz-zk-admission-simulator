package com.gzhu.zkadmission.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投档运行记录实体（对应 admission_run 表）。
 * 每点一次“开始模拟”产生一行，记录规则快照、状态与失败原因。
 */
@Data
@TableName("admission_run")
public class AdmissionRun {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String runName;

    private Integer examYear;

    /** 运行方式：0完整运行 1单批次运行 */
    private Integer runMode;

    private Integer currentBatch;

    /** 状态：0运行中 1成功 2失败 */
    private Integer status;

    private Long randomSeed;

    private String dataVersion;

    /** 规则参数快照（JSON 字符串） */
    private String ruleConfig;

    /** 输入数据快照（JSON 字符串，可空） */
    private String inputSnapshot;

    private String errorMessage;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private LocalDateTime createdAt;
}
