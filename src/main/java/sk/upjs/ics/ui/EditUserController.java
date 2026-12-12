package sk.upjs.ics.ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.Factory;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.users.DefaultUserService;
import sk.upjs.ics.users.User;

import java.util.Map;
import java.util.Objects;

/**
 * Modale okno na upravu udajov pouzivatela (meno, priezvisko, email, telefon, adresa).
 * ADMIN moze upravovat kohokolvek, AGENT len zakaznikov.
 */
public class EditUserController {

    @FXML
    private Label roleInfoLabel;
    @FXML
    private Label emailLabel;
    @FXML
    private TextField firstNameField;
    @FXML
    private TextField lastNameField;
    @FXML
    private TextField emailField;
    @FXML
    private TextField phoneField;
    @FXML
    private TextField streetField;
    @FXML
    private TextField houseNumberField;
    @FXML
    private TextField cityField;
    @FXML
    private TextField postalCodeField;
    @FXML
    private ComboBox<Long> countryComboBox;
    @FXML
    private Label errorLabel;

    private Map<Long, String> countries = Map.of();
    private User targetUser;
    private boolean requiresEmail;
    private boolean saved;

    @FXML
    void initialize() {
        countries = Factory.INSTANCE.getUserDao().findAllCountries();
        countryComboBox.setItems(FXCollections.observableArrayList(countries.keySet()));
        countryComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Long id) {
                return id == null ? "" : countries.getOrDefault(id, "");
            }

            @Override
            public Long fromString(String string) {
                return null;
            }
        });
    }

    public boolean isSaved() {
        return saved;
    }

    public void setUser(User user) {
        this.targetUser = user;
        var context = SessionContext.INSTANCE;

        roleInfoLabel.setText(user.fullName() + " (" + context.translateRole(user.role()) + ")");
        // registrovany ucet s heslom potrebuje email na prihlasenie, walk-in ho ma volitelny
        // zistujeme priamo cez UserDao, pretoze entita User nedrzi passwordHash (9. prednaska)
        try {
            this.requiresEmail = Factory.INSTANCE.getUserDao().findPasswordHashById(user.id()) != null;
        } catch (NotFoundException e) {
            this.requiresEmail = user.role() != User.Role.CUSTOMER;
        }
        emailLabel.setText(requiresEmail ? context.text("register.email") : context.text("users.editEmailOptional"));

        firstNameField.setText(user.firstName());
        lastNameField.setText(user.lastName());
        emailField.setText(user.email() == null ? "" : user.email());
        phoneField.setText(user.phone() == null ? "" : user.phone());
        streetField.setText(user.street());
        houseNumberField.setText(user.houseNumber());
        cityField.setText(user.city());
        postalCodeField.setText(user.postalCode());
        countryComboBox.setValue(user.country());
    }

    @FXML
    void onSaveClicked() {
        var context = SessionContext.INSTANCE;
        if (targetUser == null) {
            return;
        }

        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String email = DefaultUserService.normalizeEmail(emailField.getText());
        String phone = phoneField.getText().trim();
        String street = streetField.getText().trim();
        String houseNumber = houseNumberField.getText().trim();
        String city = cityField.getText().trim();
        String postalCode = postalCodeField.getText().trim();
        Long countryId = countryComboBox.getValue();

        if (firstName.isEmpty() || lastName.isEmpty() || (requiresEmail && email == null)
                || street.isEmpty() || houseNumber.isEmpty() || city.isEmpty()
                || postalCode.isEmpty() || countryId == null) {
            showError(context.text("register.errorRequired"));
            return;
        }
        if (!requiresEmail && email == null && phone.isEmpty()) {
            showError(context.text("error.user.walkInContactRequired"));
            return;
        }
        if (email != null && !DefaultUserService.isValidEmail(email)) {
            showError(context.text("error.user.invalidEmail"));
            return;
        }

        try {
            var updated = new User(
                    targetUser.id(),
                    firstName,
                    lastName,
                    targetUser.role(),
                    targetUser.active(),
                    email,
                    phone.isEmpty() ? null : phone,
                    street,
                    postalCode,
                    houseNumber,
                    city,
                    countryId
            );
            var persisted = Factory.INSTANCE.getUserDao().update(updated);

            // ak admin upravil sam seba, aktualizujeme aj prihlaseneho pouzivatela v SessionContext
            var current = context.getCurrentUser();
            if (current != null && Objects.equals(current.id(), persisted.id())) {
                context.setCurrentUser(persisted);
            }

            this.saved = true;
            closeWindow();
        } catch (BadRequestException | NotFoundException e) {
            showError(context.translateError(e));
        }
    }

    @FXML
    void onCancelClicked() {
        closeWindow();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void closeWindow() {
        ((Stage) firstNameField.getScene().getWindow()).close();
    }
}
