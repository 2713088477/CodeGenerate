package com.hao.backend.annotation;

import com.hao.backend.model.enums.UserRole;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 登录与角色权限校验注解，可标注在类或方法上。
 * 方法上的注解优先级高于类上的注解。
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AuthCheck {

    /**
     * 必须具备的角色列表。
     * 为空表示仅要求已登录；指定角色（如 {@link UserRole#ADMIN}）时，当前用户必须满足其一。
     */
    UserRole[] mustRole() default {};
}
