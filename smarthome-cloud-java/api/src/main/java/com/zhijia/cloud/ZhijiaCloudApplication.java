package com.zhijia.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Spring Boot 入口：挂载 /v1 与 /_admin，启动时 JPA 建表并拉起 MQTT 桥接。 */
@SpringBootApplication
public class ZhijiaCloudApplication {
    public static void main(String[] args) {
        SpringApplication.run(ZhijiaCloudApplication.class, args);
    }
}