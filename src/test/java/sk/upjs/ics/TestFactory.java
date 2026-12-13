package sk.upjs.ics;

import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import org.postgresql.ds.PGSimpleDataSource;

public enum TestFactory {
    INSTANCE;

    public static String uniqueSuffix() {
        return Long.toHexString(System.nanoTime());
    }

    private final Object lock = new Object();
    private PostgreSQLContainer postgres;
    private JdbcOperations jdbcOperations;

    public PostgreSQLContainer getPostgres() {
        if (this.postgres == null) {
            synchronized (this.lock) {
                if (this.postgres == null) {
                    var container = new PostgreSQLContainer("postgres:17")
                            .withDatabaseName("shic")
                            .withUsername("shic")
                            .withPassword("shic")
                            .withCopyFileToContainer(
                                    MountableFile.forHostPath("./init.sql"),
                                    "/docker-entrypoint-initdb.d/init.sql"
                            );
                    container.start();
                    this.postgres = container;
                }
            }
        }
        return this.postgres;
    }

    public JdbcOperations getJdbcOperations() {
        if (this.jdbcOperations == null) {
            synchronized (this.lock) {
                if (this.jdbcOperations == null) {
                    var container = getPostgres();
                    var dataSource = new PGSimpleDataSource();
                    dataSource.setUrl(container.getJdbcUrl());
                    dataSource.setUser(container.getUsername());
                    dataSource.setPassword(container.getPassword());
                    this.jdbcOperations = new JdbcTemplate(dataSource);
                }
            }
        }
        return this.jdbcOperations;
    }
}
