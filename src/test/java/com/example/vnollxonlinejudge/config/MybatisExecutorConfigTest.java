package com.example.vnollxonlinejudge.config;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 回归测试：BatchExecutor 的 update 返回值恒为 BATCH_UPDATE_RETURN_VALUE，
 * 会让 MyBatis-Plus 的 retBool 恒为 false；默认执行器必须是 SIMPLE。
 */
class MybatisExecutorConfigTest {

    @Test
    @SuppressWarnings("unchecked")
    void mybatisDoesNotUseBatchExecutorByDefault() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("application.yml")) {
            assertThat(input).isNotNull();
            Map<String, Object> root = new Yaml().load(input);
            Map<String, Object> mybatisPlus = (Map<String, Object>) root.get("mybatis-plus");
            assertThat(mybatisPlus).isNotNull();

            Object executorType = mybatisPlus.get("executor-type");
            assertThat(executorType == null || "simple".equalsIgnoreCase(String.valueOf(executorType)))
                    .as("mybatis-plus.executor-type 不能是 batch")
                    .isTrue();

            Map<String, Object> configuration = (Map<String, Object>) mybatisPlus.get("configuration");
            Object defaultExecutorType = configuration == null ? null : configuration.get("default-executor-type");
            assertThat(defaultExecutorType)
                    .as("configuration.default-executor-type 不能是 batch")
                    .isNull();
        }
    }
}
