package com.example.delivery_gateway.interceptor;

import com.example.delivery_gateway.exception.UnauthorizedException;
import com.example.delivery_gateway.util.MessageService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.HandlerExceptionResolver;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminApiKeyFilterTest {

    private static final String VALID_API_KEY = "test-admin-key";

    @Mock
    private MessageService messageService;

    @Mock
    private HandlerExceptionResolver exceptionResolver;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    private AdminApiKeyFilter adminApiKeyFilter;

    @BeforeEach
    void setUp() {
        adminApiKeyFilter = new AdminApiKeyFilter(VALID_API_KEY, messageService, exceptionResolver);
    }

    @Test
    void it_should_do_filter_if_path_does_not_start_with_admin() throws Exception {
        // Given
        when(request.getRequestURI()).thenReturn("/api/deliveries");

        // When
        adminApiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(request, response);
        verify(request, never()).getHeader(anyString());
    }

    @Test
    void it_should_resolve_exception_if_api_key_is_missing() throws Exception {
        // Given
        when(request.getRequestURI()).thenReturn("/admin/companies");
        when(request.getHeader("X-API-KEY")).thenReturn(null);
        when(messageService.getMessage(anyString())).thenReturn("Missing key");

        // When
        adminApiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(exceptionResolver).resolveException(eq(request), eq(response), eq(null), any(UnauthorizedException.class));
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void it_should_resolve_exception_if_api_key_is_invalid() throws Exception {
        // Given
        when(request.getRequestURI()).thenReturn("/admin/companies");
        when(request.getHeader("X-API-KEY")).thenReturn("wrong-key");
        when(messageService.getMessage(anyString())).thenReturn("Invalid key");

        // When
        adminApiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(exceptionResolver).resolveException(eq(request), eq(response), eq(null), any(UnauthorizedException.class));
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void it_should_do_filter_if_api_key_is_valid() throws Exception {
        // Given
        when(request.getRequestURI()).thenReturn("/admin/companies");
        when(request.getHeader("X-API-KEY")).thenReturn(VALID_API_KEY);

        // When
        adminApiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(request, response);
        verify(exceptionResolver, never()).resolveException(any(), any(), any(), any());
    }
}
