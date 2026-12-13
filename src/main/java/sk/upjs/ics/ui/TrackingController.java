package sk.upjs.ics.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import sk.upjs.ics.Factory;
import sk.upjs.ics.MainLayoutController;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.devices.DeviceDao;
import sk.upjs.ics.orders.Order;
import sk.upjs.ics.orders.OrderDao;

import java.time.LocalDate;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Uvodna verejna obrazovka: sledovanie stavu zakazky cez tracking_code bez prihlasenia.
 */
public class TrackingController {

    private final OrderDao orderDao = Factory.INSTANCE.getOrderDao();
    private final DeviceDao deviceDao = Factory.INSTANCE.getDeviceDao();

    private MainLayoutController mainLayoutController;

    @FXML
    private TextField trackingCodeField;
    @FXML
    private Label feedbackLabel;
    @FXML
    private Label sampleCodesLabel;
    @FXML
    private VBox resultCard;
    @FXML
    private VBox ctaCard;
    @FXML
    private Label statusBadgeLabel;
    @FXML
    private Label codeValueLabel;
    @FXML
    private Label deviceValueLabel;
    @FXML
    private Label serviceTypeValueLabel;
    @FXML
    private Label problemValueLabel;
    @FXML
    private Label createdValueLabel;
    @FXML
    private Label repairedValueLabel;
    @FXML
    private Label completedValueLabel;
    @FXML
    private Label priceValueLabel;

    public void setMainLayoutController(MainLayoutController mainLayoutController) {
        this.mainLayoutController = mainLayoutController;
    }

    @FXML
    void initialize() {
        boolean loggedIn = SessionContext.INSTANCE.isLoggedIn();
        ctaCard.setVisible(!loggedIn);
        ctaCard.setManaged(!loggedIn);

        // pre pohodlne testovanie zobrazime par aktualnych kodov z DB
        var sampleCodes = orderDao.findAll().stream()
                .limit(3)
                .map(Order::trackingCode)
                .collect(Collectors.joining("  |  "));
        if (!sampleCodes.isBlank()) {
            sampleCodesLabel.setText(SessionContext.INSTANCE.text("tracking.demoCodes") + " " + sampleCodes);
        } else {
            sampleCodesLabel.setVisible(false);
            sampleCodesLabel.setManaged(false);
        }

        // pri prepnuti jazyka zachovame naposledy vyhladanu zakazku otvorenu
        String savedCode = SessionContext.INSTANCE.getLastTrackedCode();
        if (savedCode != null && !savedCode.isBlank()) {
            trackingCodeField.setText(savedCode);
            onSearchClicked();
        }
    }

    @FXML
    void onSearchClicked() {
        var context = SessionContext.INSTANCE;
        String code = trackingCodeField.getText() == null ? "" : trackingCodeField.getText().trim();

        if (code.isBlank()) {
            context.setLastTrackedCode(null);
            showError(context.text("tracking.enterCode"));
            return;
        }

        try {
            var order = orderDao.findByTrackingCode(code);
            context.setLastTrackedCode(order.trackingCode());
            hideError();
            displayOrder(order);
        } catch (NotFoundException e) {
            context.setLastTrackedCode(null);
            resultCard.setVisible(false);
            resultCard.setManaged(false);
            showError(context.text("tracking.notFound"));
        }
    }

    private void displayOrder(Order order) {
        var context = SessionContext.INSTANCE;
        statusBadgeLabel.setText(context.translateStatus(order.orderStatus()));
        statusBadgeLabel.getStyleClass().removeAll(SessionContext.STATUS_CSS_CLASSES);
        String statusClass = SessionContext.statusCssClass(order.orderStatus());
        if (!statusClass.isEmpty()) {
            statusBadgeLabel.getStyleClass().add(statusClass);
        }
        codeValueLabel.setText(order.trackingCode());
        serviceTypeValueLabel.setText(context.translateServiceType(order.typeOfService()));
        problemValueLabel.setText(order.descriptionOfProblem() == null ? "-" : order.descriptionOfProblem());
        createdValueLabel.setText(formatDate(order.dateOfCreation()));
        repairedValueLabel.setText(formatDate(order.dateOfRepair()));
        completedValueLabel.setText(formatDate(order.dateOfCompletion()));
        priceValueLabel.setText(order.price() == null
                ? context.text("tracking.pricePending")
                : String.format(Locale.US, "%.2f EUR", order.price()));

        try {
            var device = deviceDao.findById(order.deviceId());
            var typeName = deviceDao.findAllDeviceTypes().getOrDefault(device.typeOfDevice(), "");
            deviceValueLabel.setText(device.brand() + " " + device.model()
                    + (typeName.isBlank() ? "" : " (" + typeName + ")")
                    + " [" + device.productNumber() + "]");
        } catch (NotFoundException e) {
            deviceValueLabel.setText("#" + order.deviceId());
        }

        resultCard.setVisible(true);
        resultCard.setManaged(true);
    }

    private static String formatDate(LocalDate date) {
        return date == null ? SessionContext.INSTANCE.text("tracking.datePending") : date.toString();
    }

    private void showError(String message) {
        feedbackLabel.setText(message);
        feedbackLabel.setVisible(true);
        feedbackLabel.setManaged(true);
    }

    private void hideError() {
        feedbackLabel.setVisible(false);
        feedbackLabel.setManaged(false);
    }

    @FXML
    void onOpenLoginClicked() {
        if (mainLayoutController != null) {
            mainLayoutController.onLoginClicked();
        }
    }

    @FXML
    void onOpenRegisterClicked() {
        if (mainLayoutController != null) {
            mainLayoutController.onRegisterClicked();
        }
    }
}
