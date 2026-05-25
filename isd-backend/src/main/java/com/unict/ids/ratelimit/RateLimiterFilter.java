package com.unict.ids.ratelimit;

import com.google.common.util.concurrent.RateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

@Component
public class RateLimiterFilter extends OncePerRequestFilter {

    // 1 richieste al secondo per gli endpoint di autenticazione
    private final RateLimiter rateLimiter = RateLimiter.create(1.0);

    @Override
    protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException, IOException {

        String path = request.getRequestURI();

        // Il filtro si applica solo agli endpoint pubblici di autenticazione
        if (!path.equals("/api/login") && !path.equals("/api/register")) {
            chain.doFilter(request, response);
            return;
        }

        // Tenta di acquisire un permesso entro 2 microsecondi.
        // Se non vi riesce, la richiesta viene espulsa con HTTP 429.
        if (!rateLimiter.tryAcquire(2, TimeUnit.MICROSECONDS)) {
            response.reset();
            response.setStatus(429);
            response.setHeader("Retry-After", "3");
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(
                "{\"error\":\"Troppi tentativi, riprova tra qualche secondo\"}");
            response.getWriter().flush();
            return;
        }

        // Permesso acquisito → la richiesta prosegue lungo il protection proxy e i controller
        chain.doFilter(request, response);
    }
}