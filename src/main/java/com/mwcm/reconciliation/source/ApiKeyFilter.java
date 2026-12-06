package com.mwcm.reconciliation.source;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class ApiKeyFilter extends OncePerRequestFilter {
    static final String HEADER = "X-Api-Key";
    private static final Pattern PATH = Pattern.compile(
            "^/api/v1/sources/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/transactions$");

    private final IntegrationSourceRepository sources;

    public ApiKeyFilter(IntegrationSourceRepository sources) {
        this.sources = sources;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || path(request) == null;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        Matcher matcher = path(request);
        String apiKey = request.getHeader(HEADER);
        if (apiKey == null || apiKey.isBlank()) {
            reject(response, HttpStatus.UNAUTHORIZED, "api key is required");
            return;
        }

        UUID sourceId = UUID.fromString(matcher.group(1));
        IntegrationSource source = sources.findById(sourceId).orElse(null);
        if (source == null) {
            reject(response, HttpStatus.NOT_FOUND, "integration source not found: " + sourceId);
            return;
        }
        if (!source.matchesApiKey(apiKey)) {
            reject(response, HttpStatus.UNAUTHORIZED, "api key is not valid for this source");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private Matcher path(HttpServletRequest request) {
        String uri = request.getRequestURI().substring(request.getContextPath().length());
        Matcher matcher = PATH.matcher(uri);
        return matcher.matches() ? matcher : null;
    }

    private void reject(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
