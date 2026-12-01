package com.gzhu.zkadmission.engine.validator;

import com.gzhu.zkadmission.engine.EngineContext;
import com.gzhu.zkadmission.engine.model.SnapshotPlan;
import com.gzhu.zkadmission.engine.model.SnapshotQualification;
import com.gzhu.zkadmission.engine.model.SnapshotQuotaAllocation;
import com.gzhu.zkadmission.engine.model.SnapshotSchool;
import com.gzhu.zkadmission.engine.model.SnapshotStudent;
import com.gzhu.zkadmission.engine.model.SnapshotVolunteer;
import com.gzhu.zkadmission.engine.model.ValidationError;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 运行前校验：任务书"异常输入应提示或拒绝"的实现（规则清单 docs/01 §4）。
 *
 * 设计要点：
 * 1. 校验必须在投档之前完成，任何一项不通过就拒绝整个运行；
 * 2. 每一项校验独立成一个方法、返回错误列表——便于为每一项单独写单元测试（T11）；
 * 3. 全部错误一次性收集返回，用户一次改完，而不是改一个错报一个错；
 * 4. 这里只做"数据内部"校验（重复、越界、引用失效），
 *    数据库层面的唯一键/CHECK 是第二道防线（schema.sql 已建）。
 *
 * 校验项与用例对应关系：
 *   V1-E1, V2-E2, V3-E3, V4-E4, V5-E5, V6-E6, V7-E7, V8-E8, V9-E9, V10-E10
 * （E1-E10 见 docs/03 §11 异常输入用例集）
 */
public class PreRunValidator {

    /**
     * 执行全部校验 V1-V10，汇总所有错误
     * （一次运行展示全部问题，而不是遇到一个就停，方便用户一次改完）。
     */
    public List<ValidationError> validate(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        errors.addAll(checkV1DuplicateStudentNo(ctx));
        errors.addAll(checkV2IllegalScore(ctx));
        errors.addAll(checkV3DuplicateTieBreak(ctx));
        errors.addAll(checkV4DuplicateVolunteerSchool(ctx));
        errors.addAll(checkV5InvalidVolunteerTarget(ctx));
        errors.addAll(checkV6QuotaAllocationOverflow(ctx));
        errors.addAll(checkV7ControlLineBelowL(ctx));
        errors.addAll(checkV8DuplicateRankNo(ctx));
        errors.addAll(checkV9InvalidRuleParams(ctx));
        errors.addAll(checkV10UnifiedBatchConflict(ctx));
        return errors;
    }

    /**
     * V1 重复考生编号（任务书 E1）。
     *
     * 为什么用 Set 而不是双重 for 循环：
     * 双重循环是 O(n²)，1 万名考生要 5000 万次比较；
     * HashSet 靠哈希表定位，add 平均 O(1)，n 个人总共 O(n)。
     * Set.add() 返回 boolean：元素第一次出现返回 true，已存在返回 false——
     * 一行调用同时完成"查重 + 登记"两件事。
     */
    private List<ValidationError> checkV1DuplicateStudentNo(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> seenNos = new HashSet<>();   // 已见过的考生编号
        Set<Long> seenIds = new HashSet<>();     // 已见过的物理主键（顺手查）

        for (SnapshotStudent s : ctx.students()) {
            if (!seenNos.add(s.studentNo())) {
                errors.add(new ValidationError("V1", "考生编号重复: " + s.studentNo()));
            }
            if (!seenIds.add(s.id())) {
                errors.add(new ValidationError("V1", "考生主键重复: id=" + s.id()));
            }
        }
        return errors;
    }

    /** V2 总分非法：超出 0~810 范围拒绝（满分按广州中考 810 处理；任务书 E2） */
    private List<ValidationError> checkV2IllegalScore(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        for (SnapshotStudent s : ctx.students()) {
            if (s.totalScore() < 0 || s.totalScore() > 810) {
                errors.add(new ValidationError("V2",
                        "考生 " + s.studentNo() + " 总分非法: " + s.totalScore() + "（合法范围 0~810）"));
            }
        }
        return errors;
    }

    /**
     * V3 同分序号重复：同一总分内 tieBreakNo 必须唯一（任务书 E3）。
     * 用字符串拼接做复合键：totalScore + "#" + tieBreakNo。
     * 这种技巧在"两个字段联合去重"时非常常用，代码短、一眼能看懂；
     * 追求类型安全的话可以用 record 做键（如 BatchState.QuotaKey 那样），效果一样。
     */
    private List<ValidationError> checkV3DuplicateTieBreak(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> seen = new HashSet<>();   // 键 = totalScore + "#" + tieBreakNo
        for (SnapshotStudent s : ctx.students()) {
            String key = s.totalScore() + "#" + s.tieBreakNo();
            if (!seen.add(key)) {
                errors.add(new ValidationError("V3",
                        "同分序号重复: 总分 " + s.totalScore() + " 下同分序号 "
                                + s.tieBreakNo() + " 出现多次"));
            }
        }
        return errors;
    }

    /** V4 同一批次内重复填报同一高中（任务书 E4；数据库有唯一键兜底） */
    private List<ValidationError> checkV4DuplicateVolunteerSchool(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> seen = new HashSet<>();   // 键 = studentId + "#" + batch + "#" + highSchoolId
        for (SnapshotVolunteer v : ctx.volunteers()) {
            String key = v.studentId() + "#" + v.batch() + "#" + v.highSchoolId();
            if (!seen.add(key)) {
                errors.add(new ValidationError("V4",
                        "考生 " + v.studentId() + " 在第 " + v.batch()
                                + " 批重复填报同一高中（schoolId=" + v.highSchoolId() + "）"));
            }
        }
        return errors;
    }

    /**
     * V5 志愿引用无效（任务书 E5）。
     * 套路：先把"合法集合"收集好（高中 id 集合、计划批次的 schoolId#batch 集合），
     * 再对每条志愿做 O(1) 查表——而不是每条志愿都去全表扫描一遍。
     * 这叫"先建索引再查询"，数据量一大就能看出差别。
     */
    private List<ValidationError> checkV5InvalidVolunteerTarget(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();

        Set<Long> schoolIds = new HashSet<>();          // 合法高中 id 集合
        for (SnapshotSchool s : ctx.schools()) {
            schoolIds.add(s.id());
        }
        Set<String> planKeys = new HashSet<>();         // 合法计划集合：schoolId + "#" + batch
        for (SnapshotPlan p : ctx.plans()) {
            planKeys.add(p.highSchoolId() + "#" + p.batch());
        }

        for (SnapshotVolunteer v : ctx.volunteers()) {
            if (!schoolIds.contains(v.highSchoolId())) {
                errors.add(new ValidationError("V5",
                        "志愿引用了不存在的高中: schoolId=" + v.highSchoolId()));
            } else if (!planKeys.contains(v.highSchoolId() + "#" + v.batch())) {
                errors.add(new ValidationError("V5",
                        "高中 " + v.highSchoolId() + " 在第 " + v.batch()
                                + " 批没有对应计划，志愿无效"));
            }
        }
        return errors;
    }

    /** V6 名额分配子计划超发：各初中名额之和 > 该计划初始名额（任务书 E6） */
    private List<ValidationError> checkV6QuotaAllocationOverflow(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        for (SnapshotPlan p : ctx.plans()) {
            if (p.category() != SnapshotPlan.PlanCategory.QUOTA_ALLOC) {
                continue;   // 只有名额分配计划才有子计划，其他计划直接跳过
            }
            int sum = 0;
            for (SnapshotQuotaAllocation qa : p.quotaAllocations()) {
                sum += qa.quota();
            }
            if (sum > p.initialQuota()) {
                errors.add(new ValidationError("V6",
                        "计划 " + p.id() + " 名额分配子计划超发: 各初中合计 " + sum
                                + " > 初始名额 " + p.initialQuota()));
            }
        }
        return errors;
    }

    /**
     * V7 计划控制线低于 L（任务书 E7）。
     * controlLine == 0 是"哨兵值"（sentinel）：约定 0 表示"不单独划线，直接用全局 L"，
     * 所以 0 不算违规——哨兵值是常见的编码约定，读到 0 要想到它可能不是数字本身的意思。
     */
    private List<ValidationError> checkV7ControlLineBelowL(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        int l = ctx.params().l();
        for (SnapshotPlan p : ctx.plans()) {
            if (p.controlLine() > 0 && p.controlLine() < l) {
                errors.add(new ValidationError("V7",
                        "计划 " + p.id() + " 控制线 " + p.controlLine()
                                + " 低于全市最低控制线 L=" + l));
            }
        }
        return errors;
    }

    /** V8 考核排名在同一高中内重复（任务书 E8；数据库有唯一键兜底） */
    private List<ValidationError> checkV8DuplicateRankNo(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> seen = new HashSet<>();   // 键 = highSchoolId + "#" + rankNo
        for (SnapshotQualification q : ctx.qualifications()) {
            String key = q.highSchoolId() + "#" + q.rankNo();
            if (!seen.add(key)) {
                errors.add(new ValidationError("V8",
                        "自主招生考核排名重复: 高中 " + q.highSchoolId()
                                + " 的 rankNo=" + q.rankNo() + " 出现多次"));
            }
        }
        return errors;
    }

    /**
     * V9 规则参数非法（任务书 E9）。
     * 与 GradientTable.build 里的抛异常是"双保险"：
     * 这里是给用户的友好提示（收集进错误列表），
     * build 里的异常是极端情况下的兜底（万一有人跳过校验直接调工具方法，引擎也不能带病运行）。
     */
    private List<ValidationError> checkV9InvalidRuleParams(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        if (ctx.params().delta() <= 0) {
            errors.add(new ValidationError("V9",
                    "梯度间隔 Δ 必须为正数: " + ctx.params().delta()));
        }
        if (ctx.params().g1() < ctx.params().l()) {
            errors.add(new ValidationError("V9",
                    "第一梯度线 G1=" + ctx.params().g1()
                            + " 不能低于最低控制线 L=" + ctx.params().l()));
        }
        return errors;
    }

    /**
     * V10 统招批次冲突：每所高中只在第三或第四批之一有统招计划（任务书 E10）。
     * 用 Map 记录"每所高中已出现的统招批次"。
     * putIfAbsent 的语义：键不存在才写入并返回 null；键已存在则不改、返回旧值。
     * 于是一条调用完成"查重 + 登记"，和 Set.add 是同一个思路。
     */
    private List<ValidationError> checkV10UnifiedBatchConflict(EngineContext ctx) {
        List<ValidationError> errors = new ArrayList<>();
        Map<Long, Integer> unifiedBatchOfSchool = new HashMap<>();   // schoolId -> 统招批次（3 或 4）

        for (SnapshotPlan p : ctx.plans()) {
            if (p.category() != SnapshotPlan.PlanCategory.UNIFIED_THIRD
                    && p.category() != SnapshotPlan.PlanCategory.UNIFIED_FOURTH) {
                continue;   // 只看统招计划
            }
            Integer existed = unifiedBatchOfSchool.putIfAbsent(p.highSchoolId(), p.batch());
            if (existed != null && existed != p.batch()) {
                errors.add(new ValidationError("V10",
                        "高中 " + p.highSchoolId() + " 同时在第 " + existed
                                + " 和第 " + p.batch() + " 批统招（每校只能其一）"));
            }
        }
        return errors;
    }
}
