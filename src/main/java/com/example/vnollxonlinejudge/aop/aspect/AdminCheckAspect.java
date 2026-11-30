package com.example.vnollxonlinejudge.aop.aspect;

import com.example.vnollxonlinejudge.exception.PermissionDeniedException;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
public class AdminCheckAspect {
    @Before("execution(* com.example.vnollxonlinejudge.controller.Admin*.*(..))")
    public void checkAdminIdentity() {
        // 获取当前请求
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();

        String requestUri = request.getRequestURI();
        if ("/api/v1/admin/permission/my/permissions".equals(requestUri)
                || "/api/v1/admin/permission/my/roles".equals(requestUri)) {
            return;
        }

        // 从请求属性中获取身份信息
        String identity = (String) request.getAttribute("identity");

        // 检查身份：仅管理员/超管/教师可进入管理端接口，细粒度权限仍由 @RequirePermission 校验
        if (!"ADMIN".equals(identity) && !"SUPER_ADMIN".equals(identity) && !"TEACHER".equals(identity)) {
            throw new PermissionDeniedException("权限不足，需要管理员权限");
        }
    }
}
