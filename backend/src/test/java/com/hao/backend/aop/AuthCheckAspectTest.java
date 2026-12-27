package com.hao.backend.aop;

import com.hao.backend.annotation.AuthCheck;
import com.hao.backend.common.BusinessException;
import com.hao.backend.common.ResponseCode;
import com.hao.backend.model.entity.User;
import com.hao.backend.model.enums.UserRole;
import com.hao.backend.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import jakarta.annotation.Resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * 验证 Spring AOP 真实代理下 @AuthCheck 在类级和方法级上的拦截效果。
 */
@SpringJUnitConfig(AuthCheckAspectTest.TestConfig.class)
class AuthCheckAspectTest {

    @Configuration
    @EnableAspectJAutoProxy
    static class TestConfig {

        @Bean
        AuthService authService() {
            return mock(AuthService.class);
        }

        @Bean
        AuthCheckAspect authCheckAspect(AuthService authService) {
            return new AuthCheckAspect(authService);
        }

        @Bean
        AdminOnlyTarget adminOnlyTarget() {
            return new AdminOnlyTarget();
        }

        @Bean
        MixedTarget mixedTarget() {
            return new MixedTarget();
        }
    }

    @AuthCheck(mustRole = UserRole.ADMIN)
    static class AdminOnlyTarget {
        public String manageUsers() {
            return "ok-admin";
        }
    }

    @AuthCheck
    static class MixedTarget {
        public String myApps() {
            return "ok-user";
        }

        @AuthCheck(mustRole = UserRole.ADMIN)
        public String allApps() {
            return "ok-all-apps";
        }
    }

    @Resource
    private AuthService authService;
    @Resource
    private AdminOnlyTarget adminOnlyTarget;
    @Resource
    private MixedTarget mixedTarget;

    @BeforeEach
    void setUp() {
        reset(authService);
    }

    @Test
    void classLevelAdminAnnotation_allowsAdminAndRejectsUserAndAnonymous() {
        when(authService.getCurrentUser()).thenThrow(new BusinessException(ResponseCode.UNAUTHORIZED));
        BusinessException unauth = assertThrows(BusinessException.class, () -> adminOnlyTarget.manageUsers());
        assertEquals(ResponseCode.UNAUTHORIZED.getCode(), unauth.getCode());

        reset(authService);
        when(authService.getCurrentUser()).thenReturn(User.builder().id(1L).role(UserRole.USER.getValue()).build());
        BusinessException forbidden = assertThrows(BusinessException.class, () -> adminOnlyTarget.manageUsers());
        assertEquals(ResponseCode.FORBIDDEN.getCode(), forbidden.getCode());

        reset(authService);
        when(authService.getCurrentUser()).thenReturn(User.builder().id(2L).role(UserRole.ADMIN.getValue()).build());
        assertEquals("ok-admin", adminOnlyTarget.manageUsers());
    }

    @Test
    void methodLevelAdminOverridesClassLevelLoginCheck() {
        // 普通登录用户可访问类级 @AuthCheck 的接口，但不能访问方法级 @AuthCheck(mustRole = ADMIN)
        when(authService.getCurrentUser()).thenReturn(User.builder().id(1L).role(UserRole.USER.getValue()).build());
        assertEquals("ok-user", mixedTarget.myApps());

        BusinessException forbidden = assertThrows(BusinessException.class, () -> mixedTarget.allApps());
        assertEquals(ResponseCode.FORBIDDEN.getCode(), forbidden.getCode());

        // 管理员两者均可访问
        reset(authService);
        when(authService.getCurrentUser()).thenReturn(User.builder().id(2L).role(UserRole.ADMIN.getValue()).build());
        assertEquals("ok-user", mixedTarget.myApps());
        assertEquals("ok-all-apps", mixedTarget.allApps());
    }
}
