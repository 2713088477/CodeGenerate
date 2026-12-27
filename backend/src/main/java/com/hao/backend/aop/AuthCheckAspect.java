package com.hao.backend.aop;

import com.hao.backend.annotation.AuthCheck;
import com.hao.backend.common.BusinessException;
import com.hao.backend.common.ResponseCode;
import com.hao.backend.model.entity.User;
import com.hao.backend.model.enums.UserRole;
import com.hao.backend.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * 基于 AOP 的登录与角色权限校验切面。
 */
@Aspect
@Component
@RequiredArgsConstructor
public class AuthCheckAspect {

    private final AuthService authService;

    @Around("@within(com.hao.backend.annotation.AuthCheck) || @annotation(com.hao.backend.annotation.AuthCheck)")
    public Object doInterceptor(ProceedingJoinPoint joinPoint) throws Throwable {
        AuthCheck authCheck = resolveAuthCheck(joinPoint);
        if (authCheck == null) {
            return joinPoint.proceed();
        }

        // 1. 校验登录状态（未登录或登录失效会抛出 UNAUTHORIZED）
        User currentUser = authService.getCurrentUser();

        // 2. 未限定角色时，仅要求已登录即可放行
        UserRole[] requiredRoles = authCheck.mustRole();
        if (requiredRoles.length == 0) {
            return joinPoint.proceed();
        }

        // 3. 校验当前用户角色是否满足要求
        UserRole userRole = UserRole.fromValue(currentUser.getRole());
        boolean matched = userRole != null && Arrays.asList(requiredRoles).contains(userRole);
        if (!matched) {
            throw new BusinessException(ResponseCode.FORBIDDEN, "无权限访问");
        }

        return joinPoint.proceed();
    }

    private AuthCheck resolveAuthCheck(ProceedingJoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Class<?> targetClass = joinPoint.getTarget().getClass();
        Method specificMethod = AopUtils.getMostSpecificMethod(signature.getMethod(), targetClass);

        // 方法级注解优先于类级注解
        //1.先看方法上面的注解
        AuthCheck methodAnnotation = AnnotatedElementUtils.findMergedAnnotation(specificMethod, AuthCheck.class);
        if (methodAnnotation != null) {
            return methodAnnotation;
        }
        //2.再看类上面的注解
        return AnnotatedElementUtils.findMergedAnnotation(targetClass, AuthCheck.class);
    }
}
