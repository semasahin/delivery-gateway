package com.example.delivery_gateway.interceptor;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.exception.UnauthorizedException;
import com.example.delivery_gateway.repository.CompanyRepository;
import com.example.delivery_gateway.util.MessageService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ApiKeyFilter extends OncePerRequestFilter {

    public static final String COMPANY_ATTRIBUTE = "authenticatedCompany";

    private static final Set<String> PUBLIC_PATH_PREFIXES = Set.of(
            "/admin",
            "/swagger-ui",
            "/v3/api-docs",
            "/api-docs",
            "/webjars",
            "/actuator",
            "/favicon.ico",
            "/error"
    );

    private final CompanyRepository companyRepository;
    private final MessageService messageService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (isPublicPath(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String apiKey = request.getHeader("X-API-KEY");

        if (apiKey == null || apiKey.isBlank()) {
            throw new UnauthorizedException(messageService.getMessage("error.unauthorized.missing_key"));
        }

        Company company = companyRepository.findByApiKey(apiKey)
                .orElseThrow(() -> new UnauthorizedException(messageService.getMessage("error.unauthorized.invalid_key")));

        if (!company.isActive()) {
            throw new UnauthorizedException(messageService.getMessage("error.unauthorized.inactive_key"));
        }

        request.setAttribute(COMPANY_ATTRIBUTE, company);

        filterChain.doFilter(request, response);
    }

    private boolean isPublicPath(String path) {
        return PUBLIC_PATH_PREFIXES.stream().anyMatch(path::startsWith);
    }
}