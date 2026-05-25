package com.unict.ids.rbac;

import java.util.List;

public record User(String username, List<Role> roles, String passwordHash) {}