package sk.upjs.ics.ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.Factory;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.users.User;

import java.util.Map;

/**
 * Modale okno pre admina na vytvorenie noveho pouzivatela s lubovolnou rolou (technik, zakaznik, agent, admin).
 */
public class CreateUserController {

    @FXML
    private ComboBox<User.Role> roleComboBox;
    @FXML
    private TextField firstNameField;
    @FXML
    private TextField lastNameField;
    @FXML
    private TextField emailField;
    @FXML
    private TextField phoneField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private TextField visiblePasswordField;
    @FXML
    private Button togglePasswordButton;
    @FXML
    private PasswordField confirmPasswordField;
    @FXML
    private TextField visibleConfirmPasswordField;
    @FXML
    private Button toggleConfirmPasswordButton;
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
    private Button addCountryButton;
    @FXML
    private Label errorLabel;

    private Map<Long, String> countries = Map.of();
    private boolean passwordVisible;
    private boolean confirmPasswordVisible;
    private boolean created;

    @FXML
    void initialize() {
        var context = SessionContext.INSTANCE;

        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        visibleConfirmPasswordField.textProperty().bindBidirectional(confirmPasswordField.textProperty());
        togglePasswordButton.setGraphic(FontIcon.of(FontAwesomeSolid.EYE, 14));
        toggleConfirmPasswordButton.setGraphic(FontIcon.of(FontAwesomeSolid.EYE, 14));

        roleComboBox.setItems(FXCollections.observableArrayList(User.Role.values()));
        roleComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(User.Role role) {
                return role == null ? "" : context.translateRole(role);
            }

            @Override
            public User.Role fromString(String string) {
                return null;
            }
        });
        roleComboBox.setValue(User.Role.TECHNICIAN);

        boolean canAddCountry = context.canManageAllLookups();
        addCountryButton.setVisible(canAddCountry);
        addCountryButton.setManaged(canAddCountry);

        loadCountries(null);
    }

    public boolean isCreated() {
        return created;
    }

    private void loadCountries(Long selectId) {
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
        if (selectId != null && countries.containsKey(selectId)) {
            countryComboBox.setValue(selectId);
            return;
        }
        for (var entry : countries.entrySet()) {
            if ("Slovakia".equalsIgnoreCase(entry.getValue())) {
                countryComboBox.setValue(entry.getKey());
                return;
            }
        }
        if (!countries.isEmpty()) {
            countryComboBox.getSelectionModel().selectFirst();
        }
    }

    @FXML
    void onTogglePasswordClicked() {
        passwordVisible = !passwordVisible;
        toggleVisibility(passwordField, visiblePasswordField, togglePasswordButton, passwordVisible);
    }

    @FXML
    void onToggleConfirmPasswordClicked() {
        confirmPasswordVisible = !confirmPasswordVisible;
        toggleVisibility(confirmPasswordField, visibleConfirmPasswordField, toggleConfirmPasswordButton, confirmPasswordVisible);
    }

    private static void toggleVisibility(PasswordField hidden, TextField visible, Button toggleBtn, boolean show) {
        hidden.setVisible(!show);
        hidden.setManaged(!show);
        visible.setVisible(show);
        visible.setManaged(show);
        toggleBtn.setGraphic(FontIcon.of(show ? FontAwesomeSolid.EYE_SLASH : FontAwesomeSolid.EYE, 14));
    }

    @FXML
    void onAddCountryClicked() {
        var context = SessionContext.INSTANCE;
        var dialog = new TextInputDialog();
        dialog.setTitle(context.text("users.addCountryTitle"));
        dialog.setHeaderText(null);
        dialog.setContentText(context.text("users.addCountryPrompt"));
        context.applyTheme(dialog);

        dialog.showAndWait().ifPresent(rawName -> {
            String trimmed = rawName.trim();
            if (trimmed.isEmpty()) {
                return;
            }
            try {
                Long newId = Factory.INSTANCE.getUserDao().createCountry(trimmed);
                loadCountries(newId);
            } catch (BadRequestException e) {
                showError(SessionContext.INSTANCE.translateError(e));
            }
        });
    }

    @FXML
    void onCreateClicked() {
        var context = SessionContext.INSTANCE;
        User.Role role = roleComboBox.getValue();
        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String email = emailField.getText().trim();
        String phone = phoneField.getText().trim();
        String password = passwordField.getText();
        String confirmPassword = confirmPasswordField.getText();
        String street = streetField.getText().trim();
        String houseNumber = houseNumberField.getText().trim();
        String city = cityField.getText().trim();
        String postalCode = postalCodeField.getText().trim();
        Long countryId = countryComboBox.getValue();

        if (role == null || firstName.isEmpty() || lastName.isEmpty() || email.isEmpty()
                || password.isEmpty() || street.isEmpty() || houseNumber.isEmpty()
                || city.isEmpty() || postalCode.isEmpty() || countryId == null) {
            showError(context.text("register.errorRequired"));
            return;
        }
        if (!password.equals(confirmPassword)) {
            showError(context.text("register.errorPasswordMismatch"));
            return;
        }

        try {
            var newUser = new User(
                    null,
                    firstName,
                    lastName,
                    role,
                    true,
                    email,
                    phone.isEmpty() ? null : phone,
                    street,
                    postalCode,
                    houseNumber,
                    city,
                    countryId
            );
            Factory.INSTANCE.getUserService().register(newUser, password);
            this.created = true;
            closeWindow();
        } catch (BadRequestException | NotFoundException e) {
            showError(SessionContext.INSTANCE.translateError(e));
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
        ((Stage) emailField.getScene().getWindow()).close();
    }
}
