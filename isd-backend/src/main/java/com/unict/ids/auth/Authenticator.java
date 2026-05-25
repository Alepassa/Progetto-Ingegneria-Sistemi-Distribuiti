package com.unict.ids.auth;

import com.unict.ids.rbac.*;
import java.util.ArrayList;
import java.util.List;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.lambdaworks.crypto.SCryptUtil;
import com.unict.ids.domain.UserEntity;
import com.unict.ids.domain.UserRepository;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class Authenticator {
    // chiave che usiamo per firmare il token JWT
    private static final String SECRET = JwtConfig.SECRET;
    private static final long DURATA_TOKEN_MS = 3600_000L; // 1 ora
    private final UserRepository userRepository;

    public Authenticator(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public boolean register(String username, String password, String role) {
        if (userRepository.findByUsername(username).isPresent()) return false;
        String hash = SCryptUtil.scrypt(password, 16384, 8, 1); 
        userRepository.save(new UserEntity(username, hash, role));
        return true;
    }

    public String login(String username, String password) {
        UserEntity entity = userRepository.findByUsername(username).orElse(null);
        if (entity == null) return null;
        if (!SCryptUtil.check(password, entity.getPasswordHash())) return null;
    
        Role role = buildRole(entity.getRole()); // ruolo con i permessi associati
        User user = new User(username, List.of(role), entity.getPasswordHash()); // costruisco l'oggetto User con il ruolo e i permessi associati
        Session session = new Session(user, user.roles());  // creo la sessione con tutti i ruoli attivi (in questo caso è solo uno)
        Registry.saveSession(username, session);   // in memoria salvo la sessione 
    
        return JWT.create()
                .withSubject(username)
                .withClaim("role", role.name())
                .withExpiresAt(new Date(System.currentTimeMillis() + DURATA_TOKEN_MS))
                .sign(Algorithm.HMAC256(SECRET));
    }
    
    // Dato il nome del ruolo letto dal DB, costruisce l'oggetto Role con i permessi associati
    private Role buildRole(String roleName) {
        List<Permission> permissions = new ArrayList<>();
        permissions.add(new Permission("READ", "products"));
    
        if (roleName.equals("REVIEWER") || roleName.equals("ADMIN")) {
            permissions.add(new Permission("WRITE_REVIEW", "reviews"));
        }
        if (roleName.equals("ADMIN")) {
            permissions.add(new Permission("WRITE_PRODUCT", "products"));
        }
        return new Role(roleName, permissions);
    }
}

