package com.nexthorizon.config;

import oracle.ucp.jdbc.PoolDataSource;
import oracle.ucp.jdbc.PoolDataSourceFactory;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Thread-safe Oracle Universal Connection Pool (UCP) provider.
 * Uses ojdbc17 + ucp compatible with Java 25 and Oracle AI Database 26ai Free.
 * Always borrow and close connections per request via try-with-resources.
 */
public final class DatabaseConnectionPool {
    private static volatile PoolDataSource poolDataSource;

    private DatabaseConnectionPool() {
    }

    private static PoolDataSource getPool() throws SQLException {
        PoolDataSource local = poolDataSource;
        if (local == null) {
            synchronized (DatabaseConnectionPool.class) {
                local = poolDataSource;
                if (local == null) {
                    PoolDataSource pds = PoolDataSourceFactory.getPoolDataSource();
                    pds.setConnectionFactoryClassName(
                        AppConfig.get("db.factory", "NH_DB_FACTORY", "oracle.jdbc.pool.OracleDataSource")
                    );
                    pds.setURL(AppConfig.getRequired("db.url", "NH_DB_URL"));
                    pds.setUser(AppConfig.getRequired("db.username", "NH_DB_USER"));
                    pds.setPassword(AppConfig.getRequired("db.password", "NH_DB_PASSWORD"));
                    pds.setConnectionPoolName("NextHorizonOraclePool");
                    pds.setInitialPoolSize(AppConfig.getInt("db.pool.initialSize", "NH_DB_POOL_INIT", 2));
                    pds.setMinPoolSize(AppConfig.getInt("db.pool.minSize", "NH_DB_POOL_MIN", 2));
                    pds.setMaxPoolSize(AppConfig.getInt("db.pool.maxSize", "NH_DB_POOL_MAX", 15));
                    pds.setConnectionWaitTimeout(AppConfig.getInt("db.pool.connectionWaitTimeout", "NH_DB_WAIT_SEC", 10));
                    pds.setValidateConnectionOnBorrow(true);
                    pds.setSQLForValidateConnection("SELECT 1 FROM DUAL");
                    poolDataSource = pds;
                    local = pds;
                }
            }
        }
        return local;
    }

    public static Connection getConnection() throws SQLException {
        return getPool().getConnection();
    }
}
