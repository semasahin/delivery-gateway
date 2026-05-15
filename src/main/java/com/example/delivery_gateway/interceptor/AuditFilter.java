package com.example.delivery_gateway.interceptor;

import com.example.delivery_gateway.domain.AuditLog;
import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.service.AuditService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
@Slf4j
public class AuditFilter extends OncePerRequestFilter {

    private final AuditService auditService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getServletPath();
        return !(path.startsWith("/admin") || path.startsWith("/deliveries"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(request);
        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);

        try {
            filterChain.doFilter(requestWrapper, responseWrapper);
        } finally {
            logAudit(requestWrapper, responseWrapper);
            responseWrapper.copyBodyToResponse();
        }
    }

    private void logAudit(ContentCachingRequestWrapper request, ContentCachingResponseWrapper response) {
        try {
            String requestPayload = new String(request.getContentAsByteArray(), StandardCharsets.UTF_8);
            String responsePayload = new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);

            Company company = (Company) request.getAttribute(ApiKeyFilter.COMPANY_ATTRIBUTE);

            AuditLog auditLog = AuditLog.builder()
                    .method(request.getMethod())
                    .uri(request.getRequestURI())
                    .statusCode(response.getStatus())
                    .requestPayload(requestPayload.isEmpty() ? null : requestPayload)
                    .responsePayload(responsePayload.isEmpty() ? null : responsePayload)
                    .remoteAddress(request.getRemoteAddr())
                    .companyName(company != null ? company.getName() : "ANONYMOUS")
                    .build();

            auditService.log(auditLog);
        } catch (Exception e) {
            log.error("Failed to persist audit log for URI: {}", request.getRequestURI(), e);
        }
    }
}