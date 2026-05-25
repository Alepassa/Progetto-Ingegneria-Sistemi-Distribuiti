package com.unict.ids.rbac;

import java.util.List;

public class Role {

    private final String name;
    private final List<Permission> permissions;

    public Role(String name, List<Permission> permissions) {
        this.name = name;
        this.permissions = permissions;
    }

    public String name() { return name; }

    public boolean hasPermission(Permission requested) {
        return permissions.stream().anyMatch(p -> p.equals(requested));
    }
}