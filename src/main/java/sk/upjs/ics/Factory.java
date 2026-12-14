package sk.upjs.ics;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.Getter;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import sk.upjs.ics.devices.DeviceDao;
import sk.upjs.ics.devices.MemoryDeviceDao;
import sk.upjs.ics.devices.PostgresDeviceDao;
import sk.upjs.ics.orders.DefaultOrderService;
import sk.upjs.ics.orders.MemoryOrderDao;
import sk.upjs.ics.orders.OrderDao;
import sk.upjs.ics.orders.OrderService;
import sk.upjs.ics.orders.PostgresOrderDao;
import sk.upjs.ics.parts.MemoryPartDao;
import sk.upjs.ics.parts.PartDao;
import sk.upjs.ics.parts.PostgresPartDao;
import sk.upjs.ics.users.DefaultUserService;
import sk.upjs.ics.users.MemoryUserDao;
import sk.upjs.ics.users.PostgresUserDao;
import sk.upjs.ics.users.UserDao;
import sk.upjs.ics.users.UserService;

import java.util.Objects;

public enum Factory {
    INSTANCE;

    public enum DaoType {
        IN_MEMORY,
        POSTGRES
    }

    @Getter
    private DaoType daoType = "true".equalsIgnoreCase(System.getProperty("IN_MEMORY", "false"))
            ? DaoType.IN_MEMORY
            : DaoType.POSTGRES;

    private HikariDataSource dataSource;
    private JdbcOperations jdbcOperations;

    private UserDao userDao;
    private DeviceDao deviceDao;
    private PartDao partDao;
    private OrderDao orderDao;

    private UserService userService;
    private OrderService orderService;

    public synchronized void setDaoType(DaoType daoType) {
        this.daoType = Objects.requireNonNull(daoType);
        resetDaos();
    }

    public synchronized void setJdbcOperations(JdbcOperations jdbcOperations) {
        this.jdbcOperations = jdbcOperations;
        resetDaos();
    }

    private void resetDaos() {
        this.userDao = null;
        this.deviceDao = null;
        this.partDao = null;
        this.orderDao = null;
        this.userService = null;
        this.orderService = null;
    }

    public synchronized JdbcOperations getJdbcOperations() {
        if (this.jdbcOperations != null) {
            return this.jdbcOperations;
        }

        var config = new HikariConfig();
        config.setJdbcUrl(System.getProperty("DB_URL", "jdbc:postgresql://localhost:5433/shic"));
        config.setUsername(System.getProperty("DB_USER", "shic"));
        config.setPassword(System.getProperty("DB_PASSWORD", "shic"));
        config.setMaximumPoolSize(10);
        // kratsi timeout (3s namiesto 30s), aby pri vypadku DB za behu aplikacia nezamrzla na pol minuty
        config.setConnectionTimeout(3000);
        config.setValidationTimeout(2000);
        config.setPoolName("ShicHikariPool");

        this.dataSource = new HikariDataSource(config);
        this.jdbcOperations = new JdbcTemplate(this.dataSource);
        return this.jdbcOperations;
    }

    public synchronized UserDao getUserDao() {
        if (userDao == null) {
            userDao = switch (daoType) {
                case IN_MEMORY -> new MemoryUserDao();
                case POSTGRES -> new PostgresUserDao(getJdbcOperations());
            };
        }
        return userDao;
    }

    public synchronized DeviceDao getDeviceDao() {
        if (deviceDao == null) {
            deviceDao = switch (daoType) {
                case IN_MEMORY -> new MemoryDeviceDao();
                case POSTGRES -> new PostgresDeviceDao(getJdbcOperations());
            };
        }
        return deviceDao;
    }

    public synchronized PartDao getPartDao() {
        if (partDao == null) {
            partDao = switch (daoType) {
                case IN_MEMORY -> new MemoryPartDao();
                case POSTGRES -> new PostgresPartDao(getJdbcOperations());
            };
        }
        return partDao;
    }

    public synchronized OrderDao getOrderDao() {
        if (orderDao == null) {
            orderDao = switch (daoType) {
                case IN_MEMORY -> new MemoryOrderDao();
                case POSTGRES -> new PostgresOrderDao(getJdbcOperations());
            };
        }
        return orderDao;
    }

    public synchronized UserService getUserService() {
        if (userService == null) {
            userService = new DefaultUserService(getUserDao());
        }
        return userService;
    }

    public synchronized OrderService getOrderService() {
        if (orderService == null) {
            orderService = new DefaultOrderService(
                    getOrderDao(),
                    getDeviceDao(),
                    getUserDao(),
                    getPartDao()
            );
        }
        return orderService;
    }

    public synchronized void closeDataSource() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            dataSource = null;
            jdbcOperations = null;
            resetDaos();
        }
    }
}
