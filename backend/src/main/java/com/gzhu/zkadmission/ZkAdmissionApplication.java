package com.gzhu.zkadmission;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.gzhu.zkadmission.mapper")
public class ZkAdmissionApplication {
    public static void main(String[] args) {
        SpringApplication.run(ZkAdmissionApplication.class, args);
    }
}