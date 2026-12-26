package com.aiqgen.config;

import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Jackson 全局序列化规则：
 * 1) Long 一律序列化为字符串（防 JS Number 精度丢失，约束规范 §2.5）；
 *    注意：因此分页 total 等 Long 数值也是字符串，前端用 Number() 转换后使用。
 * 2) 时间格式由 application.yml 的 jackson 配置统一控制。
 */
@Configuration
public class JacksonConfig {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        return builder -> builder
                .serializerByType(Long.class, ToStringSerializer.instance)
                .serializerByType(Long.TYPE, ToStringSerializer.instance);
    }
}
