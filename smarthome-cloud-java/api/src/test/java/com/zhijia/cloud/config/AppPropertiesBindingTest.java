package com.zhijia.cloud.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/**
 * 校验 Mosquitto 自动模式绑定：未设环境变量时为 null；Windows 上 yml 写 {@code #{null}} 会启动失败。
 */
class AppPropertiesBindingTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(TestConfig.class);

    @Configuration
    @EnableConfigurationProperties(AppProperties.class)
    static class TestConfig {}

    @Test
    void unsetEnv_propertyStaysNull_autoMode() {
        runner.run(
                ctx -> assertNull(ctx.getBean(AppProperties.class).getMosquittoManageViaDocker()));
    }

    @Test
    void envTrue_bindsTrue() {
        runner.withPropertyValues("app.mosquitto-manage-via-docker=true")
                .run(
                        ctx ->
                                assertEquals(
                                        true,
                                        ctx.getBean(AppProperties.class).getMosquittoManageViaDocker()));
    }

    @Test
    void envFalse_bindsFalse() {
        runner.withPropertyValues("app.mosquitto-manage-via-docker=false")
                .run(
                        ctx ->
                                assertEquals(
                                        false,
                                        ctx.getBean(AppProperties.class).getMosquittoManageViaDocker()));
    }

    /** 复现 Windows 上未解析的 {@code #{null}} 字面量会导致 Boolean 绑定失败。 */
    @Test
    void literalNullPlaceholder_failsContextStart() {
        runner.withPropertyValues("app.mosquitto-manage-via-docker=#{null}")
                .run(ctx -> assertThat(ctx).hasFailed());
    }
}