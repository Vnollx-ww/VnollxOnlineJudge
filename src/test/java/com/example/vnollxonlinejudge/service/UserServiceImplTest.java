package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.UserMapper;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.model.vo.user.UserVo;
import com.example.vnollxonlinejudge.service.serviceImpl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserServiceImplTest {

    @Mock private UserSolvedProblemService userSolvedProblemService;
    @Mock private RedisService redisService;
    @Mock private OssService ossService;
    @Mock private PermissionService permissionService;
    @Mock private UserMapper userMapper;

    private UserServiceImpl service;
    private User current;

    @BeforeEach
    void setUp() {
        service = spy(new UserServiceImpl(userSolvedProblemService, redisService, ossService, permissionService));
        ReflectionTestUtils.setField(service, "baseMapper", userMapper);
        current = User.builder()
                .id(7L)
                .name("OldName")
                .email("old@example.com")
                .signature("sig")
                .build();
        doReturn(current).when(service).getById(7L);
        doReturn(new UserVo(current)).when(service).getUserById(7L);
    }

    @Test
    void nameUpdateIgnoresClientSuppliedEmail() {
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        service.updateUserInfo(null, "attacker@example.com", "NewName", "sig2", 7L, "name", "");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("old@example.com");
        assertThat(captor.getValue().getName()).isEqualTo("NewName");
        verify(redisService, never()).checkKeyValue(anyString(), anyString());
    }

    @Test
    void missingOptionDoesNotThrowAndKeepsEmail() {
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        service.updateUserInfo(null, "attacker@example.com", "NewName", null, 7L, null, null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("old@example.com");
    }

    @Test
    void emailUpdateRequiresVerifyCode() {
        when(redisService.checkKeyValue(anyString(), anyString())).thenReturn(false);

        assertThatThrownBy(() -> service.updateUserInfo(
                null, "new@example.com", "OldName", "sig", 7L, "email", "bad"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("验证码");
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    void emailUpdateWritesNewEmailAfterVerification() {
        when(redisService.checkKeyValue(anyString(), anyString())).thenReturn(true);
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        service.updateUserInfo(null, "new@example.com", "OldName", "sig", 7L, "email", "123456");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("new@example.com");
        verify(redisService).deleteKey(anyString());
    }

    @Test
    void nameConflictIsRejected() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.updateUserInfo(
                null, "old@example.com", "Taken", "sig", 7L, "name", ""))
                .isInstanceOf(BusinessException.class);
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    void unknownOptionIsRejected() {
        assertThatThrownBy(() -> service.updateUserInfo(
                null, "old@example.com", "OldName", "sig", 7L, "role", ""))
                .isInstanceOf(BusinessException.class);
    }
}
