package com.example.delivery_gateway.interceptor;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.exception.UnauthorizedException;
import com.example.delivery_gateway.repository.CompanyRepository;
import com.example.delivery_gateway.util.MessageService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiKeyFilterTest {

    @Mock
    private CompanyRepository companyRepository;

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

    private ApiKeyFilter apiKeyFilter;

    @BeforeEach
    void setUp() {
        apiKeyFilter = new ApiKeyFilter(companyRepository, messageService, exceptionResolver);
    }

    @Test
    void it_should_not_filter_public_paths() throws ServletException, IOException {
        // Given
        when(request.getRequestURI()).thenReturn("/swagger-ui/index.html");

        // When
        apiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(request, response);
        verify(request, never()).getHeader("X-API-KEY");
    }

    @Test
    void it_should_resolve_exception_when_api_key_is_missing() throws ServletException, IOException {
        // Given
        when(request.getRequestURI()).thenReturn("/api/deliveries");
        when(request.getHeader("X-API-KEY")).thenReturn(null);
        when(messageService.getMessage(anyString())).thenReturn("Missing key");

        // When
        apiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(exceptionResolver).resolveException(eq(request), eq(response), eq(null), any(UnauthorizedException.class));
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void it_should_resolve_exception_when_company_not_found() throws ServletException, IOException {
        // Given
        when(request.getRequestURI()).thenReturn("/api/deliveries");
        when(request.getHeader("X-API-KEY")).thenReturn("invalid-key");
        when(companyRepository.findByApiKey("invalid-key")).thenReturn(Optional.empty());
        when(messageService.getMessage(anyString())).thenReturn("Invalid key");

        // When
        apiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(exceptionResolver).resolveException(eq(request), eq(response), eq(null), any(UnauthorizedException.class));
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void it_should_resolve_exception_when_company_is_inactive() throws ServletException, IOException {
        // Given
        Company inactiveCompany = Company.builder().active(false).build();
        when(request.getRequestURI()).thenReturn("/api/deliveries");
        when(request.getHeader("X-API-KEY")).thenReturn("inactive-key");
        when(companyRepository.findByApiKey("inactive-key")).thenReturn(Optional.of(inactiveCompany));
        when(messageService.getMessage(anyString())).thenReturn("Inactive key");

        // When
        apiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(exceptionResolver).resolveException(eq(request), eq(response), eq(null), any(UnauthorizedException.class));
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void it_should_set_attribute_and_continue_when_key_is_valid() throws ServletException, IOException {
        // Given
        Company activeCompany = Company.builder().active(true).build();
        when(request.getRequestURI()).thenReturn("/api/deliveries");
        when(request.getHeader("X-API-KEY")).thenReturn("valid-key");
        when(companyRepository.findByApiKey("valid-key")).thenReturn(Optional.of(activeCompany));

        // When
        apiKeyFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(request).setAttribute(ApiKeyFilter.COMPANY_ATTRIBUTE, activeCompany);
        verify(filterChain).doFilter(request, response);
        verify(exceptionResolver, never()).resolveException(any(), any(), any(), any());
    }
}
