//package sk.upjs.ics;
//
//import com.mysql.cj.jdbc.MysqlDataSource;
//import org.springframework.jdbc.core.JdbcOperations;
//import org.springframework.jdbc.core.JdbcTemplate;
//import sk.upjs.ics.attendances.AttendanceDao;
//import sk.upjs.ics.attendances.MemoryAttendanceDao;
//import sk.upjs.ics.attendances.MysqlAttendanceDao;
//import sk.upjs.ics.subjects.MemorySubjectDao;
//import sk.upjs.ics.subjects.MysqlSubjectDao;
//import sk.upjs.ics.subjects.SubjectDao;
//import sk.upjs.ics.users.MemoryUserDao;
//import sk.upjs.ics.users.MysqlUserDao;
//import sk.upjs.ics.users.UserDao;
//
//public enum Factory {
//    INSTANCE;
//
//    private UserDao userDao;
//
//    private SubjectDao subjectDao;
//
//    private AttendanceDao attendanceDao;
//
//    private JdbcOperations jdbcOperations;
//
//    public JdbcOperations getJdbcOperations() {
//        if (this.jdbcOperations != null) {
//            return this.jdbcOperations;
//        }
//
//        var dataSource = new MysqlDataSource();
//        dataSource.setUrl(System.getProperty("DB_URL", "jdbc:mysql://localhost:3307/attender"));
//        dataSource.setUser(System.getProperty("DB_USER", "attender"));
//        dataSource.setPassword(System.getProperty("DB_PASSWORD", "attender"));
//
//        this.jdbcOperations = new JdbcTemplate(dataSource);
//        return this.jdbcOperations;
//    }
//
//    public UserDao getUserDao() {
//        if (userDao == null) {
//            var isInMemory = System.getProperty("IN_MEMORY", "false");
//
//            if (isInMemory.equals("true")) {
//                userDao = new MemoryUserDao();
//            } else {
//                userDao = new MysqlUserDao(getJdbcOperations());
//            }
//        }
//
//        return userDao;
//    }
//
//    public SubjectDao getSubjectDao() {
//        if (subjectDao == null) {
//            var isInMemory = System.getProperty("IN_MEMORY", "false");
//
//            if (isInMemory.equals("true")) {
//                subjectDao = new MemorySubjectDao();
//            } else {
//                subjectDao = new MysqlSubjectDao(getJdbcOperations());
//            }
//        }
//
//        return subjectDao;
//    }
//
//    public AttendanceDao getAttendanceDao() {
//        if (attendanceDao == null) {
//            var isInMemory = System.getProperty("IN_MEMORY", "false");
//
//            if (isInMemory.equals("true")) {
//                attendanceDao = new MemoryAttendanceDao();
//            } else {
//                attendanceDao = new MysqlAttendanceDao(getJdbcOperations());
//            }
//        }
//
//        return attendanceDao;
//    }
//}
