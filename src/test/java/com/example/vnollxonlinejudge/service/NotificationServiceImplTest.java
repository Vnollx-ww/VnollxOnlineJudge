package com.example.vnollxonlinejudge.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.NotificationMapper;
import com.example.vnollxonlinejudge.model.entity.Notification;
import com.example.vnollxonlinejudge.model.vo.notification.NotificationVo;
import com.example.vnollxonlinejudge.service.serviceImpl.NotificationServiceImpl;
import com.example.vnollxonlinejudge.websocket.NotificationWebSocketHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock private UserService userService;
    @Mock private NotificationWebSocketHandler webSocketHandler;
    @Mock private NotificationMapper notificationMapper;

    private NotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new NotificationServiceImpl(userService, webSocketHandler);
        ReflectionTestUtils.setField(service, "baseMapper", notificationMapper);
    }

    @Test
    void infoReturnsOnlyOwnedNotificationAndMarksItRead() {
        Notification notification = Notification.builder()
                .id(1L).userId(7L).isRead(false).title("t").build();
        NotificationServiceImpl spyService = spy(service);
        doReturn(notification).when(spyService).getOne(any());
        when(notificationMapper.update(org.mockito.ArgumentMatchers.isNull(), any(Wrapper.class))).thenReturn(1);

        NotificationVo vo = spyService.getNotificationInfo(1L, 7L);

        assertThat(vo.getIs_read()).isTrue();
        verify(notificationMapper).update(org.mockito.ArgumentMatchers.isNull(), any(Wrapper.class));
    }

    @Test
    void infoRejectsForeignNotification() {
        NotificationServiceImpl spyService = spy(service);
        doReturn(null).when(spyService).getOne(any());

        assertThatThrownBy(() -> spyService.getNotificationInfo(1L, 8L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void alreadyReadNotificationDoesNotWriteAgain() {
        Notification notification = Notification.builder()
                .id(1L).userId(7L).isRead(true).title("t").build();
        NotificationServiceImpl spyService = spy(service);
        doReturn(notification).when(spyService).getOne(any());

        assertThat(spyService.getNotificationInfo(1L, 7L).getIs_read()).isTrue();
        verify(notificationMapper, never()).update(org.mockito.ArgumentMatchers.isNull(), any(Wrapper.class));
    }

    @Test
    void countFiltersReadAndUnreadStatus() {
        when(notificationMapper.selectCount(any())).thenReturn(2L);

        service.getNotificationCount(7L, "true", null);
        ArgumentCaptor<Wrapper<Notification>> readCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(notificationMapper).selectCount(readCaptor.capture());
        assertThat(readCaptor.getValue().getSqlSegment()).contains("is_read");

        service.getNotificationCount(7L, "false", null);
        ArgumentCaptor<Wrapper<Notification>> unreadCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(notificationMapper, org.mockito.Mockito.times(2)).selectCount(unreadCaptor.capture());
        assertThat(unreadCaptor.getValue().getSqlSegment()).contains("is_read");
    }

    @Test
    void deleteRequiresOwnership() {
        when(notificationMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> service.deleteNotification(1L, 8L))
                .isInstanceOf(BusinessException.class);
        verify(notificationMapper, never()).delete(any());
    }

    @Test
    void deleteRemovesOwnedNotification() {
        when(notificationMapper.selectCount(any())).thenReturn(1L);
        when(notificationMapper.delete(any())).thenReturn(1);

        service.deleteNotification(1L, 7L);

        verify(notificationMapper).delete(any());
    }
}
