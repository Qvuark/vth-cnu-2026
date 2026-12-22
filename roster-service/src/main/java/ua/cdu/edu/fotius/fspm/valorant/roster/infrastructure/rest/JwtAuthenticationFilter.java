package ua.cdu.edu.fotius.fspm.valorant.roster.infrastructure.rest;

import java.util.Set;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MutableHttpResponse;
import io.micronaut.http.annotation.Filter;
import io.micronaut.http.filter.HttpServerFilter;
import io.micronaut.http.filter.ServerFilterChain;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.reactivestreams.Publisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
import ua.cdu.edu.fotius.fspm.valorant.roster.application.JwtTokenService;

/**
 * Authenticates incoming API requests by validating the {@code Authorization: Bearer <token>} header.
 *
 * <p>Two endpoints are intentionally public: login ({@code POST /api/v1/auth/login}), because it is
 * how clients obtain a token, and the health check ({@code GET /api/v1/health}).</p>
 *
 * <p>Token validation is stateless: the filter checks the token prefix
 * ({@code jwt-token-for-}) via {@link JwtTokenService}. No database lookup, no signing keys,
 * nothing secret is stored or committed.</p>
 */
@Filter(patterns = "/api/v1/**")
@Singleton
public class JwtAuthenticationFilter implements HttpServerFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final Set<String> PUBLIC_PATHS = Set.of("/api/v1/auth/login", "/api/v1/health");
    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenService tokenService;

    @Inject
    public JwtAuthenticationFilter(JwtTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public Publisher<MutableHttpResponse<?>> doFilter(
            HttpRequest<?> request,
            ServerFilterChain chain) {

        // Login issues the token, health is probed before any login — both must work without one
        if (PUBLIC_PATHS.contains(request.getPath())) {
            return chain.proceed(request);
        }

        // Every other /api/v1/** route requires a valid Bearer token.
        // The frontend's mock fallback must never reach a live backend —
        // in normal operation login issues a real "jwt-token-for-<tag>" token first.
        String authHeader = request.getHeaders().get(AUTH_HEADER);

        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            log.warn("Auth filter - missing/invalid Authorization header for {}", request.getPath());
            return Mono.just(HttpResponse.unauthorized()
                    .body(new RosterController.ErrorDto("MISSING_TOKEN",
                            "Authorization header with Bearer token is required")));
        }

        String token = authHeader.substring(BEARER_PREFIX.length());

        if (!tokenService.isValidToken(token)) {
            log.warn("Auth filter - invalid token for {}", request.getPath());
            return Mono.just(HttpResponse.unauthorized()
                    .body(new RosterController.ErrorDto("INVALID_TOKEN",
                            "Token is invalid or expired")));
        }

        log.info("Auth filter - authenticated: {} {}", request.getMethod(), request.getPath());
        // Token is valid — proceed to the controller
        return chain.proceed(request);
    }
}
