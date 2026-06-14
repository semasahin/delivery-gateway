package com.example.delivery_gateway.interceptor;

import com.example.delivery_gateway.domain.AuditLog;
import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.service.AuditService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditFilterTest {

    @Mock
    private AuditService auditService;

    @Mock
    private FilterChain filterChain;

    @Captor
    private ArgumentCaptor<AuditLog> auditLogCaptor;

    private AuditFilter auditFilter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        auditFilter = new AuditFilter(auditService);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    void it_should_not_filter_if_path_is_not_admin_or_deliveries() throws Exception {
        // Given
        request.setServletPath("/swagger-ui");

        // When
        boolean shouldNotFilter = auditFilter.shouldNotFilter(request);

        // Then
        assertThat(shouldNotFilter).isTrue();
    }

    @Test
    void it_should_filter_if_path_is_admin() throws Exception {
        // Given
        request.setServletPath("/admin/companies");

        // When
        boolean shouldNotFilter = auditFilter.shouldNotFilter(request);

        // Then
        assertThat(shouldNotFilter).isFalse();
    }

    @Test
    void it_should_filter_if_path_is_deliveries() throws Exception {
        // Given
        request.setServletPath("/deliveries");

        // When
        boolean shouldNotFilter = auditFilter.shouldNotFilter(request);

        // Then
        assertThat(shouldNotFilter).isFalse();
    }

    @Test
    void it_should_log_audit_successfully() throws Exception {
        // Given
        request.setMethod("POST");
        request.setRequestURI("/deliveries");
        request.setContent("{\"trackingNumber\":\"123\"}".getBytes(StandardCharsets.UTF_8));
        request.setRemoteAddr("127.0.0.1");

        Company company = Company.builder().name("Test Company").build();
        request.setAttribute(ApiKeyFilter.COMPANY_ATTRIBUTE, company);

        // When
        doAnswer(invocation -> {
            ContentCachingRequestWrapper requestWrapper = invocation.getArgument(0);
            requestWrapper.getInputStream().readAllBytes();
            
            ContentCachingResponseWrapper responseWrapper = invocation.getArgument(1);
            responseWrapper.setStatus(201);
            responseWrapper.getWriter().write("{\"status\":\"success\"}");
            return null;
        }).when(filterChain).doFilter(any(ContentCachingRequestWrapper.class), any(ContentCachingResponseWrapper.class));

        auditFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(auditService).log(auditLogCaptor.capture());
        AuditLog capturedLog = auditLogCaptor.getValue();

        assertThat(capturedLog.getMethod()).isEqualTo("POST");
        assertThat(capturedLog.getUri()).isEqualTo("/deliveries");
        assertThat(capturedLog.getStatusCode()).isEqualTo(201);
        assertThat(capturedLog.getRequestPayload()).isEqualTo("{\"trackingNumber\":\"123\"}");
        assertThat(capturedLog.getResponsePayload()).isEqualTo("{\"status\":\"success\"}");
        assertThat(capturedLog.getRemoteAddress()).isEqualTo("127.0.0.1");
        assertThat(capturedLog.getCompanyName()).isEqualTo("Test Company");
    }

    @Test
    void it_should_log_anonymous_when_company_is_null() throws Exception {
        // Given
        request.setMethod("GET");
        request.setRequestURI("/admin");

        doAnswer(invocation -> {
            ContentCachingResponseWrapper responseWrapper = invocation.getArgument(1);
            responseWrapper.setStatus(200);
            return null;
        }).when(filterChain).doFilter(any(ContentCachingRequestWrapper.class), any(ContentCachingResponseWrapper.class));

        // When
        auditFilter.doFilterInternal(request, response, filterChain);

        // Then
        verify(auditService).log(auditLogCaptor.capture());
        AuditLog capturedLog = auditLogCaptor.getValue();

        assertThat(capturedLog.getCompanyName()).isEqualTo("ANONYMOUS");
    }
}
