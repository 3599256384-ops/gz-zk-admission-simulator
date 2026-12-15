package com.gzhu.zkadmission.controller;

import com.gzhu.zkadmission.entity.VolunteerForm;
import com.gzhu.zkadmission.mapper.VolunteerFormMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/volunteer")
@CrossOrigin
public class VolunteerController {

    @Autowired
    private VolunteerFormMapper volunteerFormMapper;

    @GetMapping("/list")
    public List<VolunteerForm> list() {
        // 实际开发中这里通常需要联表查询出学生姓名和学校名称，我们先用基础查询把数据展示出来
        return volunteerFormMapper.selectList(null);
    }

    @PostMapping("/add")
    public String add(@RequestBody VolunteerForm volunteerForm) {
        volunteerFormMapper.insert(volunteerForm);
        return "success";
    }

    @PutMapping("/update")
    public String update(@RequestBody VolunteerForm volunteerForm) {
        volunteerFormMapper.updateById(volunteerForm);
        return "success";
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable Long id) {
        volunteerFormMapper.deleteById(id);
        return "success";
    }
}