package sk.upjs.ics.ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.Factory;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.devices.Device;
import sk.upjs.ics.orders.Order;
import sk.upjs.ics.users.User;

import java.util.ArrayList;
import java.util.Map;

/**
 * Kontroler obrazovky pre vytvorenie novej servisnej zakazky.
 * Zakaznik vytvara zakazku pre seba; agent a admin mozu vybrat zakaznika alebo zalozit walk-in zakaznika.
 */
public class NewOrderController {

    @FXML
    private VBox customerSection;
    @FXML
    private RadioButton existingCustomerRadio;
    @FXML
    private RadioButton walkInCustomerRadio;
    @FXML
    private VBox existingCustomerBox;
    @FXML
    private ComboBox<User> customerComboBox;

    @FXML
    private GridPane walkInFormGrid;
    @FXML
    private TextField walkInFirstNameField;
    @FXML
    private TextField walkInLastNameField;
    @FXML
    private TextField walkInEmailField;
    @FXML
    private TextField walkInPhoneField;
    @FXML
    private ComboBox<Long> walkInCountryComboBox;
    @FXML
    private TextField walkInStreetField;
    @FXML
    private TextField walkInHouseNumberField;
    @FXML
    private TextField walkInCityField;
    @FXML
    private TextField walkInPostalCodeField;

    @FXML
    private ComboBox<Long> deviceTypeComboBox;
    @FXML
    private Button addDeviceTypeButton;
    @FXML
    private ComboBox<Order.TypeOfService> serviceTypeComboBox;
    @FXML
    private TextField brandField;
    @FXML
    private TextField modelField;
    @FXML
    private TextField productNumberField;
    @FXML
    private TextArea problemArea;

    @FXML
    private Label errorLabel;
    @FXML
    private Label successLabel;

    private Map<Long, String> deviceTypes = Map.of();
    private Map<Long, String> countries = Map.of();
    private boolean canChooseCustomer;

    @FXML
    void initialize() {
        var context = SessionContext.INSTANCE;
        var user = context.getCurrentUser();
        canChooseCustomer = user != null
                && (user.role() == User.Role.ADMIN || user.role() == User.Role.CUSTOMER_SERVICE_AGENT);

        setVisibleAndManaged(customerSection, canChooseCustomer);
        setVisibleAndManaged(addDeviceTypeButton, context.canManageTechnicalLookups());

        if (canChooseCustomer) {
            configureCustomerControls();
        }
        configureDeviceTypes(null);
        configureServiceTypes();
    }

    private void configureCustomerControls() {
        loadCustomersCombo();
        loadCountriesCombo();

        existingCustomerRadio.selectedProperty().addListener((obs, oldVal, isExisting) -> {
            setVisibleAndManaged(existingCustomerBox, isExisting);
            setVisibleAndManaged(walkInFormGrid, !isExisting);
        });
    }

    private void loadCustomersCombo() {
        var activeCustomers = new ArrayList<User>();
        for (var u : Factory.INSTANCE.getUserDao().findByRole(User.Role.CUSTOMER)) {
            if (u.active()) {
                activeCustomers.add(u);
            }
        }
        customerComboBox.setItems(FXCollections.observableArrayList(activeCustomers));
        customerComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(User user) {
                if (user == null) {
                    return "";
                }
                String contact = user.email() != null ? user.email()
                        : (user.phone() != null ? user.phone() : "walk-in");
                return user.fullName() + " (" + contact + ")";
            }

            @Override
            public User fromString(String string) {
                return null;
            }
        });
        if (!activeCustomers.isEmpty()) {
            customerComboBox.getSelectionModel().selectFirst();
        }
    }

    private void loadCountriesCombo() {
        countries = Factory.INSTANCE.getUserDao().findAllCountries();
        walkInCountryComboBox.setItems(FXCollections.observableArrayList(countries.keySet()));
        walkInCountryComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Long id) {
                return id == null ? "" : countries.getOrDefault(id, "");
            }

            @Override
            public Long fromString(String string) {
                return null;
            }
        });
        for (var entry : countries.entrySet()) {
            if ("Slovakia".equalsIgnoreCase(entry.getValue())) {
                walkInCountryComboBox.setValue(entry.getKey());
                break;
            }
        }
        if (walkInCountryComboBox.getValue() == null && !countries.isEmpty()) {
            walkInCountryComboBox.getSelectionModel().selectFirst();
        }
    }

    private void configureDeviceTypes(Long selectId) {
        deviceTypes = Factory.INSTANCE.getDeviceDao().findAllDeviceTypes();
        deviceTypeComboBox.setItems(FXCollections.observableArrayList(deviceTypes.keySet()));
        deviceTypeComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Long id) {
                return id == null ? "" : deviceTypes.getOrDefault(id, "");
            }

            @Override
            public Long fromString(String string) {
                return null;
            }
        });
        if (selectId != null && deviceTypes.containsKey(selectId)) {
            deviceTypeComboBox.setValue(selectId);
        } else if (!deviceTypes.isEmpty()) {
            deviceTypeComboBox.getSelectionModel().selectFirst();
        }
    }

    private void configureServiceTypes() {
        var context = SessionContext.INSTANCE;
        serviceTypeComboBox.setItems(FXCollections.observableArrayList(Order.TypeOfService.values()));
        serviceTypeComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Order.TypeOfService type) {
                return type == null ? "" : context.translateServiceType(type);
            }

            @Override
            public Order.TypeOfService fromString(String string) {
                return null;
            }
        });
        serviceTypeComboBox.setValue(Order.TypeOfService.HARDWARE);
    }

    @FXML
    void onAddDeviceTypeClicked() {
        var context = SessionContext.INSTANCE;
        var dialog = new TextInputDialog();
        dialog.setTitle(context.text("newOrder.addDeviceTypeTitle"));
        dialog.setHeaderText(null);
        dialog.setContentText(context.text("newOrder.addDeviceTypePrompt"));

        dialog.showAndWait().ifPresent(rawName -> {
            String trimmed = rawName.trim();
            if (trimmed.isEmpty()) {
                return;
            }
            try {
                Long newId = Factory.INSTANCE.getDeviceDao().createDeviceType(trimmed);
                configureDeviceTypes(newId);
            } catch (BadRequestException e) {
                showError(SessionContext.INSTANCE.translateError(e));
            }
        });
    }

    @FXML
    void onSubmitClicked() {
        clearMessages();
        var context = SessionContext.INSTANCE;

        Long deviceTypeId = deviceTypeComboBox.getValue();
        Order.TypeOfService serviceType = serviceTypeComboBox.getValue();
        String brand = brandField.getText().trim();
        String model = modelField.getText().trim();
        String productNumber = productNumberField.getText().trim();
        String problem = problemArea.getText().trim();

        if (deviceTypeId == null || serviceType == null
                || brand.isEmpty() || model.isEmpty() || productNumber.isEmpty() || problem.isEmpty()) {
            showError(context.text("newOrder.errorRequired"));
            return;
        }

        try {
            Long customerId = resolveCustomerId();
            if (customerId == null) {
                showError(context.text("newOrder.errorRequired"));
                return;
            }

            var createdDevice = Factory.INSTANCE.getDeviceDao().create(
                    new Device(null, deviceTypeId, brand, model, productNumber)
            );
            var createdOrder = Factory.INSTANCE.getOrderService().createOrder(
                    createdDevice.id(),
                    customerId,
                    serviceType,
                    problem
            );

            clearFormAfterSuccess();
            if (canChooseCustomer) {
                loadCustomersCombo();
            }
            showSuccess(context.text("newOrder.createdSuccess") + " " + createdOrder.trackingCode());
        } catch (BadRequestException | NotFoundException e) {
            showError(SessionContext.INSTANCE.translateError(e));
        }
    }

    private Long resolveCustomerId() throws BadRequestException, NotFoundException {
        if (!canChooseCustomer) {
            var current = SessionContext.INSTANCE.getCurrentUser();
            return current == null ? null : current.id();
        }
        if (existingCustomerRadio.isSelected()) {
            var selected = customerComboBox.getValue();
            return selected == null ? null : selected.id();
        }

        // walk-in zakaznik bez hesla (email aj telefon su volitelne)
        String firstName = walkInFirstNameField.getText().trim();
        String lastName = walkInLastNameField.getText().trim();
        String email = walkInEmailField.getText().trim();
        String phone = walkInPhoneField.getText().trim();
        String street = walkInStreetField.getText().trim();
        String houseNumber = walkInHouseNumberField.getText().trim();
        String city = walkInCityField.getText().trim();
        String postalCode = walkInPostalCodeField.getText().trim();
        Long countryId = walkInCountryComboBox.getValue();

        if (firstName.isEmpty() || lastName.isEmpty() || street.isEmpty()
                || houseNumber.isEmpty() || city.isEmpty() || postalCode.isEmpty() || countryId == null) {
            return null;
        }

        var walkIn = Factory.INSTANCE.getUserService().createWalkInCustomer(
                firstName,
                lastName,
                email.isEmpty() ? null : email,
                phone.isEmpty() ? null : phone,
                street,
                postalCode,
                houseNumber,
                city,
                countryId
        );
        return walkIn.id();
    }

    private void clearFormAfterSuccess() {
        brandField.clear();
        modelField.clear();
        productNumberField.clear();
        problemArea.clear();

        if (canChooseCustomer && walkInCustomerRadio.isSelected()) {
            walkInFirstNameField.clear();
            walkInLastNameField.clear();
            walkInEmailField.clear();
            walkInPhoneField.clear();
            walkInStreetField.clear();
            walkInHouseNumberField.clear();
            walkInCityField.clear();
            walkInPostalCodeField.clear();
        }
    }

    private void clearMessages() {
        setVisibleAndManaged(errorLabel, false);
        setVisibleAndManaged(successLabel, false);
    }

    private void showError(String message) {
        errorLabel.setText(message);
        setVisibleAndManaged(errorLabel, true);
    }

    private void showSuccess(String message) {
        successLabel.setText(message);
        setVisibleAndManaged(successLabel, true);
    }

    private static void setVisibleAndManaged(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
