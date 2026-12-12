package sk.upjs.ics.users;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.List;
import java.util.Map;

/**
 * DAO rozhranie pre pracu s pouzivatelmi a ciselnikom countries.
 */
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

    /**
     * Vrati BCrypt hash hesla pre daneho pouzivatela (alebo null pre walk-in zakaznika).
     * Oddelene od entity User podla 9. prednasky (slajd 25), aby hash nelietal v GUI/kontroleroch.
     */
    String findPasswordHashById(Long id) throws NotFoundException;

    /**
     * Ulozi alebo zmeni BCrypt hash hesla pre daneho aktivneho pouzivatela.
     */
    void updatePasswordHash(Long id, String passwordHash) throws BadRequestException, NotFoundException;

    /**
     * Vrati mapu vsetkych krajin (id -> nazov) z ciselnika countries zoradenu abecedne.
     */
    Map<Long, String> findAllCountries();

    /**
     * Prida novu krajinu do ciselnika countries a vrati jej nove id.
     */
    Long createCountry(String name) throws BadRequestException;
}
