package sk.upjs.ics.users;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.List;

public interface UserDao {

    User create(User user) throws BadRequestException, NotFoundException;

    User update(User user) throws BadRequestException, NotFoundException;

    User findById(Long id) throws NotFoundException;

    List<User> findByLastName(String lastName);

    List<User> findByFullName(String firstName, String lastName);

    List<User> findByRole(User.Role role);

    User findByEmail(String email) throws NotFoundException;

    List<User> findAll();

    void deactivate(Long id);

    User reactivate(Long id) throws NotFoundException;
}
