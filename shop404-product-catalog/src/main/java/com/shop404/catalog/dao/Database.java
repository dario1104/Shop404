package com.shop404.catalog.dao;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/** Accesso al datasource JNDI configurato dal container Tomcat. */
public final class Database {
    private static final String JNDI_NAME = "java:comp/env/jdbc/shop404Catalog";

    private Database() { }

    public static DataSource getDataSource() throws NamingException {
        return (DataSource) new InitialContext().lookup(JNDI_NAME);
    }

    public static Connection getConnection() throws SQLException {
        try { return getDataSource().getConnection(); }
        catch (NamingException e) { throw new SQLException("Datasource JNDI non disponibile: " + JNDI_NAME, e); }
    }
}
