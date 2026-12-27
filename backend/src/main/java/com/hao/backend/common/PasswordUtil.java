package com.hao.backend.common;

import at.favre.lib.crypto.bcrypt.BCrypt;

/**
 * 基于 BCrypt 的密码加密与校验工具类
 */
public final class PasswordUtil {

    // 控制密码哈希的计算成本
    private static final int COST = 10;

    private PasswordUtil() {
    }

    public static String encode(String rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("rawPassword cannot be null");
        }
        return BCrypt.withDefaults().hashToString(COST, rawPassword.toCharArray());
    }

    public static boolean matches(String rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null || encodedPassword.isBlank()) {
            return false;
        }
        return BCrypt.verifyer().verify(rawPassword.toCharArray(), encodedPassword).verified;
    }
}
