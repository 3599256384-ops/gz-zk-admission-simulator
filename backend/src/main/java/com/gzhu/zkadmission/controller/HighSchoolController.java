package com.gzhu.zkadmission.controller;

import com.gzhu.zkadmission.entity.HighSchool;
import com.gzhu.zkadmission.mapper.HighSchoolMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/school")
@CrossOrigin
public class HighSchoolController {

    @Autowired
    private HighSchoolMapper highSchoolMapper;

    @GetMapping("/list")
    public List<HighSchool> list() {
        return highSchoolMapper.selectList(null);
    }

    @PostMapping("/add")
    public String add(@RequestBody HighSchool highSchool) {
        highSchoolMapper.insert(highSchool);
        return "success";
    }

    @PutMapping("/update")
    public String update(@RequestBody HighSchool highSchool) {
        highSchoolMapper.updateById(highSchool);
        return "success";
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable Long id) {
        highSchoolMapper.deleteById(id);
        return "success";
    }
}