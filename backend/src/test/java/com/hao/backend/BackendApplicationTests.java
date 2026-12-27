package com.hao.backend;

import com.hao.backend.common.BusinessException;
import com.hao.backend.common.ResponseCode;
import com.hao.backend.controller.AppController;
import com.hao.backend.controller.UserController;
import com.hao.backend.model.dto.user.UserQueryRequest;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class BackendApplicationTests {

    @Resource
    private UserController userController;

    @Resource
    private AppController appController;

    @Test
    void contextLoads() {
        assertTrue(AopUtils.isAopProxy(userController));
        assertTrue(AopUtils.isAopProxy(appController));

        // 未登录直接调用 @AuthCheck(mustRole = ADMIN) 保护的接口，应被 AOP 拦截抛出 UNAUTHORIZED
        BusinessException ex = assertThrows(BusinessException.class, () -> userController.page(new UserQueryRequest()));
        assertEquals(ResponseCode.UNAUTHORIZED.getCode(), ex.getCode());
    }

}
