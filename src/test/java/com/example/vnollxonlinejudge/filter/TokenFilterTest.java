package com.example.vnollxonlinejudge.filter;

import com.example.vnollxonlinejudge.service.RedisService;
import com.example.vnollxonlinejudge.utils.JwtToken;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenFilterTest {

    @Mock
    private RedisService redisService;

    private TokenFilter filter;
    private FilterChain chain;

    @BeforeEach
    void setUp() {
        filter = new TokenFilter(redisService);
        chain = mock(FilterChain.class);
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void publicPathDoesNotRequireTokenOrParseIt() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/user/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(redisService, never()).getValueByKey(anyString());
    }

    @Test
    void optionalPathAllowsAnonymousRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/user/7");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void protectedPathRejectsMissingToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/judge/submit");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void optionalPathTreatsInvalidTokenAsAnonymous() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/submission/list");
        request.addHeader("Authorization", "Bearer expired");
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (MockedStatic<JwtToken> jwt = mockStatic(JwtToken.class)) {
            jwt.when(() -> JwtToken.validateToken("expired")).thenReturn(false);
            filter.doFilter(request, response, chain);
        }

        verify(chain).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void protectedPathRejectsInvalidToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/judge/submit");
        request.addHeader("Authorization", "Bearer bad");
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (MockedStatic<JwtToken> jwt = mockStatic(JwtToken.class)) {
            jwt.when(() -> JwtToken.validateToken("bad")).thenReturn(false);
            filter.doFilter(request, response, chain);
        }

        assertThat(response.getStatus()).isEqualTo(401);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void validTokenSetsUserContextDuringChain() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/submission/list");
        request.addHeader("Authorization", "Bearer good");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(redisService.getValueByKey(anyString())).thenReturn(null);
        when(redisService.IsExists(anyString())).thenReturn(false);
        doAnswer(invocation -> {
            assertThat(UserContextHolder.getCurrentUserId()).isEqualTo(7L);
            assertThat(UserContextHolder.getCurrentUserIdentity()).isEqualTo("USER");
            return null;
        }).when(chain).doFilter(request, response);

        try (MockedStatic<JwtToken> jwt = mockStatic(JwtToken.class)) {
            jwt.when(() -> JwtToken.validateToken("good")).thenReturn(true);
            jwt.when(() -> JwtToken.getUserIdFromToken("good")).thenReturn("7");
            jwt.when(() -> JwtToken.getUserIdentityFromToken("good")).thenReturn("USER");
            filter.doFilter(request, response, chain);
        }

        verify(redisService).setKey(anyString(), eq("good"), eq(86400L));
        assertThat(UserContextHolder.getCurrentUserId()).isNull();
    }

    @Test
    void tokenFromOtherDeviceIsRejected() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/submission/list");
        request.addHeader("Authorization", "Bearer old");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(redisService.getValueByKey(anyString())).thenReturn("newer-token");

        try (MockedStatic<JwtToken> jwt = mockStatic(JwtToken.class)) {
            jwt.when(() -> JwtToken.validateToken("old")).thenReturn(true);
            jwt.when(() -> JwtToken.getUserIdFromToken("old")).thenReturn("7");
            jwt.when(() -> JwtToken.getUserIdentityFromToken("old")).thenReturn("USER");
            filter.doFilter(request, response, chain);
        }

        assertThat(response.getStatus()).isEqualTo(401);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void loggedOutTokenIsRejected() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/submission/list");
        request.addHeader("Authorization", "Bearer good");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(redisService.getValueByKey(anyString())).thenReturn("good");
        when(redisService.IsExists(anyString())).thenReturn(true);

        try (MockedStatic<JwtToken> jwt = mockStatic(JwtToken.class)) {
            jwt.when(() -> JwtToken.validateToken("good")).thenReturn(true);
            jwt.when(() -> JwtToken.getUserIdFromToken("good")).thenReturn("7");
            jwt.when(() -> JwtToken.getUserIdentityFromToken("good")).thenReturn("USER");
            filter.doFilter(request, response, chain);
        }

        assertThat(response.getStatus()).isEqualTo(401);
        verify(chain, never()).doFilter(request, response);
    }
}
