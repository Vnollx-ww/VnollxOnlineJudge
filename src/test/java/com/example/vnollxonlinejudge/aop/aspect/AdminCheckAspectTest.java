package com.example.vnollxonlinejudge.aop.aspect;

import com.example.vnollxonlinejudge.exception.PermissionDeniedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminCheckAspectTest {

    private final AdminCheckAspect aspect = new AdminCheckAspect();
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        request = new MockHttpServletRequest("GET", "/api/v1/admin/user/list");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void rejectsMissingOrRegularUserIdentity() {
        assertThatThrownBy(aspect::checkAdminIdentity).isInstanceOf(PermissionDeniedException.class);

        request.setAttribute("identity", "USER");
        assertThatThrownBy(aspect::checkAdminIdentity).isInstanceOf(PermissionDeniedException.class);

        request.setAttribute("identity", "VIP");
        assertThatThrownBy(aspect::checkAdminIdentity).isInstanceOf(PermissionDeniedException.class);
    }

    @Test
    void allowsAdminTeacherAndSuperAdmin() {
        for (String identity : new String[]{"ADMIN", "TEACHER", "SUPER_ADMIN"}) {
            request.setAttribute("identity", identity);
            assertThatCode(aspect::checkAdminIdentity).doesNotThrowAnyException();
        }
    }

    @Test
    void allowsSelfPermissionEndpoints() {
        request.setRequestURI("/api/v1/admin/permission/my/permissions");
        request.setAttribute("identity", "USER");

        assertThatCode(aspect::checkAdminIdentity).doesNotThrowAnyException();
    }
}
