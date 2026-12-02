package com.nextrisk.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.common.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Re-checks the account behind every bearer token: it must still exist, be enabled and hold exactly the roles
 * the token was issued with. Disabling an account or changing its role therefore takes effect immediately
 * instead of when the 15-minute access token expires.
 */
public class AccountStatusFilter extends OncePerRequestFilter {

    private final UserRepository users;
    private final ObjectMapper mapper;

    public AccountStatusFilter(UserRepository users, ObjectMapper mapper) {
        this.users = users;
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            Optional<User> user = parse(jwt.getToken().getSubject()).flatMap(users::findById);
            List<String> claimed = jwt.getToken().getClaimAsStringList(JwtService.ROLES_CLAIM);
            Set<String> tokenRoles = claimed == null ? Set.of() : new HashSet<>(claimed);
            boolean valid = user.isPresent() && user.get().isEnabled()
                    && user.get().getRoles().stream().map(Role::getName).collect(Collectors.toSet()).equals(tokenRoles);
            if (!valid) {
                SecurityContextHolder.clearContext();
                GlobalExceptionHandler.write(response, mapper, HttpStatus.UNAUTHORIZED,
                        "Authentication is required or the token is invalid", request.getRequestURI());
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static Optional<Long> parse(String subject) {
        try {
            return Optional.of(Long.parseLong(subject));
        } catch (NumberFormatException | NullPointerException e) {
            return Optional.empty();
        }
    }
}
