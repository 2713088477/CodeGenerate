package com.hao.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 基于 Redis + Cookie 的登录认证配置。
 */
@Data
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    /**
     * 存放登录凭证的 Cookie 名称
     */
    private String cookieName = "CODE_GEN_TOKEN";

    /**
     * 登录态在 Redis 和 Cookie 中的有效期
     */
    private Duration tokenTtl = Duration.ofDays(7);

    /**
     * Cookie 的 Secure 属性（线上 HTTPS 建议设为 true）
     */
    private boolean cookieSecure = false;

    /**
     * Cookie 的 SameSite 属性
     */
    private String cookieSameSite = "Lax";

    /**
     * Redis 中登录态 key 的前缀
     */
    private String redisKeyPrefix = "codeGen:auth:token:";
}
