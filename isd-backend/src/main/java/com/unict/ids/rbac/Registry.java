package com.unict.ids.rbac;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Registry {

    // permette di salvare le sessioni attive 
    private static final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public static void saveSession(String username, Session s) {
        sessions.put(username, s);
    }

    // recupero la session in tempo O(1) dato l'username per avere accesso ai ruoli attivi e quindi ai permessi associati
    public static Session getSession(String username) {
        return sessions.get(username);
    }
}