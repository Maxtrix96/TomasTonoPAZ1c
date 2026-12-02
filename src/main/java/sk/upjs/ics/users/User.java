package sk.upjs.ics.users;


import lombok.With;

@With
public record User(
        Long id,
        String passwordHash,   // TODO(Doriesit hesla)
        String firstName,
        String lastName,
        Role role,
        boolean active,
        String email,
        String phone,
        String street, // TEXT NOT NULL
        String postalCode, // TEXT NOT NULL
        String houseNumber, // TEXT NOT NULL
        String city, // TEXT NOT NULL
        Integer country // INTEGER NOT NULL - ciselnik
) {

    public User(Long id, String passwordHash, String firstName, String lastName, Role role, boolean active, String email, String phone, String street, String postalCode, String houseNumber, String city, Integer country) {
        this.id = id;
        this.passwordHash = passwordHash;
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
        this.active = active;
        this.email = email;
        this.phone = phone;
        this.street = street;
        this.postalCode = postalCode;
        this.houseNumber = houseNumber;
        this.city = city;
        this.country = country;
    }

    public enum Role {
        CUSTOMER_SERVICE_AGENT,
        TECHNICIAN,
        ADMIN,
        CUSTOMER
    }


}

