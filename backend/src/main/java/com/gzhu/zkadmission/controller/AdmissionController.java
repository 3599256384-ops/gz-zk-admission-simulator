package com.gzhu.zkadmission.controller;

import com.gzhu.zkadmission.entity.AdmissionRun;
import com.gzhu.zkadmission.service.AdmissionService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 录取模拟相关接口（前端“投档进度 / 录取详情 / 投档日志 / 录取查询 / 统计”共用）。
 *
 * <p>统一返回结构：{ code:200, msg:"...", data:... }；
 * 业务校验失败（如输入数据不合法）返回 code=400 并在 data.errors 给出 V1~V10 错误。</p>
 */
@RestController
@RequestMapping("/admission")
@CrossOrigin
public class AdmissionController {

    private final AdmissionService admissionService;

    public AdmissionController(AdmissionService admissionService) {
        this.admissionService = admissionService;
    }

    /**
     * 1. 执行一次完整投档模拟（读库 → 引擎 → 结果落库）。
     * POST /admission/run?year=2026
     */
    @PostMapping("/run")
    public Map<String, Object> run(@RequestParam(required = false) Integer year) {
        Map<String, Object> resp = new HashMap<>();
        Map<String, Object> data = admissionService.runSimulation(year);

        if (Boolean.FALSE.equals(data.get("valid"))) {
            resp.put("code", 400);
            resp.put("msg", "输入数据校验未通过，未执行投档");
            resp.put("data", data);
            return resp;
        }

        resp.put("code", 200);
        resp.put("msg", "所有批次投档执行完毕，结果已入库");
        resp.put("data", data);
        return resp;
    }

    /**
     * 2. 录取详情总览：不传 runId 时返回最近一次成功运行。
     * GET /admission/overview?runId=
     */
    @GetMapping("/overview")
    public Map<String, Object> overview(@RequestParam(required = false) Long runId) {
        return ok(admissionService.overview(runId));
    }

    /**
     * 3. 投档过程（推理）日志，可按学生过滤。
     * GET /admission/logs?runId=&studentId=
     */
    @GetMapping("/logs")
    public Map<String, Object> logs(@RequestParam(required = false) Long runId,
                                    @RequestParam(required = false) Long studentId) {
        return ok(admissionService.logs(runId, studentId));
    }

    /**
     * 4. 结转流水。
     * GET /admission/transfers?runId=
     */
    @GetMapping("/transfers")
    public Map<String, Object> transfers(@RequestParam(required = false) Long runId) {
        Map<String, Object> overview = admissionService.overview(runId);
        return ok(overview.getOrDefault("transfers", List.of()));
    }

    /**
     * 5. 运行历史。
     * GET /admission/runs
     */
    @GetMapping("/runs")
    public Map<String, Object> runs() {
        List<AdmissionRun> list = admissionService.listRuns();
        return ok(list);
    }

    /**
     * 6. 单个考生录取结果查询（录取查询页）。
     * GET /admission/query/{studentId}
     */
    @GetMapping("/query/{studentId}")
    public Map<String, Object> queryResult(@PathVariable Long studentId) {
        Map<String, Object> data = admissionService.queryStudent(studentId);
        Map<String, Object> resp = new HashMap<>();
        if (data == null) {
            resp.put("code", 404);
            resp.put("msg", "找不到该学生");
            return resp;
        }
        resp.put("code", 200);
        resp.put("data", data);
        return resp;
    }

    /**
     * 7. 统计分析（统计页）。
     * GET /admission/statistics
     */
    @GetMapping("/statistics")
    public Map<String, Object> statistics() {
        return ok(admissionService.statistics());
    }

    private Map<String, Object> ok(Object data) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("code", 200);
        resp.put("msg", "success");
        resp.put("data", data);
        return resp;
    }
}
