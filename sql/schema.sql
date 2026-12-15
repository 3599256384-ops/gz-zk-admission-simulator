-- =====================================================================
-- 广州中考公办高中录取模拟系统 完整建表脚本（12 张表）
-- 数据库：gz_zk_admission  字符集：utf8mb4
--
-- 【契约文件】这是全组唯一的数据库权威定义。改表结构必须先改本文件
--   与 docs/02-数据库设计.md，再通知全组；禁止只在自己本地改库。
--
-- 【执行方式】空库环境一次性执行即可，脚本会自动建库：
--   mysql -u root -p < sql/schema.sql
--
-- 【批次编码约定】本库批次用 0~3 编码：
--     0=自主招生  1=名额分配  2=第三批统招  3=第四批统招
--   注意：投档引擎（backend/engine）内部沿用 1~4 编码，由组员 B 的
--   映射层负责 0~3 ↔ 1~4 转换，数据库这一层一律以本文件为准。
--
-- 【两点提醒】
--   1. admission_record 是“每名考生一行”的最新结果汇总表（student_id
--      唯一键），重复模拟时后端要用 upsert 更新，不要直接 INSERT；
--      每次运行的完整结果以 admission_result 为准（run_id+student_id 唯一）。
--   2. 严禁把数据库密码写进任何 .sql 文件后提交到仓库。
-- =====================================================================

CREATE DATABASE IF NOT EXISTS gz_zk_admission
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;
USE gz_zk_admission;

-- ---------------------------------------------------------------------
-- 1. 初中信息表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS junior_school (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '初中ID',
    school_name VARCHAR(100) NOT NULL COMMENT '初中名称',
    school_code VARCHAR(50) DEFAULT NULL COMMENT '初中编号',
    address VARCHAR(255) DEFAULT NULL COMMENT '学校地址',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_junior_school_code (school_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='初中信息表';

-- ---------------------------------------------------------------------
-- 2. 学生表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS student (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '学生ID',
    name VARCHAR(50) NOT NULL COMMENT '学生姓名',
    score INT NOT NULL COMMENT '中考总分',
    junior_school_id BIGINT DEFAULT NULL COMMENT '所属初中ID',
    exam_year SMALLINT DEFAULT NULL COMMENT '中考年份',
    tie_break_no INT DEFAULT NULL COMMENT '同分序号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_year_score_tie (exam_year, score, tie_break_no),
    KEY idx_student_junior_school (junior_school_id),
    CONSTRAINT fk_student_junior_school
        FOREIGN KEY (junior_school_id) REFERENCES junior_school(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生信息表';

-- ---------------------------------------------------------------------
-- 3. 高中表
--    plan_zz/plan_mefp/plan_batch3/plan_batch4 是从 admission_plan
--    冗余过来的计划数，供前端“高中计划一览”直接展示；真正的投档计划
--    以 admission_plan 为准。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS high_school (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '高中ID',
    school_name VARCHAR(100) NOT NULL COMMENT '高中名称',
    plan_zz INT DEFAULT 0 COMMENT '自主招生计划',
    plan_mefp INT DEFAULT 0 COMMENT '名额分配计划',
    plan_batch3 INT DEFAULT 0 COMMENT '第三批统招计划',
    plan_batch4 INT DEFAULT 0 COMMENT '第四批统招计划',
    school_type TINYINT DEFAULT NULL COMMENT '1示范性，2非示范性',
    regular_batch TINYINT DEFAULT NULL COMMENT '统招批次：2第三批，3第四批',
    address VARCHAR(255) DEFAULT NULL COMMENT '学校地址',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='高中信息表';

-- ---------------------------------------------------------------------
-- 4. 招生计划表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admission_plan (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '计划ID',
    exam_year SMALLINT NOT NULL COMMENT '招生年份',
    school_id BIGINT NOT NULL COMMENT '高中ID',
    batch TINYINT NOT NULL COMMENT '0自招，1名额分配，2第三批，3第四批',
    plan_type TINYINT NOT NULL COMMENT '0自主招生，1名额分配，2统招',
    initial_quota INT NOT NULL DEFAULT 0 COMMENT '初始招生名额',
    control_line INT DEFAULT NULL COMMENT '控制线',
    transfer_target_batch TINYINT DEFAULT NULL COMMENT '结转目标批次',
    remark VARCHAR(500) DEFAULT NULL COMMENT '计划备注',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_plan_year_school_batch_type (exam_year, school_id, batch, plan_type),
    KEY idx_plan_school (school_id),
    CONSTRAINT fk_plan_high_school
        FOREIGN KEY (school_id) REFERENCES high_school(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一招生计划表';

-- ---------------------------------------------------------------------
-- 5. 初中名额分配表（名额分配计划 × 初中的明细名额）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS quota_allocation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '分配记录ID',
    plan_id BIGINT NOT NULL COMMENT '名额分配计划ID',
    junior_school_id BIGINT NOT NULL COMMENT '初中ID',
    quota INT NOT NULL DEFAULT 0 COMMENT '分配名额',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_plan_junior_school (plan_id, junior_school_id),
    CONSTRAINT fk_quota_plan
        FOREIGN KEY (plan_id) REFERENCES admission_plan(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_quota_junior_school
        FOREIGN KEY (junior_school_id) REFERENCES junior_school(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='高中对各初中的名额分配表';

-- ---------------------------------------------------------------------
-- 6. 自主招生资格表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admission_qualification (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '资格ID',
    exam_year SMALLINT NOT NULL COMMENT '招生年份',
    student_id BIGINT NOT NULL COMMENT '考生ID',
    school_id BIGINT NOT NULL COMMENT '高中ID',
    qualified TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否获得资格：0否，1是',
    exam_rank INT DEFAULT NULL COMMENT '考核排名',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_school_year (exam_year, student_id, school_id),
    UNIQUE KEY uk_school_exam_rank (exam_year, school_id, exam_rank),
    CONSTRAINT fk_qualification_student
        FOREIGN KEY (student_id) REFERENCES student(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_qualification_school
        FOREIGN KEY (school_id) REFERENCES high_school(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='自主招生资格表';

-- ---------------------------------------------------------------------
-- 7. 志愿表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS volunteer_form (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '志愿ID',
    student_id BIGINT DEFAULT NULL COMMENT '学生ID',
    school_id BIGINT DEFAULT NULL COMMENT '高中ID',
    batch INT DEFAULT NULL COMMENT '0自招，1名额分配，2第三批，3第四批',
    sort INT DEFAULT NULL COMMENT '志愿序号',
    exam_year SMALLINT DEFAULT NULL COMMENT '中考年份',
    admission_plan_id BIGINT DEFAULT NULL COMMENT '对应招生计划ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_volunteer_student_batch_sort (exam_year, student_id, batch, sort),
    UNIQUE KEY uk_volunteer_student_batch_school (exam_year, student_id, batch, school_id),
    KEY idx_volunteer_plan (admission_plan_id),
    CONSTRAINT fk_volunteer_plan
        FOREIGN KEY (admission_plan_id) REFERENCES admission_plan(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='考生志愿表';

-- ---------------------------------------------------------------------
-- 8. 投档运行记录表（每次“开始模拟”一行）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admission_run (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '运行ID',
    run_name VARCHAR(100) DEFAULT NULL COMMENT '运行名称',
    exam_year SMALLINT NOT NULL COMMENT '招生年份',
    run_mode TINYINT NOT NULL DEFAULT 0 COMMENT '0完整运行，1单批次',
    current_batch TINYINT DEFAULT NULL COMMENT '单批次批次',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '0运行中，1成功，2失败',
    random_seed BIGINT DEFAULT NULL COMMENT '随机种子',
    data_version VARCHAR(64) DEFAULT NULL COMMENT '数据版本',
    rule_config JSON DEFAULT NULL COMMENT '规则参数快照',
    input_snapshot JSON DEFAULT NULL COMMENT '输入数据快照',
    error_message TEXT DEFAULT NULL COMMENT '失败原因',
    started_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    finished_at DATETIME DEFAULT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_run_year_status (exam_year, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='投档运行记录表';

-- ---------------------------------------------------------------------
-- 9. 每次运行录取结果表（一次运行一批结果，run_id+student_id 唯一）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admission_result (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '结果ID',
    run_id BIGINT NOT NULL COMMENT '运行ID',
    student_id BIGINT NOT NULL COMMENT '考生ID',
    is_admit TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否录取',
    plan_id BIGINT DEFAULT NULL COMMENT '录取计划ID',
    volunteer_id BIGINT DEFAULT NULL COMMENT '命中志愿ID',
    batch TINYINT DEFAULT NULL COMMENT '录取批次',
    volunteer_sort INT DEFAULT NULL COMMENT '命中志愿序号',
    admit_order INT DEFAULT NULL COMMENT '投档录取顺序',
    score_snapshot INT DEFAULT NULL COMMENT '成绩快照',
    tie_break_snapshot INT DEFAULT NULL COMMENT '同分序号快照',
    result_reason VARCHAR(100) DEFAULT NULL COMMENT '结果原因',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_run_student (run_id, student_id),
    KEY idx_result_plan (plan_id),
    KEY idx_result_batch (run_id, batch),
    CONSTRAINT fk_result_run
        FOREIGN KEY (run_id) REFERENCES admission_run(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_result_student
        FOREIGN KEY (student_id) REFERENCES student(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_result_plan
        FOREIGN KEY (plan_id) REFERENCES admission_plan(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_result_volunteer
        FOREIGN KEY (volunteer_id) REFERENCES volunteer_form(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='每次运行录取结果表';

-- ---------------------------------------------------------------------
-- 10. 投档过程日志表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admission_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    run_id BIGINT NOT NULL COMMENT '运行ID',
    student_id BIGINT NOT NULL COMMENT '考生ID',
    volunteer_id BIGINT DEFAULT NULL COMMENT '志愿ID',
    plan_id BIGINT DEFAULT NULL COMMENT '计划ID',
    batch TINYINT DEFAULT NULL COMMENT '批次',
    volunteer_sort INT DEFAULT NULL COMMENT '志愿序号',
    process_order INT DEFAULT NULL COMMENT '处理顺序',
    action_status TINYINT NOT NULL DEFAULT 0 COMMENT '0跳过/未录取，1录取',
    reason_code VARCHAR(50) DEFAULT NULL COMMENT '原因代码',
    reason_detail VARCHAR(500) DEFAULT NULL COMMENT '原因说明',
    quota_before INT DEFAULT NULL COMMENT '处理前余额',
    quota_after INT DEFAULT NULL COMMENT '处理后余额',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_log_run_student (run_id, student_id),
    KEY idx_log_plan (plan_id),
    CONSTRAINT fk_log_run
        FOREIGN KEY (run_id) REFERENCES admission_run(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_log_student
        FOREIGN KEY (student_id) REFERENCES student(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_log_volunteer
        FOREIGN KEY (volunteer_id) REFERENCES volunteer_form(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_log_plan
        FOREIGN KEY (plan_id) REFERENCES admission_plan(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='投档过程日志表';

-- ---------------------------------------------------------------------
-- 11. 计划结转日志表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS quota_transfer_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '结转记录ID',
    run_id BIGINT NOT NULL COMMENT '运行ID',
    source_plan_id BIGINT NOT NULL COMMENT '转出计划ID',
    source_allocation_id BIGINT DEFAULT NULL COMMENT '转出名额分配ID',
    junior_school_id BIGINT DEFAULT NULL COMMENT '初中ID',
    target_plan_id BIGINT NOT NULL COMMENT '接收计划ID',
    transferred_quota INT NOT NULL DEFAULT 0 COMMENT '实际结转名额',
    transfer_reason VARCHAR(500) DEFAULT NULL COMMENT '结转原因',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_transfer_run (run_id),
    KEY idx_transfer_target (target_plan_id),
    CONSTRAINT fk_transfer_run
        FOREIGN KEY (run_id) REFERENCES admission_run(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_transfer_source_plan
        FOREIGN KEY (source_plan_id) REFERENCES admission_plan(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_transfer_target_plan
        FOREIGN KEY (target_plan_id) REFERENCES admission_plan(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_transfer_allocation
        FOREIGN KEY (source_allocation_id) REFERENCES quota_allocation(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_transfer_junior_school
        FOREIGN KEY (junior_school_id) REFERENCES junior_school(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='招生计划结转日志表';

-- ---------------------------------------------------------------------
-- 12. 录取记录表（每名考生一行，最新结果汇总；重复模拟用 upsert 更新）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admission_record (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    student_id BIGINT DEFAULT NULL COMMENT '学生ID',
    school_id BIGINT DEFAULT NULL COMMENT '高中ID',
    batch INT DEFAULT NULL COMMENT '批次',
    is_admit TINYINT(1) DEFAULT 0 COMMENT '是否录取',
    exam_year SMALLINT DEFAULT NULL COMMENT '中考年份',
    run_id BIGINT DEFAULT NULL COMMENT '最近运行ID',
    volunteer_id BIGINT DEFAULT NULL COMMENT '命中志愿ID',
    admission_plan_id BIGINT DEFAULT NULL COMMENT '命中招生计划ID',
    admit_order INT DEFAULT NULL COMMENT '录取顺序',
    reason_code VARCHAR(50) DEFAULT NULL COMMENT '原因代码',
    reason_detail VARCHAR(500) DEFAULT NULL COMMENT '结果说明',
    PRIMARY KEY (id),
    UNIQUE KEY uk_student (student_id),
    KEY idx_record_run (run_id),
    KEY idx_record_plan (admission_plan_id),
    CONSTRAINT fk_record_run
        FOREIGN KEY (run_id) REFERENCES admission_run(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_record_volunteer
        FOREIGN KEY (volunteer_id) REFERENCES volunteer_form(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_record_plan
        FOREIGN KEY (admission_plan_id) REFERENCES admission_plan(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='录取记录表';
