package com.amalitech.hub;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;

/**
 * A fake data source whose connection fails every prepareStatement call and records whether it
 * was closed. Built with dynamic proxies: Connection and DataSource have dozens of methods and
 * these tests need three.
 */
final class StatementFailingConnection implements InvocationHandler {

    private final SQLException statementFailure;
    private final SQLException closeFailure;
    private boolean closed;

    private StatementFailingConnection(SQLException statementFailure, SQLException closeFailure) {
        this.statementFailure = statementFailure;
        this.closeFailure = closeFailure;
    }

    static StatementFailingConnection closingNormally(SQLException statementFailure) {
        return new StatementFailingConnection(statementFailure, null);
    }

    static StatementFailingConnection failingToClose(
            SQLException statementFailure, SQLException closeFailure) {
        return new StatementFailingConnection(statementFailure, closeFailure);
    }

    DataSource dataSource() {
        return proxy(DataSource.class);
    }

    boolean wasClosed() {
        return closed;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws SQLException {
        return switch (method.getName()) {
            case "getConnection" -> proxy(Connection.class);
            case "prepareStatement" -> throw statementFailure;
            case "close" -> recordClose();
            default -> throw new UnsupportedOperationException(method.getName());
        };
    }

    private Object recordClose() throws SQLException {
        closed = true;
        if (closeFailure != null) {
            throw closeFailure;
        }
        return null;
    }

    private <T> T proxy(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(
                StatementFailingConnection.class.getClassLoader(), new Class<?>[] {type}, this));
    }
}
