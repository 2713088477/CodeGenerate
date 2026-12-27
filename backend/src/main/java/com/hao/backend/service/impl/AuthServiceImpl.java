package com.hao.backend.service.impl;

import com.hao.backend.common.BusinessException;
import com.hao.backend.common.PasswordUtil;
import com.hao.backend.common.ResponseCode;
import com.hao.backend.config.AuthProperties;
import com.hao.backend.model.dto.auth.LoginRequest;
import com.hao.backend.model.dto.auth.RegisterRequest;
import com.hao.backend.model.entity.User;
import com.hao.backend.model.enums.UserRole;
import com.hao.backend.model.vo.UserProfileVO;
import com.hao.backend.service.AuthService;
import com.hao.backend.service.UserService;
import com.mybatisflex.core.query.QueryWrapper;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String CURRENT_USER_ATTR = AuthServiceImpl.class.getName() + ".CURRENT_USER";
    private static final int TOKEN_BYTE_LENGTH = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserService userService;
    private final StringRedisTemplate stringRedisTemplate;
    private final AuthProperties authProperties;

    @Override
    public UserProfileVO register(RegisterRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String userAccount = request.getUserAccount().trim();
        // 1. 校验账号是否已存在
        if (userService.exists(QueryWrapper.create().eq(User::getUserAccount, userAccount))) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "账号已存在");
        }
        // 2. 插入数据库
        User user = new User();
        user.setUserAccount(userAccount);
        user.setUserPassword(PasswordUtil.encode(request.getUserPassword()));
        user.setRole(UserRole.USER.getValue());
        try {
            userService.save(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "账号已存在");
        }
        // 3. 写入 Redis 并下发 Cookie，返回用户信息
        return establishSession(user, httpRequest, httpResponse);
    }

    @Override
    public UserProfileVO login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String userAccount = request.getUserAccount().trim();
        User user = userService.getOne(QueryWrapper.create().eq(User::getUserAccount, userAccount));
        if (user == null || !PasswordUtil.matches(request.getUserPassword(), user.getUserPassword())) {
            throw new BusinessException(ResponseCode.UNAUTHORIZED, "账号或密码错误");
        }
        return establishSession(user, httpRequest, httpResponse);
    }

    @Override
    public void logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String token = extractToken(httpRequest);
        if (token != null) {
            stringRedisTemplate.delete(tokenKey(token));
        }
        if (httpRequest != null) {
            httpRequest.removeAttribute(CURRENT_USER_ATTR);
        }
        clearAuthCookie(httpResponse);
    }

    @Override
    public User getCurrentUser() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new BusinessException(ResponseCode.UNAUTHORIZED, "未登录");
        }
        HttpServletRequest request = attributes.getRequest();
        Object cached = request.getAttribute(CURRENT_USER_ATTR);
        if (cached instanceof User cachedUser) {
            return cachedUser;
        }

        String token = extractToken(request);
        if (token == null) {
            throw new BusinessException(ResponseCode.UNAUTHORIZED, "未登录");
        }

        String key = tokenKey(token);
        String userIdStr = stringRedisTemplate.opsForValue().get(key);
        if (StringUtils.isBlank(userIdStr)) {
            throw new BusinessException(ResponseCode.UNAUTHORIZED, "登录已过期，请重新登录");
        }

        Long userId;
        try {
            userId = Long.valueOf(userIdStr);
        } catch (NumberFormatException e) {
            stringRedisTemplate.delete(key);
            throw new BusinessException(ResponseCode.UNAUTHORIZED, "登录态无效，请重新登录");
        }

        // Redis 只存 userId，这里按 id 查最新用户数据，能实时感知角色变更或删除
        User user = userService.getById(userId);
        if (user == null) {
            stringRedisTemplate.delete(key);
            throw new BusinessException(ResponseCode.UNAUTHORIZED, "用户不存在或已被删除");
        }

        renewIfNeeded(key, token, attributes.getResponse());
        request.setAttribute(CURRENT_USER_ATTR, user);
        return user;
    }

    private UserProfileVO establishSession(User user, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        // 如果当前请求已携带旧 token，先清理旧登录态避免 Redis 残留
        String oldToken = extractToken(httpRequest);
        if (oldToken != null) {
            stringRedisTemplate.delete(tokenKey(oldToken));
        }

        String token = generateToken();
        Duration ttl = authProperties.getTokenTtl();
        stringRedisTemplate.opsForValue().set(tokenKey(token), String.valueOf(user.getId()), ttl);
        writeAuthCookie(httpResponse, token, ttl);
        if (httpRequest != null) {
            httpRequest.setAttribute(CURRENT_USER_ATTR, user);
        }
        return UserProfileVO.from(user);
    }

    /**
     * 滑动续期：当剩余有效期不足总有效期一半时，刷新 Redis TTL 和 Cookie 有效期。
     */
    private void renewIfNeeded(String key, String token, HttpServletResponse response) {
        Duration ttl = authProperties.getTokenTtl();
        long totalSeconds = ttl.toSeconds();
        if (totalSeconds <= 0) {
            return;
        }
        Long remainingSeconds = stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
        if (remainingSeconds != null && remainingSeconds > 0 && remainingSeconds < totalSeconds / 2) {
            stringRedisTemplate.expire(key, ttl);
            if (response != null) {
                writeAuthCookie(response, token, ttl);
            }
        }
    }

    private String extractToken(HttpServletRequest request) {
        if (request == null || request.getCookies() == null) {
            return null;
        }
        String cookieName = authProperties.getCookieName();
        for (Cookie cookie : request.getCookies()) {
            if (cookieName.equals(cookie.getName())) {
                return StringUtils.trimToNull(cookie.getValue());
            }
        }
        return null;
    }

    private void writeAuthCookie(HttpServletResponse response, String token, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(authProperties.getCookieName(), token)
                .httpOnly(true)
                .secure(authProperties.isCookieSecure())
                .path("/")
                .maxAge(maxAge)
                .sameSite(authProperties.getCookieSameSite())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearAuthCookie(HttpServletResponse response) {
        writeAuthCookie(response, "", Duration.ZERO);
    }

    private String tokenKey(String token) {
        return authProperties.getRedisKeyPrefix() + token;
    }

    private static String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
