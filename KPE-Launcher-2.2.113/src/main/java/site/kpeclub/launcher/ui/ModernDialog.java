package site.kpeclub.launcher.ui;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Effect;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Frameless, theme-aware modern modal dialog that replaces default JavaFX Alert popups.
 * Eliminates the native Windows title bar and legacy system icons in favor of a rounded,
 * dark/light theme-consistent card with vector badges, clear action labels, and subtle animations.
 */
public final class ModernDialog {

    public enum Tone {
        WARNING,
        DANGER,
        ERROR,
        INFO
    }

    private static final String SVG_WARNING =
            "M12 2L1 21h22L12 2zm0 4.5L19.53 19H4.47L12 6.5zM11 10v4h2v-4h-2zm0 6v2h2v-2h-2z";
    private static final String SVG_DANGER =
            "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z";
    private static final String SVG_ERROR =
            "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z";
    private static final String SVG_INFO =
            "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z";
    private static final String SVG_FOLDER =
            "M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z";

    private ModernDialog() {}

    /**
     * Shows a blocking modern confirmation dialog and returns true only if the user clicked the primary confirm button.
     */
    public static boolean showConfirm(Stage owner,
                                      Tone tone,
                                      String badgeText,
                                      String title,
                                      String headline,
                                      String message,
                                      String confirmText,
                                      String cancelText) {
        AtomicBoolean confirmed = new AtomicBoolean(false);
        Stage dialog = buildStage(owner, tone, badgeText, title, headline, message,
                confirmText, cancelText, null, confirmed, true);
        dialog.showAndWait();
        return confirmed.get();
    }

    /**
     * Shows a modern non-blocking error/crash dialog with an optional expandable monospace log viewer and Copy Log button.
     */
    public static void showErrorWithLog(Stage owner,
                                        String badgeText,
                                        String title,
                                        String headline,
                                        String message,
                                        String logContent) {
        AtomicBoolean dummy = new AtomicBoolean(false);
        Stage dialog = buildStage(owner, Tone.ERROR, badgeText, title, headline, message,
                "Close", null, logContent, dummy, false);
        dialog.show();
    }

    /**
     * Shows a frameless, theme-aware modern folder picker dialog.
     * Returns Optional.empty() if cancelled, Optional.of("") if Reset Default was clicked or saved blank,
     * or Optional.of(path) if a folder path was saved.
     */
    public static java.util.Optional<String> showFolderPicker(Stage owner,
                                                              String badgeText,
                                                              String title,
                                                              String placeholder,
                                                              String hint,
                                                              String initialPath,
                                                              java.io.File fallbackBrowseDir) {
        final java.util.concurrent.atomic.AtomicReference<String> result = new java.util.concurrent.atomic.AtomicReference<>(null);

        Stage dialog = new Stage(StageStyle.TRANSPARENT);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle(title != null ? title : "Custom Mods Folder");

        String toneClass = "kpe-dialog-info";

        Region accentStrip = new Region();
        accentStrip.setPrefHeight(3);
        accentStrip.setMinHeight(3);
        accentStrip.setMaxHeight(3);
        accentStrip.getStyleClass().addAll("kpe-dialog-accent-strip", toneClass);

        SVGPath iconSvg = new SVGPath();
        iconSvg.setContent(SVG_FOLDER);
        iconSvg.setScaleX(0.95);
        iconSvg.setScaleY(0.95);
        iconSvg.getStyleClass().addAll("kpe-dialog-icon-svg", toneClass);

        StackPane iconBadge = new StackPane(iconSvg);
        iconBadge.setMinSize(42, 42);
        iconBadge.setPrefSize(42, 42);
        iconBadge.setMaxSize(42, 42);
        iconBadge.getStyleClass().addAll("kpe-dialog-icon-badge", toneClass);

        VBox titleStack = new VBox(2);
        titleStack.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(titleStack, Priority.ALWAYS);

        if (badgeText != null && !badgeText.isBlank()) {
            Label eyebrow = new Label(badgeText.toUpperCase());
            eyebrow.getStyleClass().addAll("kpe-dialog-eyebrow", toneClass);
            titleStack.getChildren().add(eyebrow);
        }
        Label titleLabel = new Label(title != null ? title : "Custom Mods Folder");
        titleLabel.getStyleClass().add("kpe-dialog-title");
        titleLabel.setWrapText(true);
        titleStack.getChildren().add(titleLabel);

        Button closeBtn = new Button("✕");
        closeBtn.setFocusTraversable(false);
        closeBtn.getStyleClass().add("kpe-dialog-close-btn");
        closeBtn.setOnAction(e -> dialog.close());

        HBox header = new HBox(12, iconBadge, titleStack, closeBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("kpe-dialog-header");

        final double[] dragOffset = new double[2];
        header.setOnMousePressed(e -> {
            dragOffset[0] = e.getSceneX();
            dragOffset[1] = e.getSceneY();
        });
        header.setOnMouseDragged(e -> {
            dialog.setX(e.getScreenX() - dragOffset[0]);
            dialog.setY(e.getScreenY() - dragOffset[1]);
        });

        javafx.scene.control.TextField pathField = new javafx.scene.control.TextField(initialPath != null ? initialPath : "");
        pathField.setPromptText(placeholder != null ? placeholder : "");
        pathField.getStyleClass().add("res-field");
        pathField.setPrefHeight(36);
        HBox.setHgrow(pathField, Priority.ALWAYS);

        Button browseBtn = new Button("Browse...");
        browseBtn.getStyleClass().add("kpe-dialog-btn-ghost");
        browseBtn.setMinWidth(Region.USE_PREF_SIZE);
        browseBtn.setPrefHeight(36);
        browseBtn.setOnAction(ev -> {
            javafx.stage.DirectoryChooser chooser = new javafx.stage.DirectoryChooser();
            chooser.setTitle("Select Custom Mods Folder");
            try {
                java.io.File initDir = !pathField.getText().isBlank()
                        ? new java.io.File(pathField.getText().trim())
                        : fallbackBrowseDir;
                if (initDir != null && initDir.isDirectory()) {
                    chooser.setInitialDirectory(initDir);
                }
            } catch (Exception ignored) {
            }
            java.io.File picked = chooser.showDialog(dialog);
            if (picked != null) {
                pathField.setText(picked.getAbsolutePath());
            }
        });

        HBox inputRow = new HBox(8, pathField, browseBtn);
        inputRow.setAlignment(Pos.CENTER_LEFT);

        VBox body = new VBox(10, inputRow);
        body.getStyleClass().add("kpe-dialog-body");

        if (hint != null && !hint.isBlank()) {
            Label hintLabel = new Label(hint);
            hintLabel.setWrapText(true);
            hintLabel.getStyleClass().add("kpe-dialog-message");
            body.getChildren().add(hintLabel);
        }

        Button resetBtn = new Button("Reset Default");
        resetBtn.getStyleClass().add("kpe-dialog-btn-ghost");
        resetBtn.setMinWidth(Region.USE_PREF_SIZE);
        resetBtn.setOnAction(e -> {
            result.set("");
            dialog.close();
        });

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);

        Button cancelBtn = new Button("Cancel");
        cancelBtn.getStyleClass().add("kpe-dialog-btn-secondary");
        cancelBtn.setMinWidth(Region.USE_PREF_SIZE);
        cancelBtn.setCancelButton(true);
        cancelBtn.setOnAction(e -> dialog.close());

        Button saveBtn = new Button("Save");
        saveBtn.getStyleClass().addAll("kpe-dialog-btn-primary", toneClass);
        saveBtn.setMinWidth(Region.USE_PREF_SIZE);
        saveBtn.setDefaultButton(true);
        saveBtn.setOnAction(e -> {
            result.set(pathField.getText() == null ? "" : pathField.getText().trim());
            dialog.close();
        });

        pathField.setOnAction(e -> saveBtn.fire());

        HBox footer = new HBox(10, resetBtn, footerSpacer, cancelBtn, saveBtn);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.getStyleClass().add("kpe-dialog-footer");

        VBox cardInner = new VBox(0, accentStrip, header, body, footer);
        cardInner.getStyleClass().addAll("kpe-dialog-card", toneClass);
        cardInner.setPrefWidth(500);
        cardInner.setMaxWidth(500);

        Rectangle clip = new Rectangle();
        clip.setArcWidth(32);
        clip.setArcHeight(32);
        clip.widthProperty().bind(cardInner.widthProperty());
        clip.heightProperty().bind(cardInner.heightProperty());
        cardInner.setClip(clip);

        StackPane shadowWrap = new StackPane(cardInner);
        shadowWrap.getStyleClass().addAll("kpe-dialog-shell", toneClass);
        shadowWrap.setEffect(new DropShadow(javafx.scene.effect.BlurType.ONE_PASS_BOX, Color.rgb(0, 0, 0, 0.52), 16, 0.15, 0, 6));

        StackPane root = new StackPane(shadowWrap);
        root.setPadding(new Insets(26));
        root.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        if (owner != null && owner.getScene() != null && !owner.getScene().getStylesheets().isEmpty()) {
            scene.getStylesheets().addAll(owner.getScene().getStylesheets());
        } else {
            site.kpeclub.launcher.util.ThemeManager.apply(scene);
        }

        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                dialog.close();
                e.consume();
            }
        });

        dialog.setScene(scene);

        final Node ownerRoot = (owner != null && owner.getScene() != null) ? owner.getScene().getRoot() : null;
        final Effect previousOwnerEffect = ownerRoot != null ? ownerRoot.getEffect() : null;
        final boolean dimOwner = ownerRoot != null && previousOwnerEffect == null;

        dialog.setOnShown(e -> {
            centerOverOwner(dialog, owner);
            if (dimOwner) {
                ColorAdjust dim = new ColorAdjust();
                dim.setBrightness(-0.22);
                ownerRoot.setEffect(dim);
            }
            shadowWrap.setOpacity(0);
            shadowWrap.setScaleX(0.95);
            shadowWrap.setScaleY(0.95);
            FadeTransition fade = new FadeTransition(Duration.millis(140), shadowWrap);
            fade.setFromValue(0);
            fade.setToValue(1);
            ScaleTransition scale = new ScaleTransition(Duration.millis(140), shadowWrap);
            scale.setFromX(0.95);
            scale.setFromY(0.95);
            scale.setToX(1.0);
            scale.setToY(1.0);
            new ParallelTransition(fade, scale).play();
            pathField.requestFocus();
            pathField.positionCaret(pathField.getText().length());
        });

        dialog.setOnHidden(e -> {
            if (dimOwner) {
                ownerRoot.setEffect(previousOwnerEffect);
            }
        });

        dialog.showAndWait();
        return java.util.Optional.ofNullable(result.get());
    }

    private static Stage buildStage(Stage owner,
                                    Tone tone,
                                    String badgeText,
                                    String title,
                                    String headline,
                                    String message,
                                    String primaryText,
                                    String secondaryText,
                                    String expandableLog,
                                    AtomicBoolean confirmed,
                                    boolean modal) {
        Stage dialog = new Stage(StageStyle.TRANSPARENT);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.initModality(modal ? Modality.WINDOW_MODAL : Modality.NONE);
        dialog.setTitle(title != null ? title : "KPE Launcher");

        String toneClass = switch (tone) {
            case WARNING -> "kpe-dialog-warning";
            case DANGER -> "kpe-dialog-danger";
            case ERROR -> "kpe-dialog-error";
            case INFO -> "kpe-dialog-info";
        };

        // Top accent bar
        Region accentStrip = new Region();
        accentStrip.setPrefHeight(3);
        accentStrip.setMinHeight(3);
        accentStrip.setMaxHeight(3);
        accentStrip.getStyleClass().addAll("kpe-dialog-accent-strip", toneClass);

        // Vector icon badge
        SVGPath iconSvg = new SVGPath();
        iconSvg.setContent(switch (tone) {
            case WARNING -> SVG_WARNING;
            case DANGER -> SVG_DANGER;
            case ERROR -> SVG_ERROR;
            case INFO -> SVG_INFO;
        });
        iconSvg.setScaleX(0.95);
        iconSvg.setScaleY(0.95);
        iconSvg.getStyleClass().addAll("kpe-dialog-icon-svg", toneClass);

        StackPane iconBadge = new StackPane(iconSvg);
        iconBadge.setMinSize(42, 42);
        iconBadge.setPrefSize(42, 42);
        iconBadge.setMaxSize(42, 42);
        iconBadge.getStyleClass().addAll("kpe-dialog-icon-badge", toneClass);

        // Eyebrow badge + title
        VBox titleStack = new VBox(2);
        titleStack.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(titleStack, Priority.ALWAYS);

        if (badgeText != null && !badgeText.isBlank()) {
            Label eyebrow = new Label(badgeText.toUpperCase());
            eyebrow.getStyleClass().addAll("kpe-dialog-eyebrow", toneClass);
            titleStack.getChildren().add(eyebrow);
        }

        Label titleLabel = new Label(title != null ? title : "");
        titleLabel.getStyleClass().add("kpe-dialog-title");
        titleLabel.setWrapText(true);
        titleStack.getChildren().add(titleLabel);

        // Close button
        Button closeBtn = new Button("✕");
        closeBtn.setFocusTraversable(false);
        closeBtn.getStyleClass().add("kpe-dialog-close-btn");
        closeBtn.setOnAction(e -> dialog.close());

        HBox header = new HBox(12, iconBadge, titleStack, closeBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("kpe-dialog-header");

        // Drag support via header
        final double[] dragOffset = new double[2];
        header.setOnMousePressed(e -> {
            dragOffset[0] = e.getSceneX();
            dragOffset[1] = e.getSceneY();
        });
        header.setOnMouseDragged(e -> {
            dialog.setX(e.getScreenX() - dragOffset[0]);
            dialog.setY(e.getScreenY() - dragOffset[1]);
        });

        // Body
        VBox body = new VBox(8);
        body.getStyleClass().add("kpe-dialog-body");

        if (headline != null && !headline.isBlank()) {
            Label headlineLabel = new Label(headline);
            headlineLabel.setWrapText(true);
            headlineLabel.getStyleClass().add("kpe-dialog-headline");
            body.getChildren().add(headlineLabel);
        }

        if (message != null && !message.isBlank()) {
            Label messageLabel = new Label(message);
            messageLabel.setWrapText(true);
            messageLabel.getStyleClass().add("kpe-dialog-message");
            body.getChildren().add(messageLabel);
        }

        // Optional expandable log viewer (for crash dialogs)
        if (expandableLog != null && !expandableLog.isBlank()) {
            TextArea logArea = new TextArea(expandableLog);
            logArea.setEditable(false);
            logArea.setWrapText(false);
            logArea.setPrefRowCount(11);
            logArea.setVisible(false);
            logArea.setManaged(false);
            logArea.getStyleClass().add("kpe-dialog-log-area");

            Button toggleLogBtn = new Button("Show Crash Log");
            toggleLogBtn.getStyleClass().add("kpe-dialog-btn-ghost");
            toggleLogBtn.setOnAction(e -> {
                boolean next = !logArea.isVisible();
                logArea.setVisible(next);
                logArea.setManaged(next);
                toggleLogBtn.setText(next ? "Hide Crash Log" : "Show Crash Log");
                dialog.sizeToScene();
                centerOverOwner(dialog, owner);
            });

            Button copyLogBtn = new Button("Copy Log");
            copyLogBtn.getStyleClass().add("kpe-dialog-btn-ghost");
            copyLogBtn.setOnAction(e -> {
                ClipboardContent content = new ClipboardContent();
                content.putString(expandableLog);
                Clipboard.getSystemClipboard().setContent(content);
                copyLogBtn.setText("Copied!");
            });

            HBox logControls = new HBox(8, toggleLogBtn, copyLogBtn);
            logControls.setAlignment(Pos.CENTER_LEFT);
            logControls.setPadding(new Insets(4, 0, 0, 0));

            body.getChildren().addAll(logControls, logArea);
        }

        // Footer buttons
        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.getStyleClass().add("kpe-dialog-footer");

        Button secondaryBtn = null;
        if (secondaryText != null && !secondaryText.isBlank()) {
            secondaryBtn = new Button(secondaryText);
            secondaryBtn.getStyleClass().add("kpe-dialog-btn-secondary");
            secondaryBtn.setCancelButton(true);
            secondaryBtn.setOnAction(e -> {
                confirmed.set(false);
                dialog.close();
            });
            footer.getChildren().add(secondaryBtn);
        }

        Button primaryBtn = new Button(primaryText != null && !primaryText.isBlank() ? primaryText : "OK");
        primaryBtn.getStyleClass().addAll("kpe-dialog-btn-primary", toneClass);
        primaryBtn.setDefaultButton(tone != Tone.DANGER);
        primaryBtn.setOnAction(e -> {
            confirmed.set(true);
            dialog.close();
        });
        footer.getChildren().add(primaryBtn);

        // Card container with clean rounded clip so the top accent bar respects rounded corners
        VBox cardInner = new VBox(0, accentStrip, header, body, footer);
        cardInner.getStyleClass().addAll("kpe-dialog-card", toneClass);
        double cardWidth = (expandableLog != null && !expandableLog.isBlank()) ? 540 : 450;
        cardInner.setPrefWidth(cardWidth);
        cardInner.setMaxWidth(cardWidth);

        Rectangle clip = new Rectangle();
        clip.setArcWidth(32);
        clip.setArcHeight(32);
        clip.widthProperty().bind(cardInner.widthProperty());
        clip.heightProperty().bind(cardInner.heightProperty());
        cardInner.setClip(clip);

        // Outer border + shadow wrapper (unclipped so drop shadow renders cleanly)
        StackPane shadowWrap = new StackPane(cardInner);
        shadowWrap.getStyleClass().addAll("kpe-dialog-shell", toneClass);
        shadowWrap.setEffect(new DropShadow(javafx.scene.effect.BlurType.ONE_PASS_BOX, Color.rgb(0, 0, 0, 0.52), 16, 0.15, 0, 6));

        StackPane root = new StackPane(shadowWrap);
        root.setPadding(new Insets(26));
        root.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);

        // Inherit active launcher theme stylesheets (Dark / Light + Base)
        if (owner != null && owner.getScene() != null && !owner.getScene().getStylesheets().isEmpty()) {
            List<String> sheets = owner.getScene().getStylesheets();
            scene.getStylesheets().addAll(sheets);
        } else {
            site.kpeclub.launcher.util.ThemeManager.apply(scene);
        }

        // Escape key closes cleanly
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                confirmed.set(false);
                dialog.close();
                e.consume();
            }
        });

        dialog.setScene(scene);

        // Subtle owner dim while modal is shown
        final Node ownerRoot = (owner != null && owner.getScene() != null) ? owner.getScene().getRoot() : null;
        final Effect previousOwnerEffect = ownerRoot != null ? ownerRoot.getEffect() : null;
        final boolean dimOwner = modal && ownerRoot != null && previousOwnerEffect == null;

        final Button focusTarget = (tone == Tone.DANGER && secondaryBtn != null) ? secondaryBtn : primaryBtn;

        dialog.setOnShown(e -> {
            centerOverOwner(dialog, owner);
            if (dimOwner) {
                ColorAdjust dim = new ColorAdjust();
                dim.setBrightness(-0.22);
                ownerRoot.setEffect(dim);
            }
            shadowWrap.setOpacity(0);
            shadowWrap.setScaleX(0.95);
            shadowWrap.setScaleY(0.95);
            FadeTransition fade = new FadeTransition(Duration.millis(140), shadowWrap);
            fade.setFromValue(0);
            fade.setToValue(1);
            ScaleTransition scale = new ScaleTransition(Duration.millis(140), shadowWrap);
            scale.setFromX(0.95);
            scale.setFromY(0.95);
            scale.setToX(1.0);
            scale.setToY(1.0);
            new ParallelTransition(fade, scale).play();
            focusTarget.requestFocus();
        });

        dialog.setOnHidden(e -> {
            if (dimOwner) {
                ownerRoot.setEffect(previousOwnerEffect);
            }
        });

        return dialog;
    }

    private static void centerOverOwner(Stage dialog, Stage owner) {
        if (owner == null || !owner.isShowing()) return;
        double w = dialog.getWidth();
        double h = dialog.getHeight();
        if (w <= 0 || h <= 0) return;
        dialog.setX(owner.getX() + (owner.getWidth() - w) / 2.0);
        dialog.setY(owner.getY() + (owner.getHeight() - h) / 2.0);
    }
}
