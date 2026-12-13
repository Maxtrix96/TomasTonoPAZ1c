package sk.upjs.ics.users;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.UnauthorizedException;

/**
 * Biznis logika pre pracu s pouzivatelmi (registracia, walk-in zakaznici, BCrypt prihlasenie).
 */
public interface UserService {

    /**
     * Zaregistruje noveho pouzivatela s emailom a heslom (heslo sa zahashuje cez BCrypt).
     */
    User register(User userWithoutPasswordHash, String rawPassword) throws BadRequestException, NotFoundException;

    /**
     * Vytvori walk-in zakaznika na pobocke bez hesla (email a telefon su volitelne, role = CUSTOMER).
     */
    User createWalkInCustomer(
            String firstName,
            String lastName,
            String email,
            String phone,
            String street,
            String postalCode,
            String houseNumber,
            String city,
            Long countryId
    ) throws BadRequestException, NotFoundException;

    /**
     * Skratena verzia pre walk-in zakaznika bez emailu.
     */
    default User createWalkInCustomer(
            String firstName,
            String lastName,
            String phone,
            String street,
            String postalCode,
            String houseNumber,
            String city,
            Long countryId
    ) throws BadRequestException, NotFoundException {
        return createWalkInCustomer(firstName, lastName, null, phone, street, postalCode, houseNumber, city, countryId);
    }

    /**
     * Overi email a heslo proti BCrypt hashu v DB. Vyhodi UnauthorizedException pri chybe alebo neaktivnom ucte.
     */
    User authenticate(String email, String rawPassword) throws UnauthorizedException;

    /**
     * Zmeni heslo pouzivatela po overeni stareho hesla.
     */
    User changePassword(Long userId, String oldRawPassword, String newRawPassword)
            throws BadRequestException, NotFoundException, UnauthorizedException;
}
