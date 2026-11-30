package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.model.result.Result;
import com.example.vnollxonlinejudge.model.vo.user.UserVo;
import com.example.vnollxonlinejudge.service.OssService;
import com.example.vnollxonlinejudge.service.StatisticsService;
import com.example.vnollxonlinejudge.service.UserService;
import com.example.vnollxonlinejudge.service.UserTagService;
import com.example.vnollxonlinejudge.service.WsTicketService;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock private UserService userService;
    @Mock private UserTagService userTagService;
    @Mock private StatisticsService statisticsService;
    @Mock private OssService ossService;
    @Mock private WsTicketService wsTicketService;

    private UserController controller;

    @BeforeEach
    void setUp() {
        controller = new UserController(userService, userTagService, statisticsService, ossService, wsTicketService);
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void anonymousPublicProfileHidesEmailAndLastLogin() {
        UserVo user = userVo();
        when(userService.getUserById(2L)).thenReturn(user);

        Result<UserVo> result = controller.getUserById(2L);

        assertThat(result.getData().getEmail()).isNull();
        assertThat(result.getData().getLastLoginTime()).isNull();
    }

    @Test
    void selfProfileKeepsEmail() {
        UserContextHolder.setCurrentUserId(2L);
        UserVo user = userVo();
        when(userService.getUserById(2L)).thenReturn(user);

        assertThat(controller.getUserById(2L).getData().getEmail()).isEqualTo("u@example.com");
    }

    @Test
    void adminProfileKeepsEmail() {
        UserContextHolder.setCurrentUserIdentity("ADMIN");
        UserVo user = userVo();
        when(userService.getUserById(2L)).thenReturn(user);

        assertThat(controller.getUserById(2L).getData().getEmail()).isEqualTo("u@example.com");
    }

    @Test
    void wsTicketUsesCurrentUserAndCompetition() {
        UserContextHolder.setCurrentUserId(7L);
        when(wsTicketService.issue(7L, 3L)).thenReturn("ticket");

        Result<String> result = controller.createWsTicket(3L);

        assertThat(result.getData()).isEqualTo("ticket");
        verify(wsTicketService).issue(7L, 3L);
    }

    private UserVo userVo() {
        UserVo user = new UserVo();
        user.setId(2L);
        user.setEmail("u@example.com");
        user.setLastLoginTime(java.time.LocalDateTime.now());
        return user;
    }
}
