package ro.trailbuddy.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import ro.trailbuddy.entity.AccountStatus;

import java.io.IOException;
import java.util.regex.Pattern;

/**
 * Enforces account sanctions in one place for every endpoint.
 * Banned accounts may only see their own profile and notifications, appeal, and log out.
 * Restricted accounts may read everything, but only perform mutations that withdraw or clean up their own things.
 */
@Component
@RequiredArgsConstructor
public class AccountStatusFilter extends OncePerRequestFilter {
    private static final Pattern ALWAYS = Pattern.compile(
            "/api/v1/(auth/logout|users/me|appeals|notifications(/.*)?)");
    private static final Pattern RESTRICTED_POST = Pattern.compile(
            "/api/v1/(buddies/requests/\\d+/(deny|cancel)|blocks/[^/]+|adventures/\\d+/leave"
                    + "|adventures/participations/\\d+/deny|adventures/items/\\d+/(unlock|unclaim))");

    private final ProblemWriter problems;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser user && !allowed(user.status(), request)) {
            boolean banned = user.status() != AccountStatus.RESTRICTED;
            problems.write(response, HttpStatus.FORBIDDEN, banned ? "ACCOUNT_BANNED" : "ACCOUNT_RESTRICTED",
                    banned ? "Your account is banned. You can still submit an appeal."
                            : "Your account is restricted to read-only access. You can submit an appeal.");
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean allowed(AccountStatus status, HttpServletRequest request) {
        if (status == AccountStatus.ACTIVE) {
            return true;
        }
        String path = request.getServletPath();
        String method = request.getMethod();
        boolean read = HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method);
        if (ALWAYS.matcher(path).matches()) {
            return read || !HttpMethod.PUT.matches(method);
        }
        if (status == AccountStatus.RESTRICTED) {
            boolean staffPath = path.startsWith("/api/v1/admin") || path.startsWith("/api/v1/moderation");
            return !staffPath && (read || HttpMethod.DELETE.matches(method)
                    || (HttpMethod.POST.matches(method) && RESTRICTED_POST.matcher(path).matches()));
        }
        return false;
    }
}
