package com.gzhu.zkadmission;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot 启动入口。
 *
 * @SpringBootApplication 是组合注解：@Configuration + @EnableAutoConfiguration + @ComponentScan，
 * 会自动扫描本包及其子包下的组件（Controller / Service / Mapper）。
 *
 * 注意：engine 包下的类不依赖 Spring，由 Service 层调用——
 * 这样投档引擎可以脱离 Web 环境独立测试（本课设测试占 25% 评分，这是关键设计）。
 */
@SpringBootApplication
public class ZkAdmissionApplication {

    public static void main(String[] args) {
        SpringApplication.run(ZkAdmissionApplication.class, args);
    }
}
