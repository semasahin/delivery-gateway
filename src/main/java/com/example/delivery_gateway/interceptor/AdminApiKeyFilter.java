package com.example.delivery_gateway.interceptor;

import com.example.delivery_gateway.exception.UnauthorizedException;
import com.example.delivery_gateway.util.MessageService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

@Component
@Order(1) // Executed before ApiKeyFilter if needed
public class AdminApiKeyFilter extends OncePerRequestFilter {

    private final String adminApiKey;
    private final MessageService messageService;
    private final HandlerExceptionResolver exceptionResolver;

    public AdminApiKeyFilter(@Value("${admin.api-key}") String adminApiKey,
                             MessageService messageService,
                             @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        this.adminApiKey = adminApiKey;
        this.messageService = messageService;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();

        if (!path.startsWith("/admin")) {
            filterChain.doFilter(request, response);
            return;
        }

        String apiKey = request.getHeader("X-API-KEY");

        try {
            if (apiKey == null || apiKey.isBlank()) {
                throw new UnauthorizedException(messageService.getMessage("error.unauthorized.missing_key"));
            }

            if (!adminApiKey.equals(apiKey)) {
                throw new UnauthorizedException(messageService.getMessage("error.unauthorized.invalid_key"));
            }

            filterChain.doFilter(request, response);
        } catch (UnauthorizedException ex) {
            exceptionResolver.resolveException(request, response, null, ex);
        }
    }
}
