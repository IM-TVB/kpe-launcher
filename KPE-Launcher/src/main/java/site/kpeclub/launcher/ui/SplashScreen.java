package site.kpeclub.launcher.ui;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/**
 * Dark loading screen shown while the launcher starts. It sits on top of the real UI and
 * fades out once the launcher is ready (see Main). All colors are inline so it looks right
 * even before the stylesheet is applied.
 */
public final class SplashScreen {

    private static final double BAR_WIDTH = 220;

    private final StackPane root = new StackPane();
    private final Label statusLabel = new Label("Starting...");
    private final Region thumb = new Region();
    private Timeline barAnimation;
    private boolean closing = false;
    private final VBox box = new VBox(14);
    private StackPane barTrack;

    public SplashScreen(String version) {
        root.setStyle("-fx-background-color: #0d0d10;");

        box.setAlignment(Pos.CENTER);
        box.setMouseTransparent(true);

        // Logo (rounded). If the image is missing we simply skip it.
        try {
            var url = SplashScreen.class.getResource("/images/icon.jpg");
            if (url != null) {
                ImageView logo = new ImageView(new Image(url.toExternalForm(), 96, 96, true, true));
                logo.setFitWidth(88);
                logo.setFitHeight(88);
                logo.setPreserveRatio(true);
                Rectangle clip = new Rectangle(88, 88);
                clip.setArcWidth(22);
                clip.setArcHeight(22);
                logo.setClip(clip);
                box.getChildren().add(logo);
            }
        } catch (Exception ignored) {
            // no logo, still fine
        }

        Label title = new Label("KPE Launcher");
        title.setStyle("-fx-text-fill: #f3f4f6; -fx-font-size: 22px; -fx-font-weight: bold;");
        Label ver = new Label("v" + version);
        ver.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 12px;");

        // Indeterminate bar: a blue/teal thumb that slides inside a dark track.
        StackPane track = new StackPane(thumb);
        barTrack = track;
        track.setAlignment(Pos.CENTER_LEFT);
        track.setMinSize(BAR_WIDTH, 4);
        track.setPrefSize(BAR_WIDTH, 4);
        track.setMaxSize(BAR_WIDTH, 4);
        track.setStyle("-fx-background-color: #1f2430; -fx-background-radius: 2;");
        Rectangle trackClip = new Rectangle(BAR_WIDTH, 4);
        trackClip.setArcWidth(4);
        trackClip.setArcHeight(4);
        track.setClip(trackClip);
        thumb.setMinSize(70, 4);
        thumb.setPrefSize(70, 4);
        thumb.setMaxSize(70, 4);
        thumb.setStyle("-fx-background-color: linear-gradient(to right, #2563eb, #38bdf8); -fx-background-radius: 2;");

        statusLabel.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12px;");

        VBox.setMargin(track, new javafx.geometry.Insets(14, 0, 0, 0));
        box.getChildren().addAll(title, ver, track, statusLabel);
        root.getChildren().add(box);
    }

    public StackPane node() {
        return root;
    }

    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    public void start() {
        // Low CPU: the thumb jumps in 10 steps (140 ms apart, ~7 redraws per second) instead of
        // moving smoothly (60 redraws per second). Nothing else on this screen is animated.
        final int steps = 10;
        final double from = -70;
        final double stepPx = (BAR_WIDTH + 70) / steps;
        thumb.setTranslateX(from);
        barAnimation = new Timeline();
        for (int i = 0; i <= steps; i++) {
            barAnimation.getKeyFrames().add(new KeyFrame(Duration.millis(i * 140L),
                    new KeyValue(thumb.translateXProperty(), from + i * stepPx, Interpolator.DISCRETE)));
        }
        barAnimation.setCycleCount(Animation.INDEFINITE);
        barAnimation.play();
    }

    /** True once the splash is fading out, or is showing an error. */
    public boolean isClosing() {
        return closing;
    }

    /**
     * Shows a startup error and a Close button. The splash stays on screen (nothing hides it
     * afterwards) so the problem is never hidden behind a half-loaded window.
     */
    public void showError(String message, Runnable onClose) {
        closing = true; // nothing else may fade this screen away now
        if (barAnimation != null) barAnimation.stop();
        if (barTrack != null) { barTrack.setVisible(false); barTrack.setManaged(false); }
        statusLabel.setText(message);
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(440);
        statusLabel.setStyle("-fx-text-fill: #f87171; -fx-font-size: 12px; -fx-text-alignment: center;");
        javafx.scene.control.Button close = new javafx.scene.control.Button("Close launcher");
        close.setStyle("-fx-background-color: #1f2937; -fx-text-fill: #f3f4f6; -fx-background-radius: 8;"
                + " -fx-padding: 8 18 8 18; -fx-cursor: hand;");
        close.setOnAction(e -> onClose.run());
        box.setMouseTransparent(false);
        box.getChildren().add(close);
        root.setOpacity(1.0);
        root.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ESCAPE) onClose.run();
        });
        close.requestFocus();
    }

    /** Fades the splash out and removes it from the scene. Safe to call more than once. */
    public void closeWithFade(Runnable afterRemoved) {
        if (closing) return;
        closing = true;
        if (barAnimation != null) barAnimation.stop();
        FadeTransition fade = new FadeTransition(Duration.millis(180), root);
        fade.setFromValue(1.0);
        fade.setToValue(0.0);
        fade.setOnFinished(e -> {
            if (barAnimation != null) barAnimation.stop();
            if (root.getParent() instanceof javafx.scene.layout.Pane p) {
                p.getChildren().remove(root);
            }
            if (afterRemoved != null) afterRemoved.run();
        });
        fade.play();
    }
}
