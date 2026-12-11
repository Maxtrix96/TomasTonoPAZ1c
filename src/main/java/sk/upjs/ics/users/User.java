package sk.upjs.ics.users;

import lombok.With;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Pouzivatel systemu (zakaznik, technik, agent alebo admin).
 * country je id z ciselnikovej tabulky countries.
 * passwordHash, email a phone mozu byt null (napr. walk-in zakaznik vytvoreny na pobocke).
 */
@With
public record User(
        Long id,
        String passwordHash,
        String firstName,
        String lastName,
        Role role,
        boolean active,
        String email,
        String phone,
        String street,
        String postalCode,
        String houseNumber,
        String city,
        Long country
) {
    public User(Long id, String passwordHash, String firstName, String lastName, Role role,
                String email, String phone, String street, String postalCode,
                String houseNumber, String city, Long country) {
        this(id, passwordHash, firstName, lastName, role, true, email, phone,
                street, postalCode, houseNumber, city, country);
    }

    public enum Role {
        CUSTOMER_SERVICE_AGENT,
        TECHNICIAN,
        ADMIN,
        CUSTOMER
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    /**
     * Nacitanie pouzivatela z riadku ResultSetu.
     * Prefix sa pouziva pri JOIN dotazoch (inak staci "").
     */
    public static User fromResultSet(ResultSet rs, String prefix) throws SQLException {
        long id = rs.getLong(prefix + "id");
        if (rs.wasNull()) {
            return null;
        }
        return new User(
                id,
                rs.getString(prefix + "password_hash"),
                rs.getString(prefix + "first_name"),
                rs.getString(prefix + "last_name"),
                Role.valueOf(rs.getString(prefix + "role")),
                rs.getBoolean(prefix + "active"),
                rs.getString(prefix + "email"),
                rs.getString(prefix + "phone"),
                rs.getString(prefix + "street"),
                rs.getString(prefix + "postal_code"),
                rs.getString(prefix + "house_number"),
                rs.getString(prefix + "city"),
                rs.getLong(prefix + "country")
        );
    }
}
