package com.gzhu.zkadmission.controller;

import com.gzhu.zkadmission.entity.Student;
import com.gzhu.zkadmission.mapper.StudentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/student")
@CrossOrigin
public class StudentController {

    @Autowired
    private StudentMapper studentMapper;

    @GetMapping("/list")
    public List<Student> list() {
        return studentMapper.selectList(null);
    }

    @PostMapping("/add")
    public String add(@RequestBody Student student) {
        studentMapper.insert(student);
        return "success";
    }

    @PutMapping("/update")
    public String update(@RequestBody Student student) {
        studentMapper.updateById(student);
        return "success";
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable Long id) {
        studentMapper.deleteById(id);
        return "success";
    }
}