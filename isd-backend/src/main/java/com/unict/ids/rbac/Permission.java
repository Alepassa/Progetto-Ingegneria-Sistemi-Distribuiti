package com.unict.ids.rbac;

// un permesso è un'azione su una risorsa
public record Permission(String action, String resource) {}