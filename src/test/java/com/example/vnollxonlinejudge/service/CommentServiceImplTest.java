package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.convert.CommentConvert;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.CommentMapper;
import com.example.vnollxonlinejudge.mapper.UserMapper;
import com.example.vnollxonlinejudge.model.dto.comment.PublishCommentDTO;
import com.example.vnollxonlinejudge.model.entity.Comment;
import com.example.vnollxonlinejudge.model.entity.Notification;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.producer.NotificationProducer;
import com.example.vnollxonlinejudge.service.serviceImpl.CommentServiceImpl;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceImplTest {

    @Mock private NotificationProducer notificationProducer;
    @Mock private CommentConvert commentConvert;
    @Mock private UserMapper userMapper;
    @Mock private CommentMapper commentMapper;

    private CommentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CommentServiceImpl(notificationProducer, commentConvert, userMapper);
        ReflectionTestUtils.setField(service, "baseMapper", commentMapper);
        lenient().when(userMapper.selectById(1L))
                .thenReturn(User.builder().id(1L).name("Alice").avatar("avatar").build());
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void publishUsesServerSideUsernameAndTime() {
        when(commentMapper.insert(any(Comment.class))).thenAnswer(invocation -> {
            Comment comment = invocation.getArgument(0);
            comment.setId(99L);
            return 1;
        });
        PublishCommentDTO dto = new PublishCommentDTO();
        dto.setProblemId(10L);
        dto.setContent("hello");

        service.publishComment(dto, 1L);

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentMapper).insert(captor.capture());
        Comment saved = captor.getValue();
        assertThat(saved.getId()).isEqualTo(99L);
        assertThat(saved.getUserId()).isEqualTo(1L);
        assertThat(saved.getUsername()).isEqualTo("Alice");
        assertThat(saved.getCreateTime()).matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}");
        assertThat(saved.getProblemId()).isEqualTo(10L);
        verify(notificationProducer, never()).sendNotification(any());
    }

    @Test
    void replyNotificationUsesParentAuthorAndInsertedCommentId() {
        Comment parent = Comment.builder()
                .id(5L).userId(2L).problemId(10L).username("Bob").build();
        when(commentMapper.selectById(5L)).thenReturn(parent);
        when(commentMapper.insert(any(Comment.class))).thenAnswer(invocation -> {
            Comment comment = invocation.getArgument(0);
            comment.setId(99L);
            return 1;
        });
        PublishCommentDTO dto = new PublishCommentDTO();
        dto.setProblemId(10L);
        dto.setParentId(5L);
        dto.setContent("reply");

        service.publishComment(dto, 1L);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationProducer).sendNotification(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(2L);
        assertThat(captor.getValue().getCommentId()).isEqualTo(99L);
        assertThat(captor.getValue().getDescription()).contains("Alice").contains("reply");
    }

    @Test
    void replyToCommentInAnotherProblemIsRejected() {
        when(commentMapper.selectById(5L)).thenReturn(Comment.builder()
                .id(5L).userId(2L).problemId(11L).build());
        PublishCommentDTO dto = new PublishCommentDTO();
        dto.setProblemId(10L);
        dto.setParentId(5L);
        dto.setContent("reply");

        assertThatThrownBy(() -> service.publishComment(dto, 1L))
                .isInstanceOf(BusinessException.class);
        verify(commentMapper, never()).insert(any());
    }

    @Test
    void deleteRequiresOwnerOrAdmin() {
        Comment comment = Comment.builder().id(1L).userId(1L).build();
        when(commentMapper.selectById(1L)).thenReturn(comment);

        assertThatThrownBy(() -> service.deleteComment(1L, 2L))
                .isInstanceOf(BusinessException.class);

        UserContextHolder.setCurrentUserIdentity("ADMIN");
        service.deleteComment(1L, 2L);
        verify(commentMapper).deleteById(1L);
    }

    @Test
    void ownerCanDeleteOwnComment() {
        when(commentMapper.selectById(1L)).thenReturn(Comment.builder().id(1L).userId(1L).build());

        service.deleteComment(1L, 1L);

        verify(commentMapper).deleteById(1L);
    }
}
