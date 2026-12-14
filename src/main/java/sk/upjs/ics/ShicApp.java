package sk.upjs.ics;

import com.zaxxer.hikari.pool.HikariPool;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import sk.upjs.ics.ui.SessionContext;

import java.io.IOException;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Hlavna vstupna trieda JavaFX aplikacie SHIC.
 * Pri starte spusti DemoDataSeeder (len ak je DB prazdna), nastavi jazyk + temu
 * a zaregistruje globalny handler pre vypadok databazy za behu aplikacie.
 */
public class ShicApp extends Application {

    private static final Logger logger = LoggerFactory.getLogger(ShicApp.class);
    private static final String APP_ICON_PATH = "/sk/upjs/ics/shic-icon.png";
    private static final AtomicBoolean errorAlertOpen = new AtomicBoolean(false);
    private static Stage primaryStage;
    private static Image appIcon;

    @Override
    public void start(Stage stage) throws Exception {
        primaryStage = stage;
        applyAppIcon(stage);

        // globalny zachytavac neocekavanych vynimiek na JavaFX vlakne (najma vypadok DB za behu)
        Thread.currentThread().setUncaughtExceptionHandler((thread, throwable) ->
                handleUncaughtUiException(throwable));

        // pri prvom spusteni nad prazdnou DB vytvori 4 demo ucty a ukazkove zakazky
        try {
            DemoDataSeeder.seedIfEmpty();
        } catch (Exception e) {
            logger.error("Failed to connect to database during startup", e);
            var context = SessionContext.INSTANCE;
            var alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(context.text("error.db.title"));
            alert.setHeaderText(context.text("error.db.header"));
            alert.setContentText(context.text("error.db.body"));
            alert.showAndWait();
            Platform.exit();
            return;
        }

        stage.setMinWidth(860);
        stage.setMinHeight(580);
        loadMainLayout("tracking");
        stage.show();
    }

    private static void handleUncaughtUiException(Throwable throwable) {
        boolean dbError = isDatabaseError(throwable);
        if (dbError) {
            logger.error("Database connection lost during runtime", throwable);
        } else {
            logger.error("Unhandled UI exception", throwable);
        }

        if (!errorAlertOpen.compareAndSet(false, true)) {
            return;
        }
        Platform.runLater(() -> {
            try {
                var context = SessionContext.INSTANCE;
                var alert = new Alert(Alert.AlertType.ERROR);
                if (dbError) {
                    alert.setTitle(context.text("error.db.title"));
                    alert.setHeaderText(context.text("error.db.lostHeader"));
                    alert.setContentText(context.text("error.db.lostBody"));
                } else {
                    alert.setTitle(context.text("app.title"));
                    alert.setHeaderText(context.text("error.generic"));
                    alert.setContentText(throwable == null || throwable.getMessage() == null
                            ? ""
                            : throwable.getMessage());
                }
                if (primaryStage != null && primaryStage.isShowing()) {
                    context.applyTheme(alert);
                }
                alert.showAndWait();
            } finally {
                errorAlertOpen.set(false);
            }
        });
    }

    private static boolean isDatabaseError(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth < 15) {
            if (current instanceof DataAccessException
                    || current instanceof SQLException
                    || current instanceof HikariPool.PoolInitializationException) {
                return true;
            }
            current = current.getCause();
            depth++;
        }
        return false;
    }

    /**
     * Znovu nacita hlavnu scenu s aktualnym ResourceBundle a CSS temou (prepnutie jazyka bez restartu).
     */
    public static void loadMainLayout(String initialView) throws IOException {
        var context = SessionContext.INSTANCE;
        var loader = new FXMLLoader(
                ShicApp.class.getResource("/sk/upjs/ics/ui/ShicApp.fxml"),
                context.getBundle()
        );
        Parent rootPane = loader.load();
        MainLayoutController controller = loader.getController();
        controller.showNamedView(initialView);

        if (primaryStage.getScene() == null) {
            var scene = new Scene(rootPane, 1220, 740);
            context.applyTheme(scene);
            primaryStage.setScene(scene);
        } else {
            primaryStage.getScene().setRoot(rootPane);
            context.applyTheme(primaryStage.getScene());
        }
        primaryStage.setTitle(context.text("app.title"));
    }

    public static Stage getPrimaryStage() {
        return primaryStage;
    }

    /**
     * Nastavi ikonu aplikacie SHIC do zahlavia okna (hlavneho aj modalnych okien).
     */
    public static void applyAppIcon(Stage stage) {
        if (stage == null) {
            return;
        }
        if (appIcon == null) {
            var stream = ShicApp.class.getResourceAsStream(APP_ICON_PATH);
            if (stream != null) {
                appIcon = new Image(stream);
            }
        }
        if (appIcon != null) {
            stage.getIcons().setAll(appIcon);
        }
    }

    @Override
    public void stop() {
        // korektne zatvorenie HikariCP connection poolu pri ukonceni aplikacie
        Factory.INSTANCE.closeDataSource();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
