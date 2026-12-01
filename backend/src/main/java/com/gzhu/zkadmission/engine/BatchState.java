package com.gzhu.zkadmission.engine;

import com.gzhu.zkadmission.engine.model.AdmissionOutcome;
import com.gzhu.zkadmission.engine.model.SkipOutcome;
import com.gzhu.zkadmission.engine.model.TransferOutcome;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 引擎运行期间的共享状态（只有引擎内部使用，不暴露给外部）。
 *
 * 为什么单独一个类：四个批次的处理器都要读写同一份
 * "已录取名单 / 计划余额 / 结果列表"，用这个对象在处理器之间传递，
 * 避免每个方法拖一串参数。
 *
 * 字段故意用 public final：引擎内部工具类追求简洁；
 * final 保证引用不可变，但指向的容器本身可变（这是状态类，不是数据模型）。
 */
public class BatchState {

    /** 已录取考生 id 集合：跨批次生效，考生一旦录取立即退出后续所有批次（约束①的依据） */
    public final Set<Long> admittedStudents = new HashSet<>();

    /** 每个计划的当前余额：planId -> 剩余名额（含结转转入；录取一次减一） */
    public final Map<Long, Integer> planBalance = new HashMap<>();

    /** 第二批"高中×初中"竞争单元的余额：QuotaKey -> 剩余名额（名额隔离 T07 的实现载体） */
    public final Map<QuotaKey, Integer> quotaBalance = new HashMap<>();

    /** 录取结果（admitSeq 全局递增，录取顺序即投档顺序） */
    public final List<AdmissionOutcome> admissions = new ArrayList<>();

    /** 结转流水（名额来源与去向，任务书要求保留流水） */
    public final List<TransferOutcome> transfers = new ArrayList<>();

    /** 跳过日志（未录取原因，任务书"结果查询"功能的数据来源） */
    public final List<SkipOutcome> skips = new ArrayList<>();

    /** 投档顺序计数器：每发生一次录取就 +1；末位考生 = 计划内 admitSeq 最大的记录 */
    public int nextAdmitSeq = 1;

    /** 第二批竞争单元的键：同一高中名额计划下，不同初中的名额互不相通 */
    public record QuotaKey(long planId, long juniorSchoolId) {
    }

    /** 领取下一个投档顺序号 */
    public int allocateAdmitSeq() {
        return nextAdmitSeq++;
    }

    /** 该考生是否已被录取（任何批次） */
    public boolean isAdmitted(long studentId) {
        return admittedStudents.contains(studentId);
    }

    /** 标记考生已录取（处理器录取成功后必须调用） */
    public void markAdmitted(long studentId) {
        admittedStudents.add(studentId);
    }
}
