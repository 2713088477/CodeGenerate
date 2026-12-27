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
import com.hao.backend.service.UserService;
import com.mybatisflex.core.query.QueryWrapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserService userService;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private AuthProperties authProperties;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authProperties = new AuthProperties();
        authProperties.setCookieName("CODE_GEN_TOKEN");
        authProperties.setTokenTtl(Duration.ofDays(7));
        authProperties.setRedisKeyPrefix("codeGen:auth:token:");
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        authService = new AuthServiceImpl(userService, stringRedisTemplate, authProperties);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void login_success_writesRedisAndSetsHttpOnlyCookie() {
        User user = User.builder()
                .id(1001L)
                .userAccount("alice")
                .userPassword(PasswordUtil.encode("secret123"))
                .role(UserRole.USER.getValue())
                .build();
        when(userService.getOne(any(QueryWrapper.class))).thenReturn(user);

        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUserAccount("  alice ");
        loginRequest.setUserPassword("secret123");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("CODE_GEN_TOKEN", "old-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        UserProfileVO profile = authService.login(loginRequest, request, response);

        assertEquals(1001L, profile.getId());
        assertEquals("alice", profile.getUserAccount());
        verify(stringRedisTemplate).delete("codeGen:auth:token:old-token");

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(keyCaptor.capture(), eq("1001"), eq(Duration.ofDays(7)));
        String redisKey = keyCaptor.getValue();
        assertTrue(redisKey.startsWith("codeGen:auth:token:"));
        String token = redisKey.substring("codeGen:auth:token:".length());

        String setCookie = response.getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie);
        assertTrue(setCookie.contains("CODE_GEN_TOKEN=" + token));
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("Path=/"));
        assertTrue(setCookie.contains("SameSite=Lax"));
    }

    @Test
    void login_wrongPassword_throwsUnauthorized() {
        User user = User.builder()
                .id(1001L)
                .userAccount("alice")
                .userPassword(PasswordUtil.encode("secret123"))
                .role(UserRole.USER.getValue())
                .build();
        when(userService.getOne(any(QueryWrapper.class))).thenReturn(user);

        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUserAccount("alice");
        loginRequest.setUserPassword("wrong-pass");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login(loginRequest, new MockHttpServletRequest(), new MockHttpServletResponse()));
        assertEquals(ResponseCode.UNAUTHORIZED.getCode(), ex.getCode());
        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void register_success_savesEncodedPasswordAndEstablishesSession() {
        when(userService.exists(any(QueryWrapper.class))).thenReturn(false);
        when(userService.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(2002L);
            return true;
        });

        RegisterRequest request = new RegisterRequest();
        request.setUserAccount("bob");
        request.setUserPassword("pass1234");
        request.setConfirmPassword("pass1234");

        MockHttpServletResponse response = new MockHttpServletResponse();
        UserProfileVO profile = authService.register(request, new MockHttpServletRequest(), response);

        assertEquals(2002L, profile.getId());
        assertEquals("bob", profile.getUserAccount());
        assertEquals(UserRole.USER.getValue(), profile.getRole());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userService).save(userCaptor.capture());
        assertTrue(PasswordUtil.matches("pass1234", userCaptor.getValue().getUserPassword()));
        verify(valueOperations).set(anyString(), eq("2002"), eq(Duration.ofDays(7)));
        assertNotNull(response.getHeader(HttpHeaders.SET_COOKIE));
    }

    @Test
    void logout_deletesRedisKeyAndClearsCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("CODE_GEN_TOKEN", "active-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        authService.logout(request, response);

        verify(stringRedisTemplate).delete("codeGen:auth:token:active-token");
        String setCookie = response.getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie);
        assertTrue(setCookie.contains("CODE_GEN_TOKEN="));
        assertTrue(setCookie.contains("Max-Age=0"));
    }

    @Test
    void getCurrentUser_cachesWithinSameRequestAndRenewsWhenBelowHalfTtl() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("CODE_GEN_TOKEN", "valid-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));

        User dbUser = User.builder().id(3003L).userAccount("admin").role(UserRole.ADMIN.getValue()).build();
        when(valueOperations.get("codeGen:auth:token:valid-token")).thenReturn("3003");
        when(userService.getById(3003L)).thenReturn(dbUser);
        // 剩余 1 天 < 7 天的一半，应触发滑动续期
        when(stringRedisTemplate.getExpire("codeGen:auth:token:valid-token", TimeUnit.SECONDS))
                .thenReturn(Duration.ofDays(1).toSeconds());

        User first = authService.getCurrentUser();
        User second = authService.getCurrentUser();

        assertEquals(3003L, first.getId());
        assertEquals(first, second);
        // 同一请求内只查一次 Redis 和数据库
        verify(valueOperations, times(1)).get("codeGen:auth:token:valid-token");
        verify(userService, times(1)).getById(3003L);
        // 触发滑动续期
        verify(stringRedisTemplate).expire("codeGen:auth:token:valid-token", Duration.ofDays(7));
        assertNotNull(response.getHeader(HttpHeaders.SET_COOKIE));
    }

    @Test
    void getCurrentUser_missingCookieOrExpiredToken_throwsUnauthorized() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        BusinessException missingEx = assertThrows(BusinessException.class, () -> authService.getCurrentUser());
        assertEquals(ResponseCode.UNAUTHORIZED.getCode(), missingEx.getCode());

        request.setCookies(new Cookie("CODE_GEN_TOKEN", "expired-token"));
        when(valueOperations.get("codeGen:auth:token:expired-token")).thenReturn(null);

        BusinessException expiredEx = assertThrows(BusinessException.class, () -> authService.getCurrentUser());
        assertEquals(ResponseCode.UNAUTHORIZED.getCode(), expiredEx.getCode());
    }

    @Test
    void getCurrentUser_deletedUser_clearsRedisAndThrowsUnauthorized() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("CODE_GEN_TOKEN", "orphan-token"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        when(valueOperations.get("codeGen:auth:token:orphan-token")).thenReturn("9999");
        when(userService.getById(9999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.getCurrentUser());
        assertEquals(ResponseCode.UNAUTHORIZED.getCode(), ex.getCode());
        verify(stringRedisTemplate).delete("codeGen:auth:token:orphan-token");
    }
}
