package sk.upjs.ics.users;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory implementacia UserDao pre rychle testy bez databazy.
 */
public class MemoryUserDao implements UserDao {

    private static final List<String> EU_COUNTRIES = List.of(
            "Austria", "Belgium", "Bulgaria", "Croatia", "Cyprus", "Czechia",
            "Denmark", "Estonia", "Finland", "France", "Germany", "Greece",
            "Hungary", "Ireland", "Italy", "Latvia", "Lithuania", "Luxembourg",
            "Malta", "Netherlands", "Poland", "Portugal", "Romania", "Slovakia",
            "Slovenia", "Spain", "Sweden"
    );

    private final Map<Long, User> users = new LinkedHashMap<>();
    // samostatne ulozisko hashov hesiel mimo entity User (9. prednaska, slajd 25)
    private final Map<Long, String> passwordHashes = new LinkedHashMap<>();
    private final Map<Long, String> countries = new LinkedHashMap<>();
    // AtomicLong je thread-safe pocitadlo na generovanie ID v pamati (namiesto DB auto-incrementu)
    private final AtomicLong nextId = new AtomicLong(1);
    private final AtomicLong nextCountryId = new AtomicLong(1);

    public MemoryUserDao() {
        // rovnake zakladne krajiny EU ako v init.sql
        for (String name : EU_COUNTRIES) {
            countries.put(nextCountryId.getAndIncrement(), name);
        }
    }

    @Override
    public User create(User user) throws BadRequestException {
        validateForCreate(user);
        if (!countries.containsKey(user.country())) {
            throw new BadRequestException("Country with id " + user.country() + " does not exist");
        }
        if (user.email() != null) {
            boolean emailExists = users.values().stream()
                    .anyMatch(u -> u.email() != null && u.email().equalsIgnoreCase(user.email()));
            if (emailExists) {
                throw new BadRequestException("User with email " + user.email() + " already exists");
            }
        }
        long id = nextId.getAndIncrement();
        var created = user.withId(id);
        users.put(id, created);
        return created;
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
        var existing = findById(user.id());
        if (!existing.active()) {
            throw new BadRequestException("Cannot update inactive user");
        }
        validateRequiredFields(user);
        if (!countries.containsKey(user.country())) {
            throw new BadRequestException("Country with id " + user.country() + " does not exist");
        }
        if (user.email() != null) {
            boolean emailTaken = users.values().stream()
                    .anyMatch(u -> !u.id().equals(user.id())
                            && u.email() != null
                            && u.email().equalsIgnoreCase(user.email()));
            if (emailTaken) {
                throw new BadRequestException("User with email " + user.email() + " already exists");
            }
        }
        users.put(user.id(), user);
        return user;
    }

    @Override
    public User findById(Long id) throws NotFoundException {
        if (id == null || !users.containsKey(id)) {
            throw new NotFoundException("User with id " + id + " not found");
        }
        return users.get(id);
    }

    @Override
    public List<User> findByLastName(String lastName) {
        if (lastName == null) {
            return List.of();
        }
        return users.values().stream()
                .filter(u -> u.lastName().equalsIgnoreCase(lastName))
                .toList();
    }

    @Override
    public List<User> findByFullName(String firstName, String lastName) {
        if (firstName == null || lastName == null) {
            return List.of();
        }
        return users.values().stream()
                .filter(u -> u.firstName().equalsIgnoreCase(firstName)
                        && u.lastName().equalsIgnoreCase(lastName))
                .toList();
    }

    @Override
    public List<User> findByRole(User.Role role) {
        if (role == null) {
            return List.of();
        }
        return users.values().stream()
                .filter(u -> u.role() == role)
                .toList();
    }

    @Override
    public User findByEmail(String email) throws NotFoundException {
        if (email == null) {
            throw new NotFoundException("User with email null not found");
        }
        return users.values().stream()
                .filter(u -> u.email() != null && u.email().equalsIgnoreCase(email))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("User with email " + email + " not found"));
    }

    @Override
    public List<User> findAll() {
        return Collections.unmodifiableList(users.values().stream().toList());
    }

    @Override
    public void deactivate(Long id) {
        if (id == null) {
            return;
        }
        var existing = users.get(id);
        if (existing != null) {
            users.put(id, existing.withActive(false));
        }
    }

    @Override
    public User reactivate(Long id) throws NotFoundException {
        var existing = findById(id);
        var reactivated = existing.withActive(true);
        users.put(id, reactivated);
        return reactivated;
    }

    @Override
    public String findPasswordHashById(Long id) throws NotFoundException {
        findById(id);
        return passwordHashes.get(id);
    }

    @Override
    public void updatePasswordHash(Long id, String passwordHash) throws BadRequestException, NotFoundException {
        var existing = findById(id);
        if (!existing.active()) {
            throw new BadRequestException("Cannot update password for inactive user");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            passwordHashes.remove(id);
        } else {
            passwordHashes.put(id, passwordHash);
        }
    }

    @Override
    public Map<Long, String> findAllCountries() {
        var sorted = new LinkedHashMap<Long, String>();
        countries.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return Collections.unmodifiableMap(sorted);
    }

    @Override
    public Long createCountry(String name) throws BadRequestException {
        if (isBlank(name)) {
            throw new BadRequestException("Country name cannot be empty");
        }
        String trimmed = name.trim();
        boolean exists = countries.values().stream()
                .anyMatch(existing -> existing.equalsIgnoreCase(trimmed));
        if (exists) {
            throw new BadRequestException("Country '" + trimmed + "' already exists");
        }
        long id = nextCountryId.getAndIncrement();
        countries.put(id, trimmed);
        return id;
    }

    static void validateForCreate(User user) throws BadRequestException {
        if (user == null) {
            throw new BadRequestException("User cannot be null");
        }
        if (user.id() != null && !user.id().equals(0L)) {
            throw new BadRequestException("Created user cannot have id");
        }
        validateRequiredFields(user);
    }

    static void validateRequiredFields(User user) throws BadRequestException {
        // email a phone su nepovinne (walk-in zakaznici na pobocke)
        if (isBlank(user.firstName())
                || isBlank(user.lastName())
                || user.role() == null
                || isBlank(user.street())
                || isBlank(user.postalCode())
                || isBlank(user.houseNumber())
                || isBlank(user.city())
                || user.country() == null) {
            throw new BadRequestException("User is missing required fields");
        }
        if (user.email() != null && user.email().isBlank()) {
            throw new BadRequestException("Email cannot be blank (use null for walk-in customer)");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
