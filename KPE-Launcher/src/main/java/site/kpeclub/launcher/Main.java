package site.kpeclub.launcher;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import site.kpeclub.launcher.ui.MainController;
import site.kpeclub.launcher.ui.SplashScreen;
import site.kpeclub.launcher.util.ThemeManager;

public class Main extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        stage.initStyle(StageStyle.UNDECORATED);

        // 1. Loading screen: shown IMMEDIATELY, before main.fxml is parsed.
        final long minSplashMs = 1200; // short splash to avoid burning startup CPU once UI is ready
        // Set again right after stage.show(), so the minimum is counted from when the splash is on screen.
        final long[] splashShownAt = { System.nanoTime() }; // nanoTime: not affected by clock changes
        final SplashScreen splash = new SplashScreen(site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION);
        final StackPane host = new StackPane(splash.node());
        host.setStyle("-fx-background-color: #0d0d10;");

        Scene scene = new Scene(host, 1280, 720);
        scene.setFill(Color.web("#0d0d10"));
        ThemeManager.apply(scene);

        try {
            var iconUrl = getClass().getResource("/images/icon.jpg");
            if (iconUrl != null) {
                stage.getIcons().add(new Image(iconUrl.toExternalForm()));
            }
        } catch (Exception e) {
            System.err.println("Could not load window icon: " + e.getMessage());
        }

        stage.setTitle("KPE Launcher v" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION);
        stage.setScene(scene);
        stage.setMinWidth(860);
        stage.setMinHeight(540);

        splash.start();
        stage.show();
        // When the player starts the launcher again, bring THIS window to the front (also if it is minimized or hidden).
        site.kpeclub.launcher.util.SingleInstance.setOnShowRequest(() -> {
            stage.show();
            stage.setIconified(false);
            stage.setAlwaysOnTop(true);   // on and off again: the reliable way to raise a window on Windows
            stage.toFront();
            stage.setAlwaysOnTop(false);
            stage.requestFocus();
        });
        splashShownAt[0] = System.nanoTime();

        // 2. Give the splash a moment to paint, then load the real UI underneath it.
        PauseTransition firstPaint = new PauseTransition(Duration.millis(60));
        firstPaint.setOnFinished(ev -> {
            try {
                splash.setStatus("Loading interface...");
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
                Parent root = loader.load();
                host.getChildren().add(0, root); // real UI below, splash stays on top
                // Low CPU: a hidden UI is not drawn, so the launcher does not render a full window
                // behind the splash. It is shown again just before the splash fades out.
                root.setVisible(false);
                splash.setStatus("Preparing...");
                Runnable showUiAndFade = () -> {
                    if (splash.isClosing()) return; // error screen or already fading: leave it alone
                    root.setVisible(true);
                    splash.closeWithFade(null);
                };

                // Hide the splash when startup is done, but not before minSplashMs have passed,
                // and never leave it stuck: hard limit of minSplashMs + 7 seconds after the UI was loaded.
                Runnable hideSplash = () -> {
                    long elapsedMs = (System.nanoTime() - splashShownAt[0]) / 1_000_000L;
                    long wait = Math.max(0, minSplashMs - elapsedMs);
                    PauseTransition minShow = new PauseTransition(Duration.millis(wait));
                    minShow.setOnFinished(e2 -> showUiAndFade.run());
                    minShow.play();
                };
                PauseTransition safety = new PauseTransition(Duration.millis(minSplashMs + 7000)); // always later than the minimum
                safety.setOnFinished(e3 -> showUiAndFade.run());
                safety.play();

                // Escape hatch: if startup is slow, a click on the splash skips it after the minimum time.
                splash.node().setOnMouseClicked(me -> {
                    if ((System.nanoTime() - splashShownAt[0]) / 1_000_000L >= minSplashMs) showUiAndFade.run();
                });

                MainController controller = loader.getController();
                if (controller != null) {
                    controller.setOnStartupFinished(hideSplash);
                    controller.bindStage(stage);
                    controller.hydrateAfterFirstPaint();
                } else {
                    hideSplash.run();
                }
            } catch (Throwable ex) {
                ex.printStackTrace();
                site.kpeclub.launcher.util.StartupLog.write("startup", ex);
                splash.showError("Could not start KPE Launcher.\nDetails were saved to:\n"
                        + site.kpeclub.launcher.util.StartupLog.file(), () -> {
                    Platform.exit();
                    System.exit(1);
                });
            }
        });
        firstPaint.play();
    }

    public static void main(String[] args) {
        site.kpeclub.launcher.util.RuntimeIntegrityGuard.verifyUntamperedRuntime();
        if (System.getProperty("java.net.preferIPv4Stack") == null) {
            System.setProperty("java.net.preferIPv4Stack", "true");
        }
        // Low-CPU rendering: cap JavaFX animation/rendering pulse to 30Hz instead of 60Hz
        if (System.getProperty("javafx.animation.pulse") == null) {
            System.setProperty("javafx.animation.pulse", "30");
        }
        if (System.getProperty("javafx.animation.fullspeed") == null) {
            System.setProperty("javafx.animation.fullspeed", "false");
        }
        // Only one launcher window at a time. A second start asks the first one to show itself, then exits.
        if (!site.kpeclub.launcher.util.SingleInstance.acquire()) {
            System.exit(0);
        }
        // Pre-warm: decrypting the saved-account vault spawns PowerShell (slow on old PCs). Do it now,
        // in parallel with JavaFX startup, so the UI finds it already cached.
        Thread vaultPrewarm = new Thread(() -> {
            try { site.kpeclub.launcher.auth.MicrosoftAuth.listSavedAccounts(); } catch (Throwable ignored) {}
        }, "kpe-vault-prewarm");
        vaultPrewarm.setDaemon(true);
        vaultPrewarm.start();
        launch(args);
    }
}
