package com.unict.ids.rbac;

import java.util.List;

// La sessione rappresenta l'utente autenticato e i ruoli attivi in quel momento
public class Session {
    private final User user;
    private final List<Role> activeRoles;

    public Session(User user, List<Role> activeRoles) {
        this.user = user;
        this.activeRoles = activeRoles;
    }

    public User getUser() { return user; }
    public List<Role> getActiveRoles() { return activeRoles; }
}