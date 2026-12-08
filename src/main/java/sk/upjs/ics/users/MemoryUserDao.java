package sk.upjs.ics.users;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public class MemoryUserDao implements UserDao {

    private final Map<Long, User> users = new LinkedHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    @Override
    public User create(User user) throws BadRequestException {
        validateForCreate(user);
        boolean emailExists = users.values().stream()
                .anyMatch(u -> u.email().equalsIgnoreCase(user.email()));
        if (emailExists) {
            throw new BadRequestException("User with email " + user.email() + " already exists");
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
        boolean emailTaken = users.values().stream()
                .anyMatch(u -> !u.id().equals(user.id()) && u.email().equalsIgnoreCase(user.email()));
        if (emailTaken) {
            throw new BadRequestException("User with email " + user.email() + " already exists");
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
                .filter(u -> u.email().equalsIgnoreCase(email))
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
        if (isBlank(user.passwordHash())
                || isBlank(user.firstName())
                || isBlank(user.lastName())
                || user.role() == null
                || isBlank(user.email())
                || isBlank(user.street())
                || isBlank(user.postalCode())
                || isBlank(user.houseNumber())
                || isBlank(user.city())
                || isBlank(user.country())) {
            throw new BadRequestException("User is missing required fields");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
