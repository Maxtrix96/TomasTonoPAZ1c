package sk.upjs.ics.users;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.sql.Types;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PostgreSQL implementacia UserDao pomocou Spring JdbcOperations.
 */
public class PostgresUserDao implements UserDao {

    private static final String BASE_SELECT = """
            SELECT id, first_name, last_name, role, active,
                   email, phone, street, postal_code, house_number, city, country
            FROM users
            """;

    private final JdbcOperations jdbcOperations;
    private final RowMapper<User> rowMapper = (rs, rowNum) -> User.fromResultSet(rs, "");

    public PostgresUserDao(JdbcOperations jdbcOperations) {
        this.jdbcOperations = jdbcOperations;
    }

    @Override
    public User create(User user) throws BadRequestException, NotFoundException {
        MemoryUserDao.validateForCreate(user);
        ensureEmailUniqueIgnoreCase(user.email(), null);

        // ?::enum_role pretypuje String z Javy na PostgreSQL ENUM typ enum_role
        // password_hash ostava NULL a nastavuje sa len cez updatePasswordHash() (9. prednaska, slajd 25)
        var query = """
                INSERT INTO users
                    (first_name, last_name, role, active,
                     email, phone, street, postal_code, house_number, city, country)
                VALUES (?, ?, ?::enum_role, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        var keyHolder = new GeneratedKeyHolder();
        try {
            jdbcOperations.update(conn -> {
                var ps = conn.prepareStatement(query, new String[]{"id"});
                ps.setString(1, user.firstName());
                ps.setString(2, user.lastName());
                ps.setString(3, user.role().name());
                ps.setBoolean(4, user.active());
                setNullableString(ps, 5, user.email());
                setNullableString(ps, 6, user.phone());
                ps.setString(7, user.street());
                ps.setString(8, user.postalCode());
                ps.setString(9, user.houseNumber());
                ps.setString(10, user.city());
                ps.setLong(11, user.country());
                return ps;
            }, keyHolder);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot create user: " + e.getMostSpecificCause().getMessage());
        }

        long newId = keyHolder.getKey().longValue();
        return findById(newId);
    }

    @Override
    public User update(User user) throws BadRequestException, NotFoundException {
        if (user == null) {
            throw new BadRequestException("Updated user cannot be null");
        }
        if (user.id() == null || user.id().equals(0L)) {
            throw new BadRequestException("Updated user must have an id");
        }
        if (!user.active()) {
            throw new BadRequestException("Cannot update inactive user");
        }
        if (!findById(user.id()).active()) {
            throw new BadRequestException("Cannot update inactive user");
        }
        MemoryUserDao.validateRequiredFields(user);
        ensureEmailUniqueIgnoreCase(user.email(), user.id());

        // update nesiaha na password_hash, takze uprava profilu ho nemoze omylom prepisat
        var query = """
                UPDATE users
                SET first_name = ?, last_name = ?, role = ?::enum_role, active = ?,
                    email = ?, phone = ?, street = ?, postal_code = ?, house_number = ?,
                    city = ?, country = ?
                WHERE id = ?
                """;
        try {
            jdbcOperations.update(
                    query,
                    user.firstName(),
                    user.lastName(),
                    user.role().name(),
                    user.active(),
                    user.email(),
                    user.phone(),
                    user.street(),
                    user.postalCode(),
                    user.houseNumber(),
                    user.city(),
                    user.country(),
                    user.id()
            );
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot update user: " + e.getMostSpecificCause().getMessage());
        }

        return findById(user.id());
    }

    @Override
    public User findById(Long id) throws NotFoundException {
        if (id == null) {
            throw new NotFoundException("User with id null not found");
        }
        var query = BASE_SELECT + " WHERE id = ?";
        try {
            return jdbcOperations.queryForObject(query, rowMapper, id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("User with id %d not found".formatted(id));
        }
    }

    @Override
    public List<User> findByLastName(String lastName) {
        if (lastName == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE LOWER(last_name) = LOWER(?) ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, lastName));
    }

    @Override
    public List<User> findByFullName(String firstName, String lastName) {
        if (firstName == null || lastName == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE LOWER(first_name) = LOWER(?) AND LOWER(last_name) = LOWER(?) ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, firstName, lastName));
    }

    @Override
    public List<User> findByRole(User.Role role) {
        if (role == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE role = ?::enum_role ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, role.name()));
    }

    @Override
    public User findByEmail(String email) throws NotFoundException {
        if (email == null) {
            throw new NotFoundException("User with email null not found");
        }
        var query = BASE_SELECT + " WHERE email IS NOT NULL AND LOWER(email) = LOWER(?)";
        try {
            return jdbcOperations.queryForObject(query, rowMapper, email);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("User with email %s not found".formatted(email));
        }
    }

    @Override
    public List<User> findAll() {
        return Collections.unmodifiableList(jdbcOperations.query(BASE_SELECT + " ORDER BY id", rowMapper));
    }

    @Override
    public void deactivate(Long id) {
        if (id == null) {
            return;
        }
        jdbcOperations.update("UPDATE users SET active = FALSE WHERE id = ?", id);
    }

    @Override
    public User reactivate(Long id) throws NotFoundException {
        if (id == null) {
            throw new NotFoundException("User with id null not found");
        }
        jdbcOperations.update("UPDATE users SET active = TRUE WHERE id = ?", id);
        return findById(id);
    }

    @Override
    public String findPasswordHashById(Long id) throws NotFoundException {
        if (id == null) {
            throw new NotFoundException("User with id null not found");
        }
        try {
            return jdbcOperations.queryForObject(
                    "SELECT password_hash FROM users WHERE id = ?",
                    String.class,
                    id
            );
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("User with id %d not found".formatted(id));
        }
    }

    @Override
    public void updatePasswordHash(Long id, String passwordHash) throws BadRequestException, NotFoundException {
        var existing = findById(id);
        if (!existing.active()) {
            throw new BadRequestException("Cannot update password for inactive user");
        }
        String stored = (passwordHash == null || passwordHash.isBlank()) ? null : passwordHash;
        jdbcOperations.update("UPDATE users SET password_hash = ? WHERE id = ?", stored, id);
    }

    @Override
    public Map<Long, String> findAllCountries() {
        var query = "SELECT id, name FROM countries ORDER BY name";
        Map<Long, String> result = new LinkedHashMap<>();
        jdbcOperations.query(query, rs -> {
            result.put(rs.getLong("id"), rs.getString("name"));
        });
        return Collections.unmodifiableMap(result);
    }

    @Override
    public Long createCountry(String name) throws BadRequestException {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Country name cannot be empty");
        }
        String trimmed = name.trim();
        Integer existingCount = jdbcOperations.queryForObject(
                "SELECT COUNT(*) FROM countries WHERE LOWER(name) = LOWER(?)",
                Integer.class,
                trimmed
        );
        if (existingCount != null && existingCount > 0) {
            throw new BadRequestException("Country '" + trimmed + "' already exists");
        }
        var query = "INSERT INTO countries (name) VALUES (?)";
        var keyHolder = new GeneratedKeyHolder();
        try {
            jdbcOperations.update(conn -> {
                var ps = conn.prepareStatement(query, new String[]{"id"});
                ps.setString(1, trimmed);
                return ps;
            }, keyHolder);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot create country: " + e.getMostSpecificCause().getMessage());
        }
        return keyHolder.getKey().longValue();
    }

    private void ensureEmailUniqueIgnoreCase(String email, Long excludeUserId) throws BadRequestException {
        if (email == null) {
            return;
        }
        Integer count = excludeUserId == null
                ? jdbcOperations.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email IS NOT NULL AND LOWER(email) = LOWER(?)",
                Integer.class, email)
                : jdbcOperations.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email IS NOT NULL AND LOWER(email) = LOWER(?) AND id <> ?",
                Integer.class, email, excludeUserId);
        if (count != null && count > 0) {
            throw new BadRequestException("User with email " + email + " already exists");
        }
    }

    private static void setNullableString(java.sql.PreparedStatement ps, int index, String value)
            throws java.sql.SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }
}
