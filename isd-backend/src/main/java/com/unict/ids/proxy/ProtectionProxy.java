package com.unict.ids.proxy;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.unict.ids.auth.JwtConfig;
import com.unict.ids.rbac.Permission;
import com.unict.ids.rbac.Registry;
import com.unict.ids.rbac.Session;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class ProtectionProxy extends OncePerRequestFilter {

    // Il segreto per la verifica dei token JWT 
    private static final String SECRET = JwtConfig.SECRET;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {

        String path = request.getRequestURI();
        String method = request.getMethod();

        // 1. Endpoint pubblici (login, register) e risorse non-API → lascia passare
        if (path.equals("/api/login") || path.equals("/api/register") || !path.startsWith("/api/")) {
            chain.doFilter(request, response);
            return;
        }

        // 2. Le GET sotto /api/ richiedono un token VALIDO ma nessun permesso particolare
        // Recupero del token dall'header Authorization
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            response.sendError(401, "Token mancante");
            return;
        }
        String token = header.substring(7);
        // Verifica la firma e la scadenza del token
        DecodedJWT jwt;
        try {
            jwt = JWT.require(Algorithm.HMAC256(SECRET)).build().verify(token);
        } catch (Exception e) {
            response.sendError(401, "Token non valido o scaduto");
            return;
        }

        // dal token ottengo lo username e verifico che la sessione sia attiva
        // perchè un token valido potrebbe essere stato emesso prima di un logout o di una revoca dei permessi
        String username = jwt.getSubject();
        Session session = Registry.getSession(username);
        if (session == null) {
            response.sendError(401, "Sessione non attiva, effettua login");
            return;
        }

        // Propaga l'identità verificata al controller
        request.setAttribute("authenticated_username", username);

        // '/api/stats' è accessibile solo agli admin 
        if (path.equals("/api/stats") && !hasPermission(session, "WRITE_PRODUCT", "products")) {
            response.sendError(403, "Accesso riservato agli admin");
            return;
        }

        if (method.equals("GET")) {
            chain.doFilter(request, response);
            return;
        }

        // 3 : POST su /api/products/{id}/reviews richiede WRITE_REVIEW
        if (method.equals("POST") && path.matches("/api/products/\\d+/reviews")) {
            if (!hasPermission(session, "WRITE_REVIEW", "reviews")) {
                response.sendError(403, "Permesso negato: WRITE_REVIEW richiesto");
                return;
            }
        }

        // 4 : PATCH o DELETE su qualsiasi /api/products/... → richiede WRITE_PRODUCT (ADMIN)
        if (method.equals("PATCH") || method.equals("DELETE")) {
            if (!hasPermission(session, "WRITE_PRODUCT", "products")) {
                response.sendError(403, "Permesso negato: WRITE_PRODUCT richiesto");
                return;
            }
        }

        // 5 :  Tutti i controlli superati → procedi al Facade
        chain.doFilter(request, response);
    }

    private boolean hasPermission(Session s, String action, String resource) {
        Permission required = new Permission(action, resource);  // es. WRITE_PRODUCT su products
        return s.getActiveRoles().stream().anyMatch(r -> r.hasPermission(required)); // se uno dei ruoli attivi ha il permesso richiesto, allora ok
    }
}