package sk.upjs.ics.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.Factory;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.orders.MemoryOrderDao;
import sk.upjs.ics.orders.Order;
import sk.upjs.ics.parts.Part;
import sk.upjs.ics.users.User;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Kontroler modaleho okna pre detail a editaciu zakazky.
 * Opravnenia uprav sa dynamicky prisposobuju prihlasenej role.
 */
public class OrderDetailController {

    private record PartRow(Part part, int quantity) {
        double unitPrice() {
            return part.price() == null ? 0.0 : part.price();
        }

        double subtotal() {
            return unitPrice() * quantity;
        }
    }

    @FXML
    private Label headerTitleLabel;
    @FXML
    private Label trackingCodeBadge;
    @FXML
    private Button assignToMeButton;

    @FXML
    private Label customerValueLabel;
    @FXML
    private Label deviceValueLabel;
    @FXML
    private Label serviceTypeValueLabel;
    @FXML
    private Label problemValueLabel;
    @FXML
    private Label datesValueLabel;

    @FXML
    private ComboBox<Order.OrderStatus> statusComboBox;
    @FXML
    private ComboBox<User> technicianComboBox;
    @FXML
    private TextArea notesArea;

    @FXML
    private HBox partsEditToolbar;
    @FXML
    private ComboBox<Part> partsComboBox;
    @FXML
    private Spinner<Integer> quantitySpinner;
    @FXML
    private Button removePartButton;

    @FXML
    private TableView<PartRow> partsTable;
    @FXML
    private TableColumn<PartRow, String> partNameColumn;
    @FXML
    private TableColumn<PartRow, String> partQtyColumn;
    @FXML
    private TableColumn<PartRow, String> partUnitPriceColumn;
    @FXML
    private TableColumn<PartRow, String> partSubtotalColumn;

    @FXML
    private Label partsTotalLabel;
    @FXML
    private TextField laborCostField;
    @FXML
    private Label finalPriceLabel;

    @FXML
    private Label errorLabel;
    @FXML
    private Label statusMessageLabel;
    @FXML
    private Button saveButton;

    private Order currentOrder;
    private boolean saved;
    private String initialLaborText = "";

    // pracovna mapa suciastok (partId -> mnozstvo) pred ulozenim cez OrderService
    private final Map<Long, Integer> originalPartQuantities = new LinkedHashMap<>();
    private final Map<Long, Integer> workingPartQuantities = new LinkedHashMap<>();
    private final Map<Long, Part> partsById = new LinkedHashMap<>();
    private final ObservableList<PartRow> partRows = FXCollections.observableArrayList();

    private boolean canAssignTechnician;
    private boolean canChangeStatus;
    private boolean canEditTechnicalDetails;

    @FXML
    void initialize() {
        configureStatusComboBox();
        configureTechnicianComboBox();
        configurePartsControls();

        laborCostField.textProperty().addListener((obs, oldVal, newVal) -> updatePriceSummary());
    }

    public boolean isSaved() {
        return saved;
    }

    public void setOrder(Order order) {
        // nacitame najcerstvejsiu verziu zakazky z DB
        try {
            this.currentOrder = Factory.INSTANCE.getOrderDao().findById(order.id());
        } catch (NotFoundException e) {
            this.currentOrder = order;
            showError(SessionContext.INSTANCE.translateError(e));
        }
        configurePermissions();
        populateOrderData();
    }

    private void configurePermissions() {
        var user = SessionContext.INSTANCE.getCurrentUser();
        var role = user == null ? User.Role.CUSTOMER : user.role();
        boolean isClosed = currentOrder.orderStatus() == Order.OrderStatus.CANCELLED
                || currentOrder.orderStatus() == Order.OrderStatus.COMPLETED;
        boolean isAssignedToCurrentTech = (role == User.Role.TECHNICIAN
                && user != null
                && Objects.equals(currentOrder.technicianId(), user.id()));

        // uzavrete zakazky (CANCELLED / COMPLETED) maju zamknute suciastky, cenu aj prevzatie; admin moze zmenit len stav
        canAssignTechnician = !isClosed && (role == User.Role.ADMIN || role == User.Role.CUSTOMER_SERVICE_AGENT);
        canChangeStatus = (role == User.Role.ADMIN)
                || (!isClosed && (role == User.Role.CUSTOMER_SERVICE_AGENT || isAssignedToCurrentTech));
        // technik moze upravovat poznamky, suciastky a cenu az po prevzati zakazky
        canEditTechnicalDetails = !isClosed && (role == User.Role.ADMIN || isAssignedToCurrentTech);

        statusComboBox.setDisable(!canChangeStatus);
        technicianComboBox.setDisable(!canAssignTechnician);
        notesArea.setEditable(canEditTechnicalDetails);
        laborCostField.setDisable(!canEditTechnicalDetails);

        setVisibleAndManaged(partsEditToolbar, canEditTechnicalDetails);
        setVisibleAndManaged(saveButton, canAssignTechnician || canChangeStatus || canEditTechnicalDetails);

        // technik si moze prevziat len otvorenu nepriradenu zakazku
        boolean showClaimButton = !isClosed && (role == User.Role.TECHNICIAN && currentOrder.technicianId() == null);
        setVisibleAndManaged(assignToMeButton, showClaimButton);
    }

    private void configureStatusComboBox() {
        var context = SessionContext.INSTANCE;
        statusComboBox.setItems(FXCollections.observableArrayList(Order.OrderStatus.values()));
        statusComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Order.OrderStatus status) {
                return status == null ? "" : context.translateStatus(status);
            }

            @Override
            public Order.OrderStatus fromString(String string) {
                return null;
            }
        });
    }

    private void configureTechnicianComboBox() {
        var context = SessionContext.INSTANCE;
        reloadAssignableTechnicians();
        technicianComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(User user) {
                if (user == null) {
                    return context.text("detail.unassignedOption");
                }
                String suffix = user.active() ? "" : ", " + context.text("detail.inactiveTag");
                return user.fullName() + " (" + context.translateRole(user.role()) + suffix + ")";
            }

            @Override
            public User fromString(String string) {
                return null;
            }
        });
    }

    private void reloadAssignableTechnicians() {
        var userDao = Factory.INSTANCE.getUserDao();
        var assignable = new ArrayList<User>();
        assignable.add(null); // null = nepriradeny
        for (var u : userDao.findByRole(User.Role.TECHNICIAN)) {
            if (u.active()) {
                assignable.add(u);
            }
        }
        for (var u : userDao.findByRole(User.Role.ADMIN)) {
            if (u.active()) {
                assignable.add(u);
            }
        }
        technicianComboBox.setItems(FXCollections.observableArrayList(assignable));
    }

    private void configurePartsControls() {
        quantitySpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 999, 1));

        partNameColumn.setCellValueFactory(cell -> new SimpleStringProperty(formatPartShort(cell.getValue().part())));
        partQtyColumn.setCellValueFactory(cell -> new SimpleStringProperty(String.valueOf(cell.getValue().quantity())));
        partUnitPriceColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                String.format(Locale.US, "%.2f EUR", cell.getValue().unitPrice())
        ));
        partSubtotalColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                String.format(Locale.US, "%.2f EUR", cell.getValue().subtotal())
        ));

        partsTable.setItems(partRows);
        partsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) ->
                removePartButton.setDisable(newSel == null));

        partsComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Part part) {
                if (part == null) {
                    return "";
                }
                String priceStr = part.price() == null ? "-" : String.format(Locale.US, "%.2f EUR", part.price());
                return formatPartShort(part) + " [" + part.amountInStock() + " "
                        + SessionContext.INSTANCE.text("detail.pcs") + " | " + priceStr + "]";
            }

            @Override
            public Part fromString(String string) {
                return null;
            }
        });
    }

    private void reloadAllPartsCatalog() {
        partsById.clear();
        var allParts = Factory.INSTANCE.getPartDao().findAll();
        for (var p : allParts) {
            partsById.put(p.id(), p);
        }
        partsComboBox.setItems(FXCollections.observableArrayList(allParts));
    }

    private void populateOrderData() {
        var context = SessionContext.INSTANCE;
        reloadAllPartsCatalog();

        headerTitleLabel.setText(context.text("detail.title"));
        trackingCodeBadge.setText(currentOrder.trackingCode());

        try {
            var customer = Factory.INSTANCE.getUserDao().findById(currentOrder.customerId());
            customerValueLabel.setText(context.formatCustomerDisplay(customer));
        } catch (NotFoundException e) {
            customerValueLabel.setText("#" + currentOrder.customerId());
        }

        try {
            var device = Factory.INSTANCE.getDeviceDao().findById(currentOrder.deviceId());
            var deviceTypes = Factory.INSTANCE.getDeviceDao().findAllDeviceTypes();
            String typeName = deviceTypes.getOrDefault(device.typeOfDevice(), "");
            deviceValueLabel.setText(device.brand() + " " + device.model()
                    + (typeName.isBlank() ? "" : " (" + typeName + ")")
                    + " - S/N: " + device.productNumber());
        } catch (NotFoundException e) {
            deviceValueLabel.setText("#" + currentOrder.deviceId());
        }

        serviceTypeValueLabel.setText(context.translateServiceType(currentOrder.typeOfService()));
        problemValueLabel.setText(currentOrder.descriptionOfProblem());
        datesValueLabel.setText(formatDate(currentOrder.dateOfCreation())
                + " / " + formatDate(currentOrder.dateOfRepair())
                + " / " + formatDate(currentOrder.dateOfCompletion())
                + " / " + formatDate(currentOrder.paymentDueDate()));

        statusComboBox.setValue(currentOrder.orderStatus());
        reloadAssignableTechnicians();
        selectTechnicianInCombo(currentOrder.technicianId());
        notesArea.setText(currentOrder.technicianNotes() == null ? "" : currentOrder.technicianNotes());

        originalPartQuantities.clear();
        workingPartQuantities.clear();
        for (var entry : currentOrder.partsNeeded().entrySet()) {
            originalPartQuantities.put(entry.getKey().id(), entry.getValue());
            workingPartQuantities.put(entry.getKey().id(), entry.getValue());
            partsById.putIfAbsent(entry.getKey().id(), entry.getKey());
        }
        refreshPartsTable();

        double partsTotal = calculateWorkingPartsTotal();
        if (currentOrder.price() != null) {
            double labor = Math.max(0.0, currentOrder.price() - partsTotal);
            initialLaborText = String.format(Locale.US, "%.2f", labor);
            laborCostField.setText(initialLaborText);
        } else {
            initialLaborText = "";
            laborCostField.setText("");
        }
        updatePriceSummary();
    }

    private void selectTechnicianInCombo(Long technicianId) {
        if (technicianId == null) {
            technicianComboBox.setValue(null);
            return;
        }
        for (var user : technicianComboBox.getItems()) {
            if (user != null && Objects.equals(user.id(), technicianId)) {
                technicianComboBox.setValue(user);
                return;
            }
        }
        // ak bol priradeny technik neskor deaktivovany, pridame ho do ComboBoxu, aby sa pri ulozeni neodpriradil
        try {
            var assigned = Factory.INSTANCE.getUserDao().findById(technicianId);
            technicianComboBox.getItems().add(assigned);
            technicianComboBox.setValue(assigned);
        } catch (NotFoundException ignored) {
            technicianComboBox.setValue(null);
        }
    }

    private void refreshPartsTable() {
        partRows.clear();
        for (var entry : workingPartQuantities.entrySet()) {
            var part = partsById.get(entry.getKey());
            if (part != null) {
                partRows.add(new PartRow(part, entry.getValue()));
            }
        }
        updatePriceSummary();
    }

    private double calculateWorkingPartsTotal() {
        double total = 0.0;
        for (var row : partRows) {
            total += row.subtotal();
        }
        return total;
    }

    private void updatePriceSummary() {
        double partsTotal = calculateWorkingPartsTotal();
        partsTotalLabel.setText(String.format(Locale.US, "%.2f EUR", partsTotal));

        Double labor = parseLaborCostOrNull();
        if (labor != null && Double.isFinite(labor) && labor >= 0) {
            finalPriceLabel.setText(String.format(Locale.US, "%.2f EUR", partsTotal + labor));
        } else if (currentOrder != null && currentOrder.price() != null && laborCostField.getText().isBlank()) {
            finalPriceLabel.setText(String.format(Locale.US, "%.2f EUR", currentOrder.price()));
        } else {
            finalPriceLabel.setText(String.format(Locale.US, "%.2f EUR", partsTotal));
        }
    }

    private Double parseLaborCostOrNull() {
        String raw = laborCostField.getText();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    @FXML
    void onAddPartClicked() {
        clearMessages();
        var selectedPart = partsComboBox.getValue();
        if (selectedPart == null) {
            return;
        }
        Integer qty = commitAndReadSpinnerQuantity();
        if (qty == null || qty <= 0) {
            showError(SessionContext.INSTANCE.text("parts.errorInvalidNumber"));
            return;
        }
        workingPartQuantities.put(selectedPart.id(), qty);
        refreshPartsTable();
    }

    /**
     * Editovatelny JavaFX Spinner bez stlacenia Enter neaktualizuje value, preto text rucne sparsujeme.
     */
    private Integer commitAndReadSpinnerQuantity() {
        String raw = quantitySpinner.getEditor().getText();
        if (raw == null || raw.isBlank()) {
            return quantitySpinner.getValue();
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            if (parsed < 1 || parsed > 999) {
                return null;
            }
            quantitySpinner.getValueFactory().setValue(parsed);
            return parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @FXML
    void onRemovePartClicked() {
        clearMessages();
        var selectedRow = partsTable.getSelectionModel().getSelectedItem();
        if (selectedRow == null) {
            return;
        }
        workingPartQuantities.remove(selectedRow.part().id());
        refreshPartsTable();
    }

    @FXML
    void onAssignToMeClicked() {
        clearMessages();
        var user = SessionContext.INSTANCE.getCurrentUser();
        if (user == null) {
            return;
        }
        try {
            currentOrder = Factory.INSTANCE.getOrderService().assignTechnician(currentOrder.id(), user.id());
            saved = true;
            configurePermissions();
            populateOrderData();
            showSuccess(SessionContext.INSTANCE.text("detail.saved"));
        } catch (BadRequestException | NotFoundException e) {
            showError(SessionContext.INSTANCE.translateError(e));
        }
    }

    @FXML
    void onSaveClicked() {
        clearMessages();
        var context = SessionContext.INSTANCE;
        var orderService = Factory.INSTANCE.getOrderService();
        var orderDao = Factory.INSTANCE.getOrderDao();

        try {
            var newStatus = canChangeStatus ? statusComboBox.getValue() : currentOrder.orderStatus();
            boolean statusChanged = canChangeStatus && newStatus != null && newStatus != currentOrder.orderStatus();
            Long newTechId = canAssignTechnician
                    ? (technicianComboBox.getValue() == null ? null : technicianComboBox.getValue().id())
                    : currentOrder.technicianId();
            boolean techChanged = canAssignTechnician && !Objects.equals(newTechId, currentOrder.technicianId());

            // pri zruseni zakazky (CANCELLED) ulozime pripadnu poznamku a zmenime stav (vrati suciastky na sklad a vymaze cenu)
            if (statusChanged && newStatus == Order.OrderStatus.CANCELLED) {
                if (canEditTechnicalDetails) {
                    String newNotes = notesArea.getText();
                    String oldNotes = currentOrder.technicianNotes() == null ? "" : currentOrder.technicianNotes();
                    if (!Objects.equals(newNotes, oldNotes)) {
                        orderDao.writeTechnicianNotes(currentOrder.id(), newNotes);
                        saved = true;
                    }
                }
                currentOrder = orderService.updateStatus(currentOrder.id(), Order.OrderStatus.CANCELLED);
                saved = true;
                if (techChanged && newTechId == null) {
                    currentOrder = orderService.assignTechnician(currentOrder.id(), null);
                }
            } else {
                boolean partsChanged = canEditTechnicalDetails && !workingPartQuantities.equals(originalPartQuantities);
                boolean laborChanged = canEditTechnicalDetails
                        && !Objects.equals(laborCostField.getText().trim(), initialLaborText);
                Double labor = canEditTechnicalDetails ? parseLaborCostOrNull() : null;
                if ((partsChanged || laborChanged) && labor != null
                        && (!Double.isFinite(labor) || labor < 0 || labor > MemoryOrderDao.MAX_PRICE)) {
                    showError(context.text("detail.invalidLabor"));
                    return;
                }

                // ak zaroven odpriradujeme technika a vraciame zakazku do PENDING, najprv prepneme stav
                boolean statusUpdatedEarly = false;
                if (techChanged && newTechId == null && statusChanged && newStatus == Order.OrderStatus.PENDING) {
                    currentOrder = orderService.updateStatus(currentOrder.id(), Order.OrderStatus.PENDING);
                    saved = true;
                    statusUpdatedEarly = true;
                }

                if (techChanged) {
                    currentOrder = orderService.assignTechnician(currentOrder.id(), newTechId);
                    saved = true;
                }

                if (canEditTechnicalDetails) {
                    String newNotes = notesArea.getText();
                    String oldNotes = currentOrder.technicianNotes() == null ? "" : currentOrder.technicianNotes();
                    if (!Objects.equals(newNotes, oldNotes)) {
                        orderDao.writeTechnicianNotes(currentOrder.id(), newNotes);
                        saved = true;
                    }

                    if (partsChanged) {
                        currentOrder = orderService.updateOrderParts(currentOrder.id(), workingPartQuantities);
                        saved = true;
                    }

                    // cenu prepocitame len vtedy, ak sa realne zmenili suciastky alebo cena prace (nie pri beznej poznamke)
                    if (partsChanged || laborChanged) {
                        if (labor != null) {
                            currentOrder = orderService.setPriceWithLabor(currentOrder.id(), labor);
                            saved = true;
                        } else if (partsChanged) {
                            // ak technik upravil suciastky a nechal cenu prace prazdnu, prepocitame cenu s pracou 0 EUR
                            currentOrder = orderService.setPriceWithLabor(currentOrder.id(), 0.0);
                            saved = true;
                        }
                    }
                }

                if (statusChanged && !statusUpdatedEarly) {
                    currentOrder = orderService.updateStatus(currentOrder.id(), newStatus);
                    saved = true;
                }
            }

            // znovu nacitame zakazku, aby boli aktualizovane aj automaticke datumy a stav skladu
            currentOrder = orderDao.findById(currentOrder.id());
            saved = true;
            configurePermissions();
            populateOrderData();
            showSuccess(context.text("detail.saved"));
        } catch (BadRequestException | NotFoundException e) {
            showError(SessionContext.INSTANCE.translateError(e));
        }
    }

    @FXML
    void onCloseClicked() {
        ((Stage) headerTitleLabel.getScene().getWindow()).close();
    }

    private void clearMessages() {
        setVisibleAndManaged(errorLabel, false);
        setVisibleAndManaged(statusMessageLabel, false);
    }

    private void showError(String message) {
        errorLabel.setText(message);
        setVisibleAndManaged(errorLabel, true);
    }

    private void showSuccess(String message) {
        statusMessageLabel.setText(message);
        setVisibleAndManaged(statusMessageLabel, true);
    }

    private static String formatPartShort(Part part) {
        String name = (part.partName() != null && !part.partName().isBlank())
                ? part.partName()
                : part.partBrand();
        return name + " (" + part.partProductNumber() + ")";
    }

    private static String formatDate(LocalDate date) {
        return date == null ? "-" : date.toString();
    }

    private static void setVisibleAndManaged(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
