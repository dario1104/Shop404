package com.shop404.catalog.config;

import javax.naming.InitialContext;
import javax.naming.NamingException;

public final class AppConfig {
    private AppConfig() { }
    public static String getAdminUsername() { return lookup("java:comp/env/adminUsername"); }
    public static String getAdminPassword() { return lookup("java:comp/env/adminPassword"); }
    private static String lookup(String name) {
        try {
            Object value = new InitialContext().lookup(name);
            if (value == null || value.toString().isBlank() || value.toString().startsWith("INSERIRE_LOCALE"))
                throw new IllegalStateException("Configurazione amministratore mancante: " + name);
            return value.toString();
        } catch (NamingException e) { throw new IllegalStateException("Configurazione JNDI non disponibile: " + name, e); }
    }
}
