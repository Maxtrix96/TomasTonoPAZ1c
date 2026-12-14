package sk.upjs.ics.ui;

import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.util.StringConverter;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.Factory;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.parts.MemoryPartDao;
import sk.upjs.ics.parts.Part;

import java.util.Locale;
import java.util.Map;

/**
 * Kontroler obrazovky katalogu a skladu suciastok.
 * ADMIN a TECHNICIAN mozu pridavat a upravovat suciastky aj typy suciastok; AGENT ma sklad len na citanie.
 */
public class PartsController {

    @FXML
    private TextField searchField;
    @FXML
    private ComboBox<Long> typeFilterComboBox;

    @FXML
    private TableView<Part> partsTable;
    @FXML
    private TableColumn<Part, String> nameColumn;
    @FXML
    private TableColumn<Part, String> typeColumn;
    @FXML
    private TableColumn<Part, String> brandColumn;
    @FXML
    private TableColumn<Part, String> productNumberColumn;
    @FXML
    private TableColumn<Part, Double> priceColumn;
    @FXML
    private TableColumn<Part, Integer> stockColumn;

    @FXML
    private ScrollPane editorPanel;
    @FXML
    private Label formTitleLabel;
    @FXML
    private ComboBox<Long> partTypeComboBox;
    @FXML
    private Button addPartTypeButton;
    @FXML
    private TextField nameField;
    @FXML
    private TextField brandField;
    @FXML
    private TextField productNumberField;
    @FXML
    private TextField priceField;
    @FXML
    private TextField stockField;
    @FXML
    private Label errorLabel;
    @FXML
    private Label successLabel;

    private final ObservableList<Part> masterParts = FXCollections.observableArrayList();
    private FilteredList<Part> filteredParts;
    private Map<Long, String> partTypes = Map.of();

    private Part editingPart;
    private boolean canEdit;

    @FXML
    void initialize() {
        var context = SessionContext.INSTANCE;
        canEdit = context.canManageTechnicalLookups();
        setVisibleAndManaged(editorPanel, canEdit);
        setVisibleAndManaged(addPartTypeButton, canEdit);

        configureTable();
        configureFiltering();
        loadPartTypes(null);
        loadParts();
    }

    private void configureTable() {
        var context = SessionContext.INSTANCE;
        partsTable.setPlaceholder(new Label(context.text("parts.empty")));

        nameColumn.setCellValueFactory(cell -> {
            String n = cell.getValue().partName();
            return new SimpleStringProperty(n == null || n.isBlank() ? "-" : n);
        });
        typeColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                partTypes.getOrDefault(cell.getValue().typeOfPart(), "#" + cell.getValue().typeOfPart())
        ));
        brandColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().partBrand()));
        productNumberColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().partProductNumber()));
        // ciselne typy pre spravne ciselne triedenie po kliknuti na hlavicku stlpca
        priceColumn.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().price()));
        priceColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double price, boolean empty) {
                super.updateItem(price, empty);
                if (empty) {
                    setText(null);
                } else {
                    setText(price == null ? "-" : String.format(Locale.US, "%.2f", price));
                }
            }
        });
        stockColumn.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().amountInStock()));

        partsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (canEdit && newSel != null) {
                populateFormForEdit(newSel);
            }
        });
    }

    private void configureFiltering() {
        filteredParts = new FilteredList<>(masterParts, p -> true);
        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilters());
        typeFilterComboBox.valueProperty().addListener((obs, oldVal, newVal) -> applyFilters());

        var sortedParts = new SortedList<>(filteredParts);
        sortedParts.comparatorProperty().bind(partsTable.comparatorProperty());
        partsTable.setItems(sortedParts);
    }

    private void loadPartTypes(Long selectFormTypeId) {
        var context = SessionContext.INSTANCE;
        partTypes = Factory.INSTANCE.getPartDao().findAllPartTypes();

        var filterItems = FXCollections.<Long>observableArrayList();
        filterItems.add(null); // null = Vsetky typy
        filterItems.addAll(partTypes.keySet());
        Long currentFilter = typeFilterComboBox.getValue();
        typeFilterComboBox.setItems(filterItems);
        typeFilterComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Long id) {
                return id == null ? context.text("parts.allTypes") : partTypes.getOrDefault(id, "");
            }

            @Override
            public Long fromString(String string) {
                return null;
            }
        });
        typeFilterComboBox.setValue(currentFilter != null && partTypes.containsKey(currentFilter) ? currentFilter : null);

        partTypeComboBox.setItems(FXCollections.observableArrayList(partTypes.keySet()));
        partTypeComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Long id) {
                return id == null ? "" : partTypes.getOrDefault(id, "");
            }

            @Override
            public Long fromString(String string) {
                return null;
            }
        });
        if (selectFormTypeId != null && partTypes.containsKey(selectFormTypeId)) {
            partTypeComboBox.setValue(selectFormTypeId);
        } else if (partTypeComboBox.getValue() == null && !partTypes.isEmpty()) {
            partTypeComboBox.getSelectionModel().selectFirst();
        }
    }

    private void loadParts() {
        masterParts.setAll(Factory.INSTANCE.getPartDao().findAll());
        applyFilters();
    }

    private void applyFilters() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        Long selectedType = typeFilterComboBox.getValue();

        filteredParts.setPredicate(part -> {
            if (selectedType != null && !selectedType.equals(part.typeOfPart())) {
                return false;
            }
            if (query.isEmpty()) {
                return true;
            }
            String name = part.partName() == null ? "" : part.partName().toLowerCase(Locale.ROOT);
            String brand = part.partBrand() == null ? "" : part.partBrand().toLowerCase(Locale.ROOT);
            String prodNum = part.partProductNumber() == null ? "" : part.partProductNumber().toLowerCase(Locale.ROOT);
            String typeName = partTypes.getOrDefault(part.typeOfPart(), "").toLowerCase(Locale.ROOT);
            return name.contains(query) || brand.contains(query) || prodNum.contains(query) || typeName.contains(query);
        });
    }

    private void populateFormForEdit(Part part) {
        clearMessages();
        editingPart = part;
        formTitleLabel.setText(SessionContext.INSTANCE.text("parts.formTitleEdit"));
        partTypeComboBox.setValue(part.typeOfPart());
        nameField.setText(part.partName() == null ? "" : part.partName());
        brandField.setText(part.partBrand());
        productNumberField.setText(part.partProductNumber());
        priceField.setText(part.price() == null ? "" : String.format(Locale.US, "%.2f", part.price()));
        stockField.setText(String.valueOf(part.amountInStock()));
    }

    @FXML
    void onClearFormClicked() {
        clearMessages();
        editingPart = null;
        partsTable.getSelectionModel().clearSelection();
        formTitleLabel.setText(SessionContext.INSTANCE.text("parts.formTitleNew"));
        nameField.clear();
        brandField.clear();
        productNumberField.clear();
        priceField.clear();
        stockField.clear();
        if (!partTypes.isEmpty()) {
            partTypeComboBox.getSelectionModel().selectFirst();
        }
    }

    @FXML
    void onAddPartTypeClicked() {
        var context = SessionContext.INSTANCE;
        var dialog = new TextInputDialog();
        dialog.setTitle(context.text("parts.addTypeTitle"));
        dialog.setHeaderText(null);
        dialog.setContentText(context.text("parts.addTypePrompt"));
        context.applyTheme(dialog);

        dialog.showAndWait().ifPresent(rawName -> {
            String trimmed = rawName.trim();
            if (trimmed.isEmpty()) {
                return;
            }
            try {
                Long newId = Factory.INSTANCE.getPartDao().createPartType(trimmed);
                loadPartTypes(newId);
            } catch (BadRequestException e) {
                showError(SessionContext.INSTANCE.translateError(e));
            }
        });
    }

    @FXML
    void onSavePartClicked() {
        clearMessages();
        var context = SessionContext.INSTANCE;

        Long typeId = partTypeComboBox.getValue();
        String name = nameField.getText().trim();
        String brand = brandField.getText().trim();
        String productNumber = productNumberField.getText().trim();
        String rawPrice = priceField.getText().trim();
        String rawStock = stockField.getText().trim();

        if (typeId == null || brand.isEmpty() || productNumber.isEmpty() || rawStock.isEmpty()) {
            showError(context.text("parts.errorRequired"));
            return;
        }

        Double price;
        Integer stock;
        try {
            price = rawPrice.isEmpty() ? null : Double.parseDouble(rawPrice.replace(',', '.'));
            stock = Integer.parseInt(rawStock);
        } catch (NumberFormatException e) {
            showError(context.text("parts.errorInvalidNumber"));
            return;
        }

        if ((price != null && (!Double.isFinite(price) || price < 0 || price > MemoryPartDao.MAX_PRICE))
                || stock < 0) {
            showError(context.text("parts.errorInvalidNumber"));
            return;
        }

        try {
            var partDao = Factory.INSTANCE.getPartDao();
            var toSave = new Part(
                    editingPart == null ? null : editingPart.id(),
                    typeId,
                    price,
                    name.isEmpty() ? null : name,
                    productNumber,
                    brand,
                    stock
            );
            if (editingPart == null) {
                partDao.create(toSave);
            } else {
                partDao.update(toSave);
            }

            loadParts();
            onClearFormClicked();
            showSuccess(context.text("parts.saved"));
        } catch (BadRequestException | NotFoundException e) {
            showError(SessionContext.INSTANCE.translateError(e));
        }
    }

    @FXML
    void onRefreshClicked() {
        loadPartTypes(partTypeComboBox.getValue());
        loadParts();
        if (canEdit) {
            onClearFormClicked();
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
