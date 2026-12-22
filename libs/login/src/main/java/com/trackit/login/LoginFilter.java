package com.trackit.login;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.PathContainer;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderInitializationException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Finds out who sent a request, and refuses it when nobody did. Controllers read the user from the X-User-Id header,
 * which only this filter fills in: one sent from outside is taken away.
 */
public class LoginFilter extends OncePerRequestFilter {

    public static final String USER_HEADER = "X-User-Id";
    public static final String INTERNAL_KEY_HEADER = "X-Internal-Key";

    private static final Logger log = LoggerFactory.getLogger(LoginFilter.class);
    private static final String BEARER = "Bearer ";
    private static final List<String> DOCS = List.of("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html");

    private final LoginProperties properties;
    private final JwtDecoder decoder;
    private final String internalKey;
    private final List<PathPattern> publicPaths;

    /** @param internalKey what other services prove themselves with, or null when none of them calls this one */
    public LoginFilter(LoginProperties properties, JwtDecoder decoder, String internalKey) {
        this.properties = properties;
        this.decoder = decoder;
        this.internalKey = internalKey == null || internalKey.isBlank() ? null : internalKey;
        this.publicPaths = Stream.concat(properties.publicPaths().stream(),
                        properties.openDocs() ? DOCS.stream() : Stream.empty())
                .map(PathPatternParser.defaultInstance::parse).toList();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getHeader(INTERNAL_KEY_HEADER) != null) {
            //Another service, which says itself whose data it needs, or that it's nobody's
            if (isInternalKey(request.getHeader(INTERNAL_KEY_HEADER))) chain.doFilter(request, response);
            else refuse(response, HttpStatus.UNAUTHORIZED, "Wrong internal key");
            return;
        }
        if (isPublic(request)) {
            chain.doFilter(new RequestOfUser(request, null), response);
            return;
        }
        if (!properties.usesTokens()) {
            if (request.getHeader(USER_HEADER) != null) chain.doFilter(request, response);
            else refuse(response, HttpStatus.UNAUTHORIZED, "Log in first");
            return;
        }

        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            refuse(response, HttpStatus.UNAUTHORIZED, "Log in first");
            return;
        }
        UUID user;
        try {
            user = UUID.fromString(decoder.decode(authorization.substring(BEARER.length()).trim()).getSubject());
        } catch (BadJwtException | IllegalArgumentException | NullPointerException e) {
            //Expired, changed, made for something else, or of an app instead of a person
            refuse(response, HttpStatus.UNAUTHORIZED, "Log in again");
            return;
        } catch (JwtException | JwtDecoderInitializationException e) {
            //Only the type, because the message may repeat parts of the token
            log.error("Tokens can't be checked, is the login service reachable? {}", e.getClass().getSimpleName());
            refuse(response, HttpStatus.SERVICE_UNAVAILABLE, "Logging in isn't possible right now. Try again in a moment.");
            return;
        }
        chain.doFilter(new RequestOfUser(request, user.toString()), response);
    }

    private boolean isPublic(HttpServletRequest request) {
        PathContainer path = PathContainer.parsePath(request.getRequestURI().substring(request.getContextPath().length()));
        return publicPaths.stream().anyMatch(pattern -> pattern.matches(path));
    }

    //Compared in constant time, so that the key can't be guessed letter by letter
    private boolean isInternalKey(String sent) {
        return internalKey != null && MessageDigest.isEqual(
                internalKey.getBytes(StandardCharsets.UTF_8), sent.getBytes(StandardCharsets.UTF_8));
    }

    private static void refuse(HttpServletResponse response, HttpStatus status, String why) throws IOException {
        response.setStatus(status.value());
        if (status == HttpStatus.UNAUTHORIZED) response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"status\":%d,\"title\":\"%s\",\"detail\":\"%s\"}"
                .formatted(status.value(), status.getReasonPhrase(), why));
    }
}
