package com.amalitech.hub;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * A fake connection source whose every query returns no rows, which a real INSERT … RETURNING
 * never does. Built with dynamic proxies: the JDBC interfaces have dozens of methods and these
 * tests need a handful.
 */
final class NoRowsReturned implements InvocationHandler {

    static ConnectionSource connections() {
        NoRowsReturned handler = new NoRowsReturned();
        return () -> handler.proxy(Connection.class);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "prepareStatement" -> proxy(PreparedStatement.class);
            case "executeQuery" -> proxy(ResultSet.class);
            case "next" -> false;
            case "setInt", "setString", "setObject", "close" -> null;
            default -> throw new UnsupportedOperationException(method.getName());
        };
    }

    private <T> T proxy(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(
                NoRowsReturned.class.getClassLoader(), new Class<?>[] {type}, this));
    }
}
