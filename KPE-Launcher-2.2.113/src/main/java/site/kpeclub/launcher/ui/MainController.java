package site.kpeclub.launcher.ui;

import com.google.gson.JsonObject;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import site.kpeclub.launcher.auth.MicrosoftAuth;
import site.kpeclub.launcher.auth.MicrosoftAuth.MinecraftSession;
import site.kpeclub.launcher.download.FabricInstaller;
import site.kpeclub.launcher.download.GameDownloader;
import site.kpeclub.launcher.download.VersionManifest;
import site.kpeclub.launcher.download.VersionManifest.VersionEntry;
import site.kpeclub.launcher.launch.GameLauncher;
import site.kpeclub.launcher.launch.JavaChoice;
import site.kpeclub.launcher.util.PlatformInfo;
import site.kpeclub.launcher.model.LauncherSettings;
import site.kpeclub.launcher.util.LauncherConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MainController {

    @FXML private javafx.scene.layout.BorderPane rootBorderPane;
    @FXML private javafx.scene.layout.HBox customHeaderBar;
    @FXML private Button headerSidebarToggleButton;
    @FXML private javafx.scene.layout.StackPane headerLogoDot;
    @FXML private Label headerVersionBadge;
    @FXML private Button headerQuickStyleButton;
    @FXML private javafx.scene.layout.HBox windowControlsBox;
    @FXML private Button windowMinButton;
    @FXML private Button windowMaxButton;
    @FXML private Button windowCloseButton;
    @FXML private ComboBox<String> headerStyleComboBox;
    @FXML private ColorPicker headerColorPicker;
    @FXML private ComboBox<String> windowButtonStyleComboBox;
    @FXML private javafx.scene.layout.HBox headerSwatchesRow;
    @FXML private javafx.scene.layout.VBox sidebarPane;
    @FXML private javafx.scene.layout.HBox sidebarBrandRow;
    @FXML private javafx.scene.layout.VBox sidebarBrandTextBox;
    @FXML private Label sidebarVersionLabel;
    @FXML private javafx.scene.layout.HBox floatingSidebarBar;
    @FXML private Button floatingShowSidebarButton;
    @FXML private Button floatingAccountButton;
    @FXML private javafx.scene.layout.VBox accountBlock;
    @FXML private javafx.scene.layout.HBox accountBlockRow;
    @FXML private javafx.scene.layout.VBox accountTextBox;
    @FXML private Label accountChevronLabel;
    @FXML private javafx.scene.layout.StackPane avatarContainer;
    @FXML private Label accountLabel;
    @FXML private Label accountStatusLabel;
    @FXML private Label launchAccountHintLabel;
    @FXML private javafx.scene.layout.VBox fabricLoaderBox;
    @FXML private Label loaderVersionHeaderLabel;
    private TextField usernameField = new TextField();
    @FXML private ToggleButton navHomeButton;
    @FXML private ToggleButton navPlayButton;
    @FXML private ToggleButton navWhatsNewButton;
    @FXML private ToggleButton navSettingsButton;
    @FXML private ToggleButton navInstallationsButton;
    @FXML private ToggleButton navModpacksButton;
    @FXML private ToggleButton navBrowseModsButton;
    @FXML private ToggleButton navResourcePacksButton;
    @FXML private ToggleButton navCapesButton;
    @FXML private javafx.scene.layout.BorderPane playView;
    @FXML private javafx.scene.layout.StackPane heroBannerPane;
    @FXML private javafx.scene.layout.StackPane heroBannerOverlay;
    @FXML private javafx.scene.layout.VBox playCard;
    @FXML private javafx.scene.layout.HBox playControlsRow;
    @FXML private javafx.scene.layout.HBox playStatusRow;
    @FXML private ScrollPane settingsView;
    @FXML private Slider ramSlider;
    @FXML private Label ramValueLabel;
    @FXML private Label ramHintLabel;
    @FXML private Button ramAutoButton;
    @FXML private CheckBox showSnapshotsCheckBox;
    @FXML private CheckBox showOldVersionsCheckBox;
    @FXML private Label systemInfoLabel;
    @FXML private TextField javaPathField;
    @FXML private Button browseJavaButton;
    @FXML private Button clearJavaButton;
    @FXML private TextField extraJvmField;
    @FXML private CheckBox fpsBoostCheckBox;
    @FXML private Label performanceHeadingLabel;
    @FXML private CheckBox driverBypassCheckBox;
    @FXML private Button installFpsModsButton;
    @FXML private Button lowGraphicsButton;
    @FXML private Button importMesaButton;
    @FXML private Label fpsHintLabel;
    @FXML private javafx.scene.layout.VBox installationsView;
    @FXML private ScrollPane installationsScrollPane;
    @FXML private javafx.scene.layout.VBox installationsListBox;
    @FXML private Button refreshInstallationsButton;
    @FXML private Button refreshHomeButton;
    @FXML private Label installationsFolderLabel;
    @FXML private javafx.scene.layout.VBox modpacksView;
    @FXML private ToggleButton modpackBrowseTabBtn;
    @FXML private ToggleButton modpackInstalledTabBtn;
    @FXML private javafx.scene.layout.VBox modpackBrowsePane;
    @FXML private javafx.scene.layout.VBox modpackInstalledPane;
    @FXML private TextField modpackSearchField;
    @FXML private Button modpackSearchButton;
    @FXML private javafx.scene.layout.HBox modpackCategoryBox;
    @FXML private ComboBox<String> modpackLoaderComboBox;
    @FXML private CheckBox modpackMatchMcCheckBox;
    @FXML private Label modpackSearchStatusLabel;
    @FXML private ScrollPane modpackBrowseScrollPane;
    @FXML private javafx.scene.layout.VBox modpackSearchResultsBox;
    @FXML private ScrollPane modpacksScrollPane;
    @FXML private javafx.scene.layout.VBox modpacksListBox;
    @FXML private Button importModpackButton;
    @FXML private ProgressBar modpackImportProgress;
    @FXML private Label modpackImportStatusLabel;
    private String modpackCategory = null;
    private boolean modpackBrowseLoadedOnce = false;
    private int modpackSearchGeneration = 0;
    @FXML private javafx.scene.layout.VBox browseModsView;
    @FXML private ScrollPane browseModsScrollPane;
    @FXML private javafx.scene.layout.HBox quickScrollBar;
    @FXML private Button quickScrollUpButton;
    @FXML private Button quickScrollDownButton;
    @FXML private Label browseModsContextLabel;
    @FXML private javafx.scene.layout.HBox customModsFolderBar;
    @FXML private Label customModsFolderLabel;
    @FXML private Button changeModsFolderButton;
    @FXML private Button openModsFolderButton;
    @FXML private Button resetModsFolderButton;
    @FXML private TextField modSearchField;
    @FXML private Button modSearchButton;
    @FXML private javafx.scene.layout.VBox modSearchResultsBox;
    @FXML private Label modSearchStatusLabel;
    @FXML private javafx.scene.layout.HBox modCategoryBox;
    @FXML private javafx.scene.layout.HBox modFabricBanner;
    @FXML private Button modFabricDismissButton;
    private boolean modFabricBannerDismissed = false;
    @FXML private Button modFabricButton;
    @FXML private javafx.scene.layout.VBox resourcePacksView;
    @FXML private javafx.scene.layout.VBox capesView;
    @FXML private javafx.scene.control.ScrollPane capesScrollPane;
    @FXML private Label capesEquippedLabel;
    @FXML private javafx.scene.image.ImageView capesPreviewImage;
    @FXML private Label capesPreviewTitleLabel;
    @FXML private Label capesPreviewSubLabel;
    @FXML private javafx.scene.layout.FlowPane capesAnimGalleryPane;
    @FXML private javafx.scene.layout.FlowPane capesGalleryPane;
    private javafx.animation.Timeline capesAnimTimeline;
    @FXML private ScrollPane resourcePacksScrollPane;
    @FXML private Label resourcePacksContextLabel;
    @FXML private TextField resourcePackSearchField;
    @FXML private Button resourcePackSearchButton;
    @FXML private javafx.scene.layout.HBox resourcePackCategoryBox;
    @FXML private Label resourcePackSearchStatusLabel;
    @FXML private javafx.scene.layout.VBox resourcePackSearchResultsBox;
    @FXML private Button importResourcePackButton;
    @FXML private Button openResourcePacksFolderButton;
    @FXML private CheckBox keepOpenCheckBox;
    @FXML private ComboBox<String> themeComboBox;
    @FXML private javafx.scene.layout.StackPane wallpaperPreviewPane;
    @FXML private javafx.scene.layout.StackPane wallpaperPreviewOverlay;
    @FXML private Label wallpaperStatusLabel;
    @FXML private Button changeWallpaperButton;
    @FXML private Button resetWallpaperButton;
    @FXML private Slider bannerBrightnessSlider;
    @FXML private Label bannerBrightnessValueLabel;
    @FXML private ComboBox<String> uninstallDataComboBox;
    @FXML private Label updateStatusLabel;
    @FXML private Button checkUpdateButton;
    @FXML private Button applyLocalUpdateButton;
    @FXML private ComboBox<String> versionComboBox;
    @FXML private ComboBox<String> modLoaderComboBox;
    @FXML private ComboBox<String> fabricLoaderVersionComboBox;
    @FXML private TextField widthField;
    @FXML private TextField heightField;
    @FXML private Button playButton;
    @FXML private javafx.scene.layout.HBox consoleBarRow;
    @FXML private javafx.scene.layout.StackPane pojavTaskDrawer;
    @FXML private javafx.scene.layout.Region bottomProgressFill;
    @FXML private javafx.scene.layout.Region bottomProgressTopLine;
    @FXML private Label taskPhaseBadge;
    @FXML private Label taskSpeedSizeLabel;
    @FXML private Label taskPercentBadge;
    @FXML private Label installStateBadge;
    @FXML private ProgressBar downloadProgress;
    @FXML private Label progressDetailLabel;
    @FXML private Button cancelButton;
    @FXML private Label statusLabel;
    @FXML private Label consoleLabel;

    private long downloadSpeedSampleTimeMs = 0L;
    private double downloadSpeedSampleMb = 0.0;
    private double smoothedSpeedMbPerSec = 0.0;
    private double lastBottomProgressFraction = 0.0;
    private javafx.animation.Timeline bottomFillAnim;

    private MinecraftSession session; // null until logged in
    private boolean isOnlineSession = false; // true when signed in via Microsoft OAuth
    private Task<Void> currentDownloadTask; // tracked so Cancel can stop it
    private volatile Process runningGameProcess; // tracked so we can warn about launching a second instance
    private boolean suppressSelectionSave = false;
    private final List<String> allAvailableMcVersions = new ArrayList<>(); // prevents programmatic dropdown population from overwriting settings.json
    private boolean userChangedVersionSelection = false; // tracks explicit user picks during startup manifest loading
    private String preferredFabricLoaderVersion = null; // used when launching a specific modpack or installation
    private java.nio.file.Path activeModpackInstanceDir = null;

    private boolean hydrated = false;
    private Runnable onStartupFinished;

    /** Called once, on the FX thread, when the startup sequence has finished (used to hide the splash). */
    public void setOnStartupFinished(Runnable r) {
        this.onStartupFinished = r;
    }

    @FXML
    public void initialize() {
        Thread cleanup = new Thread(this::removeLeftoverClientMod, "kpe-mod-cleanup");
        cleanup.setDaemon(true);
        cleanup.start();
        // Phase 1 (Pterodactyl-style Instant Shell): configure lightweight shell controls and hide individual
        // items (opacity 0) so they cascade onto the screen one by one instead of popping in all at once.
        playButton.setDisable(true);
        versionComboBox.setPromptText("Loading versions...");
        modLoaderComboBox.getItems().addAll("Vanilla", "KPE Client", "Fabric", "Forge", "NeoForge", "OptiFine", "Quilt");
        setupComboBoxIcons();

        LauncherSettings initialSettings = LauncherConfig.loadSettings();
        String savedLoader = initialSettings.getLastSelectedModLoader();
        if (savedLoader != null && modLoaderComboBox.getItems().contains(savedLoader)) {
            modLoaderComboBox.getSelectionModel().select(savedLoader);
        } else {
            modLoaderComboBox.getSelectionModel().selectFirst();
        }

        ensureBannerClip(heroBannerPane, 0);
        ensureBannerClip(wallpaperPreviewPane, 10);
        setupBannerBrightnessSlider();

        if (accountBlock != null) {
            accountBlock.setOnMouseClicked(e -> showAccountSwitcherDialog());
            Tooltip.install(accountBlock, new Tooltip("Click to switch between Premium (Microsoft) and Cracked accounts"));
        }
        Tooltip.install(refreshHomeButton, new Tooltip("Refresh Minecraft versions"));
        refreshHomeButton.setOnAction(e -> {
            loadVersions();
            statusLabel.setText("Version list refreshed.");
            consoleLabel.setText("Version list refreshed.");
        });
        playButton.setOnAction(e -> handlePlay());
        cancelButton.setOnAction(e -> handleCancelDownload());
        if (modFabricDismissButton != null) {
            Tooltip.install(modFabricDismissButton, new Tooltip("Dismiss"));
            modFabricDismissButton.setOnAction(e -> {
                modFabricBannerDismissed = true;
                updateModsBanner();
            });
        }
        if (pojavTaskDrawer != null) {
            pojavTaskDrawer.widthProperty().addListener((obs, o, n) -> applyBottomProgressFill(lastBottomProgressFraction, false));
        }

        setupNav();
        setupSidebarToggle();
        setupCustomHeaderAndWindowControls();
        setupEasyMouseScrolling();

        // Prepare startup items at opacity 0 so hydrateAfterFirstPaint() reveals them one by one
        prepareStartupItemsForOneByOneReveal();
    }

    private void prepareNodeForSlide(javafx.scene.Node node, double offsetX, double offsetY) {
        if (node == null) return;
        node.setOpacity(0.0);
        node.setTranslateX(offsetX);
        node.setTranslateY(offsetY);
    }

    private void animateNodeReveal(javafx.scene.Node node, int durationMs) {
        if (node == null) return;
        javafx.animation.Interpolator spline = javafx.animation.Interpolator.SPLINE(0.22, 1.0, 0.36, 1.0);
        javafx.animation.Timeline tl = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.millis(durationMs),
                        new javafx.animation.KeyValue(node.opacityProperty(), 1.0, spline),
                        new javafx.animation.KeyValue(node.translateXProperty(), 0.0, spline),
                        new javafx.animation.KeyValue(node.translateYProperty(), 0.0, spline))
        );
        tl.play();
    }

    private void prepareStartupItemsForOneByOneReveal() {
        javafx.scene.Node[] sidebarItems = {
                sidebarBrandRow, accountBlock, navPlayButton, navInstallationsButton,
                navModpacksButton, navBrowseModsButton, navResourcePacksButton, navCapesButton, navSettingsButton, sidebarVersionLabel
        };
        for (javafx.scene.Node n : sidebarItems) {
            prepareNodeForSlide(n, -14.0, 0.0);
        }
        if (heroBannerPane != null) {
            heroBannerPane.setCache(true);
            heroBannerPane.setCacheHint(javafx.scene.CacheHint.SPEED);
        }
        prepareNodeForSlide(heroBannerPane, 0.0, 8.0);
        prepareNodeForSlide(playCard, 0.0, 12.0);
        if (playControlsRow != null) {
            for (javafx.scene.Node col : playControlsRow.getChildren()) {
                prepareNodeForSlide(col, 0.0, 10.0);
            }
        }
        prepareNodeForSlide(playStatusRow, 0.0, 6.0);
    }

    /**
     * Appends and animates nodes into a container strictly ONE BY ONE (stepMs apart)
     * so lists and cards never freeze the UI or pop in all at once.
     */
    private void appendNodesOneByOne(
            javafx.scene.layout.Pane container,
            java.util.List<java.util.function.Supplier<javafx.scene.Node>> factories,
            int stepMs,
            java.util.function.BooleanSupplier isCancelled) {
        if (container == null) return;
        container.getChildren().clear();
        if (factories == null || factories.isEmpty()) return;

        // Low-CPU batch mount: build all nodes and insert in ONE layout pass instead of
        // triggering N separate relayouts and N concurrent Timeline animations.
        java.util.List<javafx.scene.Node> built = new java.util.ArrayList<>(factories.size());
        for (var factory : factories) {
            if (isCancelled != null && isCancelled.getAsBoolean()) return;
            javafx.scene.Node item = factory.get();
            if (item != null) built.add(item);
        }
        container.getChildren().setAll(built);
    }

    /**
     * Phase 2 (One-by-One Staggered Item Loading): runs right after stage.show() displays the
     * themed window shell, mounting and animating each UI component and data source one by one.
     */
    public void hydrateAfterFirstPaint() {
        if (hydrated) return;
        hydrated = true;

        java.util.List<Runnable> steps = new java.util.ArrayList<>();

        // Step 1..8: Reveal Sidebar items one by one from top to bottom
        javafx.scene.Node[] sidebarItems = {
                sidebarBrandRow, accountBlock, navPlayButton, navInstallationsButton,
                navModpacksButton, navBrowseModsButton, navResourcePacksButton, navCapesButton, navSettingsButton, sidebarVersionLabel
        };
        for (javafx.scene.Node item : sidebarItems) {
            if (item != null) {
                steps.add(() -> animateNodeReveal(item, 165));
            }
        }

        // Step 9: Reveal Hero Banner frame and kick off async background wallpaper decode
        steps.add(() -> {
            animateNodeReveal(heroBannerPane, 190);
            loadHeroBannerImageAsync();
        });

        // Step 10: Reveal Play Card container
        steps.add(() -> animateNodeReveal(playCard, 170));

        // Step 11..14: Reveal each Play Bar column one by one (Minecraft Version -> Mod Loader -> Loader Version -> PLAY)
        if (playControlsRow != null) {
            for (javafx.scene.Node col : playControlsRow.getChildren()) {
                steps.add(() -> animateNodeReveal(col, 165));
            }
        }

        // Step 15: Reveal Play Status row & hydrate saved account session
        steps.add(() -> {
            animateNodeReveal(playStatusRow, 160);
            autoActivateTestModeIfSaved();
        });

        // Step 16: Hydrate Minecraft versions & Mod Loader builds asynchronously (debounced for 0ms arrow-key navigation)
        steps.add(() -> {
            modLoaderComboBox.getSelectionModel().selectedItemProperty().addListener((obs, old, val) -> {
                applyVersionWhitelistForLoader(val);
                updateFabricLoaderVersionVisibility();
                refreshComboBoxInstalledStyles();
                refreshCustomModsFolderBar();
                scheduleSaveSelectedVersionAndLoader();
            });
            versionComboBox.getSelectionModel().selectedItemProperty().addListener((obs, old, val) -> {
                if (!suppressSelectionSave && val != null) {
                    userChangedVersionSelection = true;
                }
                if (!"Vanilla".equals(modLoaderComboBox.getSelectionModel().getSelectedItem())) {
                    scheduleLoadFabricLoaderVersions();
                }
                refreshComboBoxInstalledStyles();
                refreshCustomModsFolderBar();
                scheduleSaveSelectedVersionAndLoader();
            });
            fabricLoaderVersionComboBox.getSelectionModel().selectedItemProperty().addListener((obs, old, val) -> {
                refreshComboBoxInstalledStyles();
                scheduleSaveSelectedVersionAndLoader();
            });
            updateFabricLoaderVersionVisibility();
            loadVersions();
        });

        // Step 17: Hydrate Settings controls & background hardware/update checks
        steps.add(() -> {
            loadResolutionSettings();
            loadKeepOpenSetting();
            keepOpenCheckBox.selectedProperty().addListener((obs, old, val) -> saveKeepOpenSetting());
            updateWallpaperStatusLabel();
            changeWallpaperButton.setOnAction(e -> handleChangeWallpaper());
            resetWallpaperButton.setOnAction(e -> handleResetWallpaper());
            setupThemeComboBox();
            setupUninstallDataComboBox();
            setupResolutionField(widthField, 1280, 320, 7680);
            setupResolutionField(heightField, 720, 240, 4320);
            usernameField.textProperty().addListener((obs, oldText, newText) -> onUsernameTextChanged(newText));
            usernameField.setOnAction(e -> commitUsernameField());
            usernameField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
                if (!isFocused) commitUsernameField();
            });
            setupAdvancedSettings();
            setupLauncherUpdater();
        });

        javafx.animation.Timeline cascade = new javafx.animation.Timeline();
        for (int i = 0; i < steps.size(); i++) {
            final Runnable r = steps.get(i);
            final int stepNo = i + 1;
            cascade.getKeyFrames().add(new javafx.animation.KeyFrame(
                    javafx.util.Duration.millis(10 + (i * 16)),
                    e -> {
                        try {
                            r.run();
                        } catch (Throwable t) {
                            // one broken step must not stop the others (or leave the splash waiting)
                            site.kpeclub.launcher.util.StartupLog.write("startup step " + stepNo, t);
                        }
                    }
            ));
        }
        cascade.setOnFinished(e -> {
            if (onStartupFinished != null) Platform.runLater(onStartupFinished);
        });
        cascade.play();
    }

    /**
     * Loads a JavaFX Image from disk bytes (or converts via ImageIO for uncommon BMP/JPEG subformats)
     * without holding a file lock or caching a file:// URI in JavaFX.
     */
    private javafx.scene.image.Image decodeImageFromFile(java.nio.file.Path path) {
        try {
            if (path == null || !java.nio.file.Files.isRegularFile(path)) return null;
            byte[] rawBytes = java.nio.file.Files.readAllBytes(path);
            if (rawBytes.length == 0) return null;
            // Low CPU and memory: a 4K wallpaper is decoded at most 1920x1080 (the hero area is far smaller).
            javafx.scene.image.Image img = new javafx.scene.image.Image(new java.io.ByteArrayInputStream(rawBytes), 1920, 1080, true, true);
            if (!img.isError() && img.getWidth() > 0 && img.getHeight() > 0) {
                return img;
            }
        } catch (Exception ignored) {}
        return null;
    }

    /**
     * Loads the hero banner image (custom wallpaper or bundled /images/banner.png) into both
     * the Play screen heroBannerPane and the Settings live preview pane using distortion-free
     * center-crop cover scaling.
     */
    private void loadHeroBannerImageAsync() {
        ensureBannerClip(heroBannerPane, 0);
        ensureBannerClip(wallpaperPreviewPane, 10);
        startDaemon(() -> {
            javafx.scene.image.Image decoded = null;
            LauncherSettings settings = LauncherConfig.loadSettings();
            String customPath = settings.getCustomWallpaperPath();
            if (customPath != null && !customPath.isBlank()) {
                try {
                    decoded = decodeImageFromFile(java.nio.file.Paths.get(customPath));
                } catch (Exception ignored) {}
            }
            if (decoded == null) {
                try (var in = getClass().getResourceAsStream("/images/banner.png")) {
                    if (in != null) {
                        byte[] bytes = in.readAllBytes();
                        javafx.scene.image.Image def = new javafx.scene.image.Image(new java.io.ByteArrayInputStream(bytes));
                        if (!def.isError() && def.getWidth() > 0) decoded = def;
                    }
                } catch (Exception ignored) {}
            }
            final javafx.scene.image.Image finalImg = decoded;
            Platform.runLater(() -> {
                if (finalImg != null) {
                    applyDecodedBannerImage(finalImg);
                }
            });
        }, "kpe-hydrate-wallpaper");
    }

    private void loadHeroBannerImage() {
        ensureBannerClip(heroBannerPane, 0);
        ensureBannerClip(wallpaperPreviewPane, 10);

        LauncherSettings settings = LauncherConfig.loadSettings();
        String customPath = settings.getCustomWallpaperPath();

        if (customPath != null && !customPath.isBlank()) {
            try {
                java.nio.file.Path path = java.nio.file.Paths.get(customPath);
                javafx.scene.image.Image customImg = decodeImageFromFile(path);
                if (customImg != null && applyDecodedBannerImage(customImg)) {
                    return;
                }
            } catch (Exception ignored) {}
        }

        try (var in = getClass().getResourceAsStream("/images/banner.png")) {
            if (in != null) {
                byte[] bytes = in.readAllBytes();
                javafx.scene.image.Image defaultImg = new javafx.scene.image.Image(new java.io.ByteArrayInputStream(bytes));
                if (!defaultImg.isError() && defaultImg.getWidth() > 0) {
                    applyDecodedBannerImage(defaultImg);
                    return;
                }
            }
        } catch (Exception ignored) {}

        // If neither exists, remove any stale ImageView so the CSS gradient fallback shows cleanly.
        if (heroBannerPane != null) {
            heroBannerPane.getChildren().removeIf(node -> node instanceof javafx.scene.image.ImageView);
        }
        if (wallpaperPreviewPane != null) {
            wallpaperPreviewPane.getChildren().removeIf(node -> node instanceof javafx.scene.image.ImageView);
        }
    }

    private void ensureBannerClip(javafx.scene.layout.Region pane, double arc) {
        if (pane == null || pane.getClip() != null) return;
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
        clip.setArcWidth(arc);
        clip.setArcHeight(arc);
        clip.widthProperty().bind(pane.widthProperty());
        clip.heightProperty().bind(pane.heightProperty());
        pane.setClip(clip);
    }

    private boolean applyDecodedBannerImage(javafx.scene.image.Image image) {
        if (image == null || image.isError() || image.getWidth() <= 0 || image.getHeight() <= 0) {
            return false;
        }
        try {
            attachCoverImageView(heroBannerPane, image);
            attachCoverImageView(wallpaperPreviewPane, image);
            return true;
        } catch (Exception e) {
            System.err.println("Could not apply banner image: " + e.getMessage());
            return false;
        }
    }

    /**
     * Attaches an unmanaged ImageView at index 0 of targetPane and dynamically updates its
     * Rectangle2D viewport whenever targetPane resizes so the image fills the entire area
     * like CSS background-size: cover (centered, never stretched or squashed).
     */
    private void attachCoverImageView(javafx.scene.layout.StackPane targetPane, javafx.scene.image.Image image) {
        if (targetPane == null) return;
        javafx.scene.image.ImageView imageView = new javafx.scene.image.ImageView(image);
        imageView.setManaged(false);
        imageView.setPreserveRatio(false);
        imageView.setSmooth(true);
        imageView.fitWidthProperty().bind(targetPane.widthProperty());
        imageView.fitHeightProperty().bind(targetPane.heightProperty());

        Runnable updateViewport = () -> {
            double paneW = targetPane.getWidth();
            double paneH = targetPane.getHeight();
            double imgW = image.getWidth();
            double imgH = image.getHeight();
            if (paneW <= 1 || paneH <= 1 || imgW <= 0 || imgH <= 0) return;

            double paneRatio = paneW / paneH;
            double imgRatio = imgW / imgH;
            double vx, vy, vw, vh;
            if (imgRatio > paneRatio) {
                vh = imgH;
                vw = imgH * paneRatio;
                vx = (imgW - vw) * 0.5;
                vy = 0;
            } else {
                vw = imgW;
                vh = imgW / paneRatio;
                vx = 0;
                vy = (imgH - vh) * 0.5;
            }
            imageView.setViewport(new javafx.geometry.Rectangle2D(vx, vy, Math.max(1, vw), Math.max(1, vh)));
        };

        @SuppressWarnings("unchecked")
        javafx.beans.value.ChangeListener<Number> prevListener =
                (javafx.beans.value.ChangeListener<Number>) targetPane.getProperties().get("kpe.coverListener");
        if (prevListener != null) {
            targetPane.widthProperty().removeListener(prevListener);
            targetPane.heightProperty().removeListener(prevListener);
        }

        javafx.beans.value.ChangeListener<Number> resizeListener = (obs, o, n) -> updateViewport.run();
        targetPane.getProperties().put("kpe.coverListener", resizeListener);
        targetPane.widthProperty().addListener(resizeListener);
        targetPane.heightProperty().addListener(resizeListener);
        updateViewport.run();

        targetPane.getChildren().removeIf(node -> {
            if (node instanceof javafx.scene.image.ImageView oldIv) {
                oldIv.fitWidthProperty().unbind();
                oldIv.fitHeightProperty().unbind();
                return true;
            }
            return false;
        });
        imageView.setOpacity(0.0);
        targetPane.getChildren().add(0, imageView);
        javafx.animation.FadeTransition ft = new javafx.animation.FadeTransition(javafx.util.Duration.millis(180), imageView);
        ft.setFromValue(0.0);
        ft.setToValue(1.0);
        ft.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
        ft.play();
    }

    // ---------------- Fabric loader version selection ----------------

    private final java.util.Map<String, java.util.List<String>> loaderDropdownCache =
            new java.util.concurrent.ConcurrentHashMap<>();
    private javafx.animation.PauseTransition loaderLookupDebounce;
    private int loaderLookupGeneration = 0;

    private void scheduleLoadFabricLoaderVersions() {
        if (preferredFabricLoaderVersion != null) {
            loadFabricLoaderVersions();
            return;
        }
        String mcVersion = versionComboBox.getSelectionModel().getSelectedItem();
        String selectedLoader = modLoaderComboBox.getSelectionModel().getSelectedItem();
        if (mcVersion == null || selectedLoader == null || "Vanilla".equals(selectedLoader) || "KPE Client".equals(selectedLoader)) return;

        // If already cached in memory, populate immediately without waiting or touching disk/network
        String cacheKey = selectedLoader + "|" + mcVersion;
        java.util.List<String> cachedItems = loaderDropdownCache.get(cacheKey);
        if (cachedItems != null && !cachedItems.isEmpty()) {
            applyLoaderDropdownItems(cachedItems, preferredFabricLoaderVersion,
                    LauncherConfig.loadSettings().getLastSelectedFabricLoaderVersion(), selectedLoader, mcVersion);
            return;
        }

        if (loaderLookupDebounce == null) {
            loaderLookupDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(150));
            loaderLookupDebounce.setOnFinished(e -> loadFabricLoaderVersions());
        }
        loaderLookupDebounce.playFromStart();
    }

    private void applyLoaderDropdownItems(
            java.util.List<String> mergedItems,
            String targetLoaderVersion,
            String savedLoaderVersion,
            String selectedLoader,
            String mcVersion) {
        suppressSelectionSave = true;
        try {
            fabricLoaderVersionComboBox.getItems().setAll(mergedItems);
            if (!mergedItems.isEmpty()) {
                selectMatchingFabricLoaderItem(targetLoaderVersion, savedLoaderVersion);
            } else {
                fabricLoaderVersionComboBox.setPromptText("No " + selectedLoader + " builds for " + mcVersion);
            }
        } finally {
            suppressSelectionSave = false;
        }
        refreshComboBoxInstalledStyles();
    }

    private void updateFabricLoaderVersionVisibility() {
        String selectedLoader = modLoaderComboBox.getSelectionModel().getSelectedItem();
        boolean showLoaderVersion = selectedLoader != null
                && !"Vanilla".equals(selectedLoader)
                && !"KPE Client".equals(selectedLoader);
        if (loaderVersionHeaderLabel != null && showLoaderVersion) {
            loaderVersionHeaderLabel.setText(selectedLoader.toUpperCase(java.util.Locale.ROOT) + " VERSION");
        }
        if (fabricLoaderBox != null) {
            fabricLoaderBox.setVisible(showLoaderVersion);
            fabricLoaderBox.setManaged(showLoaderVersion);
        }
        fabricLoaderVersionComboBox.setVisible(showLoaderVersion);
        fabricLoaderVersionComboBox.setManaged(showLoaderVersion);
        if (showLoaderVersion) {
            scheduleLoadFabricLoaderVersions();
        }
    }

    /**
     * Populates the loader-version dropdown for the currently selected Mod Loader
     * (Fabric, Quilt, Forge, NeoForge, or OptiFine) and Minecraft version completely off the UI thread.
     */
    private void loadFabricLoaderVersions() {
        final String mcVersion = versionComboBox.getSelectionModel().getSelectedItem();
        final String selectedLoader = modLoaderComboBox.getSelectionModel().getSelectedItem();
        if (mcVersion == null || selectedLoader == null || "Vanilla".equals(selectedLoader)) return;

        final int gen = ++loaderLookupGeneration;
        final String savedLoaderVersion = LauncherConfig.loadSettings().getLastSelectedFabricLoaderVersion();
        final String targetLoaderVersion = preferredFabricLoaderVersion;
        final String cacheKey = selectedLoader + "|" + mcVersion;

        java.util.List<String> cachedItems = loaderDropdownCache.get(cacheKey);
        if (cachedItems != null && !cachedItems.isEmpty()) {
            applyLoaderDropdownItems(cachedItems, targetLoaderVersion, savedLoaderVersion, selectedLoader, mcVersion);
            return;
        }

        fabricLoaderVersionComboBox.setPromptText("Loading " + selectedLoader + " builds...");

        Task<java.util.List<String>> task = new Task<>() {
            @Override
            protected java.util.List<String> call() {
                java.util.List<String> merged = new java.util.ArrayList<>(scanLocalLoaderVersions(selectedLoader, mcVersion));
                try {
                    var installer = new site.kpeclub.launcher.download.FabricInstaller();
                    java.util.List<site.kpeclub.launcher.download.FabricInstaller.FabricLoaderVersion> remote = switch (selectedLoader) {
                        case "Fabric", "KPE Client" -> installer.fetchLoaderVersions(mcVersion);
                        case "Quilt" -> installer.fetchQuiltLoaderVersions(mcVersion);
                        case "Forge" -> installer.fetchForgeLoaderVersions(mcVersion);
                        case "NeoForge" -> installer.fetchNeoForgeLoaderVersions(mcVersion);
                        case "OptiFine" -> installer.fetchOptiFineLoaderVersions(mcVersion);
                        default -> java.util.List.of();
                    };
                    for (var v : remote) {
                        String label = v.version() + (v.stable() ? "" : "  (beta)");
                        boolean alreadyListed = merged.stream()
                                .anyMatch(item -> item.equals(v.version()) || item.startsWith(v.version() + " "));
                        if (!alreadyListed) {
                            merged.add(label);
                        }
                    }
                } catch (Exception ignored) {
                    // Offline or endpoint unreachable — return local builds only
                }
                return merged;
            }
        };
        task.setOnSucceeded(e -> {
            if (gen != loaderLookupGeneration) return;
            if (!mcVersion.equals(versionComboBox.getSelectionModel().getSelectedItem())) return;
            if (!selectedLoader.equals(modLoaderComboBox.getSelectionModel().getSelectedItem())) return;

            java.util.List<String> merged = task.getValue();
            if (merged != null && !merged.isEmpty()) {
                loaderDropdownCache.put(cacheKey, merged);
            }
            applyLoaderDropdownItems(
                    merged != null ? merged : java.util.List.of(),
                    targetLoaderVersion != null ? targetLoaderVersion : preferredFabricLoaderVersion,
                    LauncherConfig.loadSettings().getLastSelectedFabricLoaderVersion(),
                    selectedLoader,
                    mcVersion
            );
            scheduleSaveSelectedVersionAndLoader();
        });
        task.setOnFailed(e -> {
            if (gen == loaderLookupGeneration && fabricLoaderVersionComboBox.getItems().isEmpty()) {
                fabricLoaderVersionComboBox.setPromptText("No " + selectedLoader + " builds (offline?)");
            }
        });
        Thread t = new Thread(task, "kpe-loader-versions");
        t.setDaemon(true);
        t.start();
    }

    private void selectMatchingFabricLoaderItem(String preferredRawVersion, String savedDropdownItem) {
        if (fabricLoaderVersionComboBox.getItems().isEmpty()) return;
        if (preferredRawVersion != null && !preferredRawVersion.isBlank()) {
            for (String item : fabricLoaderVersionComboBox.getItems()) {
                if (item.equals(preferredRawVersion) || item.startsWith(preferredRawVersion + " ")) {
                    fabricLoaderVersionComboBox.getSelectionModel().select(item);
                    return;
                }
            }
        }
        if (savedDropdownItem != null && !savedDropdownItem.isBlank()) {
            String savedRaw = savedDropdownItem.contains(" ")
                    ? savedDropdownItem.substring(0, savedDropdownItem.indexOf(' '))
                    : savedDropdownItem;
            for (String item : fabricLoaderVersionComboBox.getItems()) {
                if (item.equals(savedDropdownItem) || item.equals(savedRaw) || item.startsWith(savedRaw + " ")) {
                    fabricLoaderVersionComboBox.getSelectionModel().select(item);
                    return;
                }
            }
        }
        fabricLoaderVersionComboBox.getSelectionModel().selectFirst();
    }

    /** Returns locally cached loader versions or profile IDs for the given loader and MC version. */
    private List<String> scanLocalLoaderVersions(String loaderKind, String mcVersion) {
        List<String> loaders = new ArrayList<>();
        try {
            if (!java.nio.file.Files.exists(LauncherConfig.VERSIONS_DIR)) return loaders;
            if ("Fabric".equalsIgnoreCase(loaderKind) || "KPE Client".equalsIgnoreCase(loaderKind) || "Quilt".equalsIgnoreCase(loaderKind)) {
                String prefix = "Quilt".equalsIgnoreCase(loaderKind) ? "quilt-loader-" : "fabric-loader-";
                String suffix = "-" + mcVersion;
                try (var stream = java.nio.file.Files.list(LauncherConfig.VERSIONS_DIR)) {
                    stream.filter(java.nio.file.Files::isDirectory)
                            .map(p -> p.getFileName().toString())
                            .filter(id -> id.startsWith(prefix) && id.endsWith(suffix)
                                    && id.length() > prefix.length() + suffix.length())
                            .filter(id -> isValidCachedVersionJson(
                                    LauncherConfig.VERSIONS_DIR.resolve(id).resolve(id + ".json")))
                            .forEach(id -> {
                                String loaderVer = id.substring(prefix.length(), id.length() - suffix.length());
                                if (!loaders.contains(loaderVer)) loaders.add(loaderVer);
                            });
                }
            } else {
                // List every installed local build of this loader for the MC version, not just one.
                String label = switch (loaderKind.toLowerCase(java.util.Locale.ROOT)) {
                    case "forge" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.FORGE.getLabel();
                    case "neoforge" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.NEOFORGE.getLabel();
                    case "optifine" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.OPTIFINE.getLabel();
                    default -> loaderKind;
                };
                try (var stream = java.nio.file.Files.list(LauncherConfig.VERSIONS_DIR)) {
                    stream.filter(java.nio.file.Files::isDirectory)
                            .map(p -> p.getFileName().toString())
                            .filter(id -> isValidCachedVersionJson(
                                    LauncherConfig.VERSIONS_DIR.resolve(id).resolve(id + ".json")))
                            .filter(id -> label.equals(detectLoaderType(
                                    id, LauncherConfig.VERSIONS_DIR.resolve(id).resolve(id + ".json")).getLabel()))
                            .forEach(id -> {
                                String idMc = fabricMcVersion(id);
                                if (mcVersion.equals(idMc)) {
                                    String cleanVer = extractCleanLoaderBuildVersion(loaderKind, mcVersion, id);
                                    if (cleanVer != null && !cleanVer.isBlank() && !loaders.contains(cleanVer)) {
                                        loaders.add(cleanVer);
                                    }
                                }
                            });
                }
            }
        } catch (java.io.IOException ignored) {}
        return loaders;
    }

    private static String extractCleanLoaderBuildVersion(String loaderKind, String mcVersion, String folderId) {
        if (folderId == null || folderId.isBlank()) return null;
        if ("Fabric".equalsIgnoreCase(loaderKind) || "KPE Client".equalsIgnoreCase(loaderKind) || "Quilt".equalsIgnoreCase(loaderKind)) {
            String prefix = "Quilt".equalsIgnoreCase(loaderKind) ? "quilt-loader-" : "fabric-loader-";
            String suffix = "-" + mcVersion;
            if (folderId.startsWith(prefix) && folderId.endsWith(suffix)
                    && folderId.length() > prefix.length() + suffix.length()) {
                return folderId.substring(prefix.length(), folderId.length() - suffix.length());
            }
        } else if ("OptiFine".equalsIgnoreCase(loaderKind)) {
            int idx = folderId.indexOf("HD_U_");
            if (idx >= 0) return folderId.substring(idx);
            String prefix = mcVersion + "-OptiFine_";
            if (folderId.startsWith(prefix)) return folderId.substring(prefix.length());
        } else if ("NeoForge".equalsIgnoreCase(loaderKind)) {
            if (folderId.toLowerCase(java.util.Locale.ROOT).startsWith("neoforge-")) {
                return folderId.substring("neoforge-".length());
            }
        } else if ("Forge".equalsIgnoreCase(loaderKind)) {
            String low = folderId.toLowerCase(java.util.Locale.ROOT);
            int idx = low.indexOf("-forge-");
            if (idx >= 0) {
                String rest = folderId.substring(idx + "-forge-".length());
                if (rest.startsWith(mcVersion + "-")) {
                    rest = rest.substring((mcVersion + "-").length());
                }
                return rest;
            }
        }
        return folderId;
    }

    private String selectedFabricLoaderVersion() {
        if (preferredFabricLoaderVersion != null && !preferredFabricLoaderVersion.isBlank()) {
            return preferredFabricLoaderVersion;
        }
        String raw = fabricLoaderVersionComboBox.getSelectionModel().getSelectedItem();
        if (raw == null || raw.startsWith("Select OptiFine")) return null;
        int spaceIdx = raw.indexOf(' ');
        return spaceIdx > 0 ? raw.substring(0, spaceIdx) : raw;
    }

    // ---------------- Sidebar nav ----------------

    private void setupNav() {
        ToggleGroup navGroup = new ToggleGroup();
        navHomeButton.setToggleGroup(navGroup);
        navPlayButton.setToggleGroup(navGroup);
        navWhatsNewButton.setToggleGroup(navGroup);
        navSettingsButton.setToggleGroup(navGroup);
        navInstallationsButton.setToggleGroup(navGroup);
        navModpacksButton.setToggleGroup(navGroup);
        navBrowseModsButton.setToggleGroup(navGroup);
        if (navResourcePacksButton != null) navResourcePacksButton.setToggleGroup(navGroup);
        if (navCapesButton != null) navCapesButton.setToggleGroup(navGroup);

        navHomeButton.setOnAction(e -> showPlayView());
        navPlayButton.setOnAction(e -> showPlayView());
        navSettingsButton.setOnAction(e -> showSettingsView());
        navInstallationsButton.setOnAction(e -> showInstallationsView());
        navModpacksButton.setOnAction(e -> showModpacksView());
        navBrowseModsButton.setOnAction(e -> showBrowseModsView());
        if (navResourcePacksButton != null) navResourcePacksButton.setOnAction(e -> showResourcePacksView());
        if (navCapesButton != null) navCapesButton.setOnAction(e -> showCapesView());
        navWhatsNewButton.setOnAction(e -> {
            // Placeholder — no dedicated "what's new" content yet, just keep Play view visible
            showPlayView();
            consoleLabel.setText("What's new: nothing posted yet.");
        });

        // Prevent a toggle group from allowing zero selection (user clicking the already-active tab)
        navGroup.selectedToggleProperty().addListener((obs, old, val) -> {
            if (val == null && old != null) old.setSelected(true);
        });

        setupInstallationsTab();
        setupModpacksTab();
        setupBrowseModsTab();
    }

    private String currentSidebarMode = "EXPANDED";

    private javafx.scene.canvas.Canvas createNavIconCanvas(String kind) {
        double size = 18.0;
        javafx.scene.canvas.Canvas c = new javafx.scene.canvas.Canvas(size, size);
        var g = c.getGraphicsContext2D();
        switch (kind) {
            case "play" -> {
                g.setFill(javafx.scene.paint.Color.web("#38BDF8"));
                g.fillPolygon(new double[]{4, 4, 15}, new double[]{2.5, 15.5, 9.0}, 3);
            }
            case "games" -> {
                // Gamepad / controller vector icon
                g.setFill(javafx.scene.paint.Color.web("#A78BFA"));
                g.fillRoundRect(1.5, 4.5, 15, 9.5, 5, 5);
                g.setFill(javafx.scene.paint.Color.web("#0F172A"));
                g.fillRect(4.5, 8.2, 4.2, 1.6);
                g.fillRect(5.8, 6.9, 1.6, 4.2);
                g.setFill(javafx.scene.paint.Color.web("#34D399"));
                g.fillOval(11.5, 6.8, 2.0, 2.0);
                g.setFill(javafx.scene.paint.Color.web("#FBBF24"));
                g.fillOval(9.5, 9.2, 2.0, 2.0);
            }
            case "modpacks" -> {
                // Isometric 3D package box icon
                g.setFill(javafx.scene.paint.Color.web("#F59E0B"));
                g.fillPolygon(new double[]{9, 16, 9, 2}, new double[]{2, 5.5, 9, 5.5}, 4);
                g.setFill(javafx.scene.paint.Color.web("#D97706"));
                g.fillPolygon(new double[]{2, 9, 9, 2}, new double[]{5.5, 9, 16, 12.5}, 4);
                g.setFill(javafx.scene.paint.Color.web("#B45309"));
                g.fillPolygon(new double[]{9, 16, 16, 9}, new double[]{9, 5.5, 12.5, 16}, 4);
            }
            case "mods" -> {
                // Crisp Jigsaw Puzzle Piece icon (never renders as a missing glyph box)
                g.setFill(javafx.scene.paint.Color.web("#10B981"));
                g.fillRoundRect(3.0, 4.5, 10.5, 10.5, 3, 3);
                g.fillOval(6.2, 1.5, 4.2, 4.2);
                g.fillOval(11.2, 7.5, 4.2, 4.2);
                g.setFill(javafx.scene.paint.Color.web("#0F172A"));
                g.fillOval(6.4, 12.2, 3.8, 3.8);
            }
            case "resourcepacks" -> {
                // Layered image / texture pack icon
                g.setFill(javafx.scene.paint.Color.web("#34D399"));
                g.fillRoundRect(1.5, 2.5, 15, 13, 3, 3);
                g.setFill(javafx.scene.paint.Color.web("#064E3B"));
                g.fillRoundRect(3.2, 4.2, 11.6, 9.6, 2, 2);
                g.setFill(javafx.scene.paint.Color.web("#FDE047"));
                g.fillOval(5.0, 5.6, 2.6, 2.6);
                g.setFill(javafx.scene.paint.Color.web("#6EE7B7"));
                g.fillPolygon(new double[]{3.8, 7.8, 10.2, 12.2, 14.2, 14.2, 3.8},
                        new double[]{13.0, 9.2, 11.0, 8.6, 13.0, 13.2, 13.2}, 7);
            }
            case "capes" -> {
                // Flowing KPE Cape vector icon with gold clasp
                g.setFill(javafx.scene.paint.Color.web("#3B82F6"));
                g.fillPolygon(new double[]{5.0, 13.0, 15.0, 9.0, 3.0}, new double[]{2.8, 2.8, 15.5, 13.8, 15.5}, 5);
                g.setFill(javafx.scene.paint.Color.web("#1D4ED8"));
                g.fillPolygon(new double[]{9.0, 13.0, 15.0, 9.0}, new double[]{2.8, 2.8, 15.5, 13.8}, 4);
                g.setFill(javafx.scene.paint.Color.web("#FACC15"));
                g.fillRoundRect(4.5, 2.0, 9.0, 2.2, 2, 2);
            }
            case "settings" -> {
                // Crisp Gear / Cog icon
                g.setFill(javafx.scene.paint.Color.web("#94A3B8"));
                g.fillOval(3.5, 3.5, 11, 11);
                for (int i = 0; i < 8; i++) {
                    double ang = i * Math.PI / 4.0;
                    double tx = 9.0 + Math.cos(ang) * 6.2 - 1.6;
                    double ty = 9.0 + Math.sin(ang) * 6.2 - 1.6;
                    g.fillRoundRect(tx, ty, 3.2, 3.2, 1, 1);
                }
                g.setFill(javafx.scene.paint.Color.web("#0F172A"));
                g.fillOval(6.3, 6.3, 5.4, 5.4);
            }
            case "palette" -> {
                // Crisp 4-dot color palette icon for header Style button
                g.setFill(javafx.scene.paint.Color.web("#38BDF8"));
                g.fillOval(2.5, 2.5, 5.5, 5.5);
                g.setFill(javafx.scene.paint.Color.web("#34D399"));
                g.fillOval(10.0, 2.5, 5.5, 5.5);
                g.setFill(javafx.scene.paint.Color.web("#FBBF24"));
                g.fillOval(2.5, 10.0, 5.5, 5.5);
                g.setFill(javafx.scene.paint.Color.web("#F472B6"));
                g.fillOval(10.0, 10.0, 5.5, 5.5);
            }
            case "microsoft" -> {
                // Crisp 4-square Microsoft emblem
                g.setFill(javafx.scene.paint.Color.web("#F25022"));
                g.fillRect(2.5, 2.5, 5.8, 5.8);
                g.setFill(javafx.scene.paint.Color.web("#7FBA00"));
                g.fillRect(9.7, 2.5, 5.8, 5.8);
                g.setFill(javafx.scene.paint.Color.web("#00A4EF"));
                g.fillRect(2.5, 9.7, 5.8, 5.8);
                g.setFill(javafx.scene.paint.Color.web("#FFB900"));
                g.fillRect(9.7, 9.7, 5.8, 5.8);
            }
        }
        return c;
    }

    private javafx.animation.Timeline sidebarTimeline;

    private void attachNavHoverAnimation(ToggleButton btn) {
        if (btn == null) return;
        btn.setOnMouseEntered(e -> {
            javafx.scene.Node g = btn.getGraphic();
            if (g != null) {
                javafx.animation.ScaleTransition st = new javafx.animation.ScaleTransition(javafx.util.Duration.millis(140), g);
                st.setToX(1.16);
                st.setToY(1.16);
                st.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
                st.play();
            }
            if ("EXPANDED".equalsIgnoreCase(currentSidebarMode)) {
                javafx.animation.TranslateTransition tt = new javafx.animation.TranslateTransition(javafx.util.Duration.millis(140), btn);
                tt.setToX(3.0);
                tt.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
                tt.play();
            }
        });
        btn.setOnMouseExited(e -> {
            javafx.scene.Node g = btn.getGraphic();
            if (g != null) {
                javafx.animation.ScaleTransition st = new javafx.animation.ScaleTransition(javafx.util.Duration.millis(140), g);
                st.setToX(1.0);
                st.setToY(1.0);
                st.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
                st.play();
            }
            javafx.animation.TranslateTransition tt = new javafx.animation.TranslateTransition(javafx.util.Duration.millis(140), btn);
            tt.setToX(0.0);
            tt.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
            tt.play();
        });
    }

    private void setupSidebarToggle() {
        if (sidebarPane != null && sidebarPane.getClip() == null) {
            javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
            clip.widthProperty().bind(sidebarPane.widthProperty());
            clip.heightProperty().bind(sidebarPane.heightProperty());
            sidebarPane.setClip(clip);
        }

        if (navPlayButton != null) {
            navPlayButton.setGraphic(createNavIconCanvas("play"));
            navPlayButton.setGraphicTextGap(10);
            Tooltip.install(navPlayButton, new Tooltip("Play"));
            attachNavHoverAnimation(navPlayButton);
        }
        if (navInstallationsButton != null) {
            navInstallationsButton.setGraphic(createNavIconCanvas("games"));
            navInstallationsButton.setGraphicTextGap(10);
            Tooltip.install(navInstallationsButton, new Tooltip("My Games"));
            attachNavHoverAnimation(navInstallationsButton);
        }
        if (navModpacksButton != null) {
            navModpacksButton.setGraphic(createNavIconCanvas("modpacks"));
            navModpacksButton.setGraphicTextGap(10);
            Tooltip.install(navModpacksButton, new Tooltip("Modpacks"));
            attachNavHoverAnimation(navModpacksButton);
        }
        if (navBrowseModsButton != null) {
            navBrowseModsButton.setGraphic(createNavIconCanvas("mods"));
            navBrowseModsButton.setGraphicTextGap(10);
            Tooltip.install(navBrowseModsButton, new Tooltip("Mods"));
            attachNavHoverAnimation(navBrowseModsButton);
        }
        if (navResourcePacksButton != null) {
            navResourcePacksButton.setGraphic(createNavIconCanvas("resourcepacks"));
            navResourcePacksButton.setGraphicTextGap(10);
            Tooltip.install(navResourcePacksButton, new Tooltip("Resource Packs"));
            attachNavHoverAnimation(navResourcePacksButton);
        }
        if (navCapesButton != null) {
            navCapesButton.setGraphic(createNavIconCanvas("capes"));
            navCapesButton.setGraphicTextGap(10);
            Tooltip.install(navCapesButton, new Tooltip("Capes"));
            attachNavHoverAnimation(navCapesButton);
        }
        if (navSettingsButton != null) {
            navSettingsButton.setGraphic(createNavIconCanvas("settings"));
            navSettingsButton.setGraphicTextGap(10);
            Tooltip.install(navSettingsButton, new Tooltip("Settings"));
            attachNavHoverAnimation(navSettingsButton);
        }

        if (floatingShowSidebarButton != null) {
            Tooltip.install(floatingShowSidebarButton, new Tooltip("Show sidebar (Ctrl+B)"));
            floatingShowSidebarButton.setOnAction(e -> applySidebarMode("EXPANDED", true));
        }
        if (floatingAccountButton != null) {
            Tooltip.install(floatingAccountButton, new Tooltip("Switch between Premium and Cracked accounts"));
            floatingAccountButton.setOnAction(e -> showAccountSwitcherDialog());
        }

        String savedMode = LauncherConfig.loadSettings().getSidebarMode();
        applySidebarMode(savedMode, false);

        if (sidebarPane != null) {
            sidebarPane.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene != null) {
                    newScene.getAccelerators().put(
                            new javafx.scene.input.KeyCodeCombination(
                                    javafx.scene.input.KeyCode.B,
                                    javafx.scene.input.KeyCombination.CONTROL_DOWN),
                            this::cycleSidebarShortcut
                    );
                }
            });
        }
    }

    private void cycleSidebarShortcut() {
        if ("EXPANDED".equalsIgnoreCase(currentSidebarMode)) {
            applySidebarMode("COMPACT", true);
        } else if ("COMPACT".equalsIgnoreCase(currentSidebarMode)) {
            applySidebarMode("HIDDEN", true);
        } else {
            applySidebarMode("EXPANDED", true);
        }
    }

    private void updateHeaderSidebarTooltip(String mode) {
        if (headerSidebarToggleButton == null) return;
        String tip;
        if ("COMPACT".equalsIgnoreCase(mode)) {
            tip = "Hide sidebar (Ctrl+B)";
        } else if ("HIDDEN".equalsIgnoreCase(mode)) {
            tip = "Expand sidebar (Ctrl+B)";
        } else {
            tip = "Collapse sidebar to icons (Ctrl+B)";
        }
        headerSidebarToggleButton.setTooltip(new Tooltip(tip));
    }

    private void configureSidebarChildrenLayout(boolean compact) {
        if (sidebarBrandRow != null) {
            sidebarBrandRow.setVisible(!compact);
            sidebarBrandRow.setManaged(!compact);
        }
        if (sidebarBrandTextBox != null) {
            sidebarBrandTextBox.setVisible(!compact);
            sidebarBrandTextBox.setManaged(!compact);
        }

        if (accountTextBox != null) {
            accountTextBox.setVisible(!compact);
            accountTextBox.setManaged(!compact);
        }
        if (accountChevronLabel != null) {
            accountChevronLabel.setVisible(!compact);
            accountChevronLabel.setManaged(!compact);
        }
        if (accountBlockRow != null) {
            accountBlockRow.setAlignment(compact ? javafx.geometry.Pos.CENTER : javafx.geometry.Pos.CENTER_LEFT);
        }
        if (accountBlock != null) {
            javafx.scene.layout.VBox.setMargin(accountBlock, compact
                    ? new javafx.geometry.Insets(12, 8, 8, 8)
                    : new javafx.geometry.Insets(6, 12, 8, 12));
            accountBlock.setStyle(compact ? "-fx-padding: 7;" : "");
        }

        String compactNavStyle = compact
                ? "-fx-alignment: CENTER; -fx-padding: 10 0 10 0;"
                : "-fx-alignment: CENTER_LEFT; -fx-padding: 10 14 10 14;";
        ContentDisplay disp = compact ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT;
        ToggleButton[] navBtns = {navPlayButton, navInstallationsButton, navModpacksButton, navBrowseModsButton, navResourcePacksButton, navCapesButton, navSettingsButton};
        String[] navTitles = {"Play", "My Games", "Modpacks", "Mods", "Resource Packs", "Capes", "Settings"};
        for (int i = 0; i < navBtns.length; i++) {
            ToggleButton b = navBtns[i];
            if (b != null) {
                b.setText(navTitles[i]);
                b.setContentDisplay(disp);
                b.setAlignment(compact ? javafx.geometry.Pos.CENTER : javafx.geometry.Pos.CENTER_LEFT);
                b.setStyle(compactNavStyle);
                b.setTranslateX(0.0);
            }
        }
        if (sidebarVersionLabel != null) {
            sidebarVersionLabel.setText("v" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION);
            sidebarVersionLabel.setMaxWidth(Double.MAX_VALUE);
            sidebarVersionLabel.setAlignment(compact ? javafx.geometry.Pos.CENTER : javafx.geometry.Pos.CENTER_LEFT);
            sidebarVersionLabel.setStyle(compact ? "-fx-alignment: CENTER; -fx-padding: 8 0 0 0;" : "");
        }
    }

    private void fadeInExpandedLabels() {
        javafx.scene.Node[] nodes = {sidebarBrandTextBox, accountTextBox, accountChevronLabel};
        for (javafx.scene.Node n : nodes) {
            if (n != null && n.isVisible()) {
                n.setOpacity(0.0);
                javafx.animation.FadeTransition ft = new javafx.animation.FadeTransition(javafx.util.Duration.millis(150), n);
                ft.setFromValue(0.0);
                ft.setToValue(1.0);
                ft.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
                ft.play();
            }
        }
    }

    private void applySidebarMode(String mode, boolean persist) {
        String normalized = (mode == null) ? "EXPANDED" : mode.trim().toUpperCase(java.util.Locale.ROOT);
        if (!"COMPACT".equals(normalized) && !"HIDDEN".equals(normalized)) {
            normalized = "EXPANDED";
        }
        currentSidebarMode = normalized;
        updateHeaderSidebarTooltip(normalized);

        boolean hidden = "HIDDEN".equals(normalized);
        boolean compact = "COMPACT".equals(normalized);
        double targetW = hidden ? 0.0 : (compact ? 68.0 : 240.0);

        if (sidebarTimeline != null) {
            sidebarTimeline.stop();
            sidebarTimeline = null;
        }

        if (!persist || sidebarPane == null || sidebarPane.getScene() == null) {
            // Instant state application on startup
            if (sidebarPane != null) {
                sidebarPane.setVisible(!hidden);
                sidebarPane.setManaged(!hidden);
                sidebarPane.setOpacity(1.0);
                sidebarPane.setTranslateX(0.0);
                double w = compact ? 68.0 : 240.0;
                sidebarPane.setPrefWidth(w);
                sidebarPane.setMinWidth(w);
                sidebarPane.setMaxWidth(w);
            }
            if (floatingSidebarBar != null) {
                floatingSidebarBar.setVisible(hidden);
                floatingSidebarBar.setManaged(hidden);
                floatingSidebarBar.setOpacity(1.0);
                floatingSidebarBar.setTranslateY(0.0);
            }
            configureSidebarChildrenLayout(compact);
            return;
        }

        // Smooth cubic-bezier slide & width animation (220ms)
        boolean wasHidden = !sidebarPane.isVisible();
        double startW = wasHidden ? 0.0 : (sidebarPane.getWidth() > 1 ? sidebarPane.getWidth() : sidebarPane.getPrefWidth());
        javafx.animation.Interpolator easeOutCubic = javafx.animation.Interpolator.SPLINE(0.22, 1.0, 0.36, 1.0);

        if (wasHidden && !hidden) {
            sidebarPane.setPrefWidth(0.0);
            sidebarPane.setMinWidth(0.0);
            sidebarPane.setMaxWidth(0.0);
            sidebarPane.setOpacity(0.0);
            sidebarPane.setTranslateX(-18.0);
            sidebarPane.setVisible(true);
            sidebarPane.setManaged(true);
        }

        if (!hidden && floatingSidebarBar != null) {
            floatingSidebarBar.setVisible(false);
            floatingSidebarBar.setManaged(false);
        }

        // During width transitions, keep children in compact icon layout while width < 240 so labels never squash/wrap
        if (compact || startW < 200.0) {
            configureSidebarChildrenLayout(true);
        }

        javafx.animation.KeyValue kvPref = new javafx.animation.KeyValue(sidebarPane.prefWidthProperty(), targetW, easeOutCubic);
        javafx.animation.KeyValue kvMin = new javafx.animation.KeyValue(sidebarPane.minWidthProperty(), targetW, easeOutCubic);
        javafx.animation.KeyValue kvMax = new javafx.animation.KeyValue(sidebarPane.maxWidthProperty(), targetW, easeOutCubic);
        javafx.animation.KeyValue kvOp = new javafx.animation.KeyValue(sidebarPane.opacityProperty(), hidden ? 0.0 : 1.0, easeOutCubic);
        javafx.animation.KeyValue kvTx = new javafx.animation.KeyValue(sidebarPane.translateXProperty(), hidden ? -20.0 : 0.0, easeOutCubic);

        sidebarTimeline = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.millis(220), kvPref, kvMin, kvMax, kvOp, kvTx)
        );
        sidebarTimeline.setOnFinished(ev -> {
            if (hidden) {
                sidebarPane.setVisible(false);
                sidebarPane.setManaged(false);
                sidebarPane.setOpacity(1.0);
                sidebarPane.setTranslateX(0.0);
                if (floatingSidebarBar != null) {
                    floatingSidebarBar.setOpacity(0.0);
                    floatingSidebarBar.setTranslateY(-8.0);
                    floatingSidebarBar.setVisible(true);
                    floatingSidebarBar.setManaged(true);
                    javafx.animation.Timeline floatIn = new javafx.animation.Timeline(
                            new javafx.animation.KeyFrame(javafx.util.Duration.millis(160),
                                    new javafx.animation.KeyValue(floatingSidebarBar.opacityProperty(), 1.0, easeOutCubic),
                                    new javafx.animation.KeyValue(floatingSidebarBar.translateYProperty(), 0.0, easeOutCubic))
                    );
                    floatIn.play();
                }
            } else {
                configureSidebarChildrenLayout(compact);
                if (!compact && startW < 200.0) {
                    fadeInExpandedLabels();
                }
            }
        });
        sidebarTimeline.play();

        LauncherSettings s = LauncherConfig.loadSettings();
        s.setSidebarMode(normalized);
        LauncherConfig.saveSettings(s);
    }

    // ---------------- Custom Frameless Header, Window Controls (Min/Max/Close) & Resize ----------------

    private javafx.stage.Stage boundStage;
    private boolean customMaximized = false;
    private double restoreX = -1, restoreY = -1, restoreW = 1280, restoreH = 720;
    private double dragOffsetX = 0, dragOffsetY = 0;
    private int resizeMask = 0; // 1=N, 2=S, 4=W, 8=E
    private double resizeStartScreenX, resizeStartScreenY;
    private double resizeStartWinX, resizeStartWinY, resizeStartWinW, resizeStartWinH;
    private static final double RESIZE_MARGIN = 6.0;
    private javafx.stage.Popup activeHeaderStylePopup;

    private static final String[][] HEADER_COLOR_PRESETS = {
            {"Ocean Blue",   "#2563EB"},
            {"Emerald",      "#10B981"},
            {"Royal Purple", "#8B5CF6"},
            {"Crimson Red",  "#EF4444"},
            {"Amber Gold",   "#F59E0B"},
            {"Cyber Pink",   "#EC4899"},
            {"Teal Cyan",    "#06B6D4"},
            {"Obsidian",     "#1E293B"}
    };

    public void bindStage(javafx.stage.Stage stage) {
        this.boundStage = stage;
        installStageEdgeResize(stage);
        if (stage != null) {
            stage.setOnCloseRequest(e -> flushPendingSelectionSave());
        }
    }

    private javafx.stage.Stage resolveStage() {
        if (boundStage != null) return boundStage;
        if (customHeaderBar != null && customHeaderBar.getScene() != null
                && customHeaderBar.getScene().getWindow() instanceof javafx.stage.Stage st) {
            boundStage = st;
            return st;
        }
        return null;
    }

    private void setupCustomHeaderAndWindowControls() {
        if (headerSidebarToggleButton != null) {
            Tooltip.install(headerSidebarToggleButton, new Tooltip("Toggle Sidebar (Expanded / Compact / Hidden — Ctrl+B)"));
            headerSidebarToggleButton.setOnAction(e -> cycleSidebarShortcut());
        }
        if (windowMinButton != null) {
            Tooltip.install(windowMinButton, new Tooltip("Minimize"));
            windowMinButton.setOnAction(e -> {
                javafx.stage.Stage st = resolveStage();
                if (st != null) st.setIconified(true);
            });
        }
        if (windowMaxButton != null) {
            Tooltip.install(windowMaxButton, new Tooltip("Maximize / Restore"));
            windowMaxButton.setOnAction(e -> toggleWindowMaximize());
        }
        if (windowCloseButton != null) {
            Tooltip.install(windowCloseButton, new Tooltip("Close KPE Launcher"));
            windowCloseButton.setOnAction(e -> {
                flushPendingSelectionSave();
                Platform.setImplicitExit(true);
                javafx.stage.Stage st = resolveStage();
                if (st != null) st.close();
                Platform.exit();
                // Always exit the JVM: a Minecraft process started earlier is its own process and keeps running,
                // but leaving a hidden launcher JVM alive would hold instance.lock forever.
                System.exit(0);
            });
        }
        if (headerQuickStyleButton != null) {
            headerQuickStyleButton.setGraphic(createNavIconCanvas("palette"));
            headerQuickStyleButton.setGraphicTextGap(6);
            Tooltip.install(headerQuickStyleButton, new Tooltip("Customize header color, style, and window buttons"));
            headerQuickStyleButton.setOnAction(e -> showHeaderQuickStylePopup());
        }

        // Drag-to-move and double-click to maximize/restore on customHeaderBar (ignoring clicks on header buttons)
        if (customHeaderBar != null) {
            customHeaderBar.setOnMousePressed(e -> {
                if (e.getButton() != javafx.scene.input.MouseButton.PRIMARY || isEventInsideButton(e.getTarget())) return;
                javafx.stage.Stage st = resolveStage();
                if (st == null || resizeMask != 0) return;
                dragOffsetX = e.getScreenX() - st.getX();
                dragOffsetY = e.getScreenY() - st.getY();
            });
            customHeaderBar.setOnMouseDragged(e -> {
                if (!e.isPrimaryButtonDown() || resizeMask != 0 || isEventInsideButton(e.getTarget())) return;
                javafx.stage.Stage st = resolveStage();
                if (st == null) return;
                if (customMaximized) {
                    // Un-maximize smoothly under the cursor (works across multi-monitor setups)
                    double ratioX = Math.max(0.05, Math.min(0.95,
                            (e.getScreenX() - st.getX()) / Math.max(1.0, st.getWidth())));
                    customMaximized = false;
                    double targetW = restoreW >= 860 ? restoreW : 1280;
                    double targetH = restoreH >= 540 ? restoreH : 720;
                    st.setWidth(targetW);
                    st.setHeight(targetH);
                    dragOffsetX = targetW * ratioX;
                    dragOffsetY = 18.0;
                    if (rootBorderPane != null) rootBorderPane.setStyle("");
                    LauncherSettings s = LauncherConfig.loadSettings();
                    applyHeaderAndButtonVisuals(s.getHeaderColor(), s.getHeaderStyle(), s.getWindowButtonStyle());
                }
                st.setX(e.getScreenX() - dragOffsetX);
                st.setY(Math.max(0.0, e.getScreenY() - dragOffsetY));
            });
            customHeaderBar.setOnMouseClicked(e -> {
                if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY
                        && e.getClickCount() == 2
                        && !isEventInsideButton(e.getTarget())) {
                    toggleWindowMaximize();
                }
            });
        }

        // Populate Settings > Appearance controls for Header Style, Header Color, and Window Button Style
        LauncherSettings s = LauncherConfig.loadSettings();

        if (headerStyleComboBox != null) {
            headerStyleComboBox.getItems().setAll("Gradient Accent", "Glass Dark", "Solid Custom", "Cyber Neon");
            String curStyle = s.getHeaderStyle();
            headerStyleComboBox.getSelectionModel().select(
                    headerStyleComboBox.getItems().contains(curStyle) ? curStyle : "Gradient Accent");
            headerStyleComboBox.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
                if (newV == null) return;
                LauncherSettings cur = LauncherConfig.loadSettings();
                cur.setHeaderStyle(newV);
                LauncherConfig.saveSettings(cur);
                applyHeaderAndButtonVisuals(cur.getHeaderColor(), cur.getHeaderStyle(), cur.getWindowButtonStyle());
            });
        }

        if (windowButtonStyleComboBox != null) {
            windowButtonStyleComboBox.getItems().setAll("Modern Windows 11", "Mac Traffic Lights", "Cyber Glow");
            String curBtnStyle = s.getWindowButtonStyle();
            windowButtonStyleComboBox.getSelectionModel().select(
                    windowButtonStyleComboBox.getItems().contains(curBtnStyle) ? curBtnStyle : "Modern Windows 11");
            windowButtonStyleComboBox.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
                if (newV == null) return;
                LauncherSettings cur = LauncherConfig.loadSettings();
                cur.setWindowButtonStyle(newV);
                LauncherConfig.saveSettings(cur);
                applyHeaderAndButtonVisuals(cur.getHeaderColor(), cur.getHeaderStyle(), cur.getWindowButtonStyle());
            });
        }

        if (headerColorPicker != null) {
            try {
                headerColorPicker.setValue(javafx.scene.paint.Color.web(s.getHeaderColor()));
            } catch (Exception ignored) {
                headerColorPicker.setValue(javafx.scene.paint.Color.web("#2563EB"));
            }
            headerColorPicker.setOnAction(e -> {
                String hex = toHexColor(headerColorPicker.getValue());
                updateAndSaveHeaderColor(hex);
            });
        }

        if (headerSwatchesRow != null) {
            for (String[] preset : HEADER_COLOR_PRESETS) {
                String label = preset[0];
                String hex = preset[1];
                Button sw = new Button();
                sw.setMinSize(24, 24);
                sw.setPrefSize(24, 24);
                sw.setMaxSize(24, 24);
                sw.setStyle("-fx-background-color: " + hex + "; -fx-background-radius: 12; "
                        + "-fx-border-color: rgba(255,255,255,0.45); -fx-border-radius: 12; -fx-border-width: 1.2; -fx-cursor: hand;");
                Tooltip.install(sw, new Tooltip(label + " (" + hex + ")"));
                sw.setOnAction(e -> updateAndSaveHeaderColor(hex));
                headerSwatchesRow.getChildren().add(sw);
            }
        }

        applyHeaderAndButtonVisuals(s.getHeaderColor(), s.getHeaderStyle(), s.getWindowButtonStyle());
    }

    private void updateAndSaveHeaderColor(String hex) {
        if (hex == null || !hex.matches("^#[0-9a-fA-F]{6}$")) return;
        LauncherSettings cur = LauncherConfig.loadSettings();
        cur.setHeaderColor(hex);
        LauncherConfig.saveSettings(cur);
        if (headerColorPicker != null) {
            try { headerColorPicker.setValue(javafx.scene.paint.Color.web(hex)); } catch (Exception ignored) {}
        }
        applyHeaderAndButtonVisuals(cur.getHeaderColor(), cur.getHeaderStyle(), cur.getWindowButtonStyle());
    }

    private static String toHexColor(javafx.scene.paint.Color c) {
        if (c == null) return "#2563EB";
        int r = (int) Math.round(c.getRed() * 255);
        int g = (int) Math.round(c.getGreen() * 255);
        int b = (int) Math.round(c.getBlue() * 255);
        return String.format(java.util.Locale.ROOT, "#%02X%02X%02X", r, g, b);
    }

    private static String darkenHex(String hex, double factor) {
        try {
            javafx.scene.paint.Color c = javafx.scene.paint.Color.web(hex);
            int r = (int) Math.round(c.getRed() * 255 * factor);
            int g = (int) Math.round(c.getGreen() * 255 * factor);
            int b = (int) Math.round(c.getBlue() * 255 * factor);
            return String.format(java.util.Locale.ROOT, "#%02X%02X%02X",
                    Math.max(0, Math.min(255, r)),
                    Math.max(0, Math.min(255, g)),
                    Math.max(0, Math.min(255, b)));
        } catch (Exception e) {
            return "#0F172A";
        }
    }

    private void applyHeaderAndButtonVisuals(String rawHex, String headerStyle, String btnStyle) {
        String hex = (rawHex != null && rawHex.matches("^#[0-9a-fA-F]{6}$")) ? rawHex : "#2563EB";
        String darkHex = darkenHex(hex, 0.42);
        String deepHex = darkenHex(hex, 0.22);
        String styleMode = headerStyle == null ? "Gradient Accent" : headerStyle;
        String buttonMode = btnStyle == null ? "Modern Windows 11" : btnStyle;

        if (customHeaderBar != null) {
            String barCss = switch (styleMode) {
                case "Glass Dark" ->
                        "-fx-background-color: #0b0e17; "
                        + "-fx-border-color: transparent transparent " + hex + "66 transparent; "
                        + "-fx-border-width: 0 0 1 0;";
                case "Solid Custom" ->
                        "-fx-background-color: " + darkHex + "; "
                        + "-fx-border-color: transparent transparent " + hex + " transparent; "
                        + "-fx-border-width: 0 0 1.2 0;";
                case "Cyber Neon" ->
                        "-fx-background-color: linear-gradient(to right, #090d16, " + deepHex + "); "
                        + "-fx-border-color: transparent transparent " + hex + " transparent; "
                        + "-fx-border-width: 0 0 2 0;";
                default -> // "Gradient Accent"
                        "-fx-background-color: linear-gradient(to right, #0d111c 0%, " + deepHex + " 55%, " + darkHex + " 100%); "
                        + "-fx-border-color: transparent transparent " + hex + "88 transparent; "
                        + "-fx-border-width: 0 0 1.2 0;";
            };
            customHeaderBar.setStyle(barCss);
        }

        if (headerLogoDot != null) {
            headerLogoDot.setStyle("-fx-background-color: linear-gradient(to bottom right, " + hex + ", #14b8a6); -fx-background-radius: 5;");
        }
        if (headerVersionBadge != null) {
            headerVersionBadge.setStyle("-fx-background-color: " + hex + "33; -fx-border-color: " + hex + "77; "
                    + "-fx-border-radius: 8; -fx-background-radius: 8; -fx-text-fill: #f8fafc; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 1 7 1 7;");
        }

        // Apply Window Control Buttons style ("Modern Windows 11", "Mac Traffic Lights", or "Cyber Glow")
        if (windowMinButton == null || windowMaxButton == null || windowCloseButton == null) return;

        String maxSymbol = customMaximized ? "❐" : "□";
        if ("Mac Traffic Lights".equalsIgnoreCase(buttonMode)) {
            windowControlsBox.setSpacing(7);
            styleTrafficLightButton(windowMinButton, "#F59E0B", "#D97706", "—");
            styleTrafficLightButton(windowMaxButton, "#10B981", "#059669", maxSymbol);
            styleTrafficLightButton(windowCloseButton, "#EF4444", "#DC2626", "✕");
        } else if ("Cyber Glow".equalsIgnoreCase(buttonMode)) {
            windowControlsBox.setSpacing(5);
            styleCyberWindowButton(windowMinButton, hex, false, "—");
            styleCyberWindowButton(windowMaxButton, hex, false, maxSymbol);
            styleCyberWindowButton(windowCloseButton, "#EF4444", true, "✕");
        } else {
            // "Modern Windows 11"
            windowControlsBox.setSpacing(4);
            styleModernWin11Button(windowMinButton, false, "—");
            styleModernWin11Button(windowMaxButton, false, maxSymbol);
            styleModernWin11Button(windowCloseButton, true, "✕");
        }
    }

    private void styleModernWin11Button(Button btn, boolean isClose, String symbol) {
        btn.setMinSize(isClose ? 38 : 36, 28);
        btn.setPrefSize(isClose ? 38 : 36, 28);
        btn.setMaxSize(isClose ? 38 : 36, 28);
        btn.setText(symbol);
        String base = "-fx-background-color: transparent; -fx-text-fill: #cbd5e1; -fx-font-size: 12px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 0; -fx-cursor: hand;";
        String hover = isClose
                ? "-fx-background-color: #ef4444; -fx-text-fill: #ffffff; -fx-font-size: 12px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 0; -fx-cursor: hand;"
                : "-fx-background-color: rgba(255,255,255,0.16); -fx-text-fill: #ffffff; -fx-font-size: 12px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 0; -fx-cursor: hand;";
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> btn.setStyle(hover));
        btn.setOnMouseExited(e -> btn.setStyle(base));
    }

    private void styleTrafficLightButton(Button btn, String colorHex, String borderHex, String symbol) {
        btn.setMinSize(14, 14);
        btn.setPrefSize(14, 14);
        btn.setMaxSize(14, 14);
        btn.setText("");
        String base = "-fx-background-color: " + colorHex + "; -fx-border-color: " + borderHex + "; -fx-border-width: 1; "
                + "-fx-background-radius: 10; -fx-border-radius: 10; -fx-padding: 0; -fx-cursor: hand;";
        String hover = "-fx-background-color: " + colorHex + "; -fx-border-color: rgba(255,255,255,0.65); -fx-border-width: 1.2; "
                + "-fx-background-radius: 10; -fx-border-radius: 10; -fx-padding: 0; -fx-cursor: hand; "
                + "-fx-effect: dropshadow(one-pass-box, " + colorHex + "AA, 6, 0.3, 0, 0);";
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> {
            btn.setText("");
            btn.setStyle(hover);
        });
        btn.setOnMouseExited(e -> {
            btn.setText("");
            btn.setStyle(base);
        });
    }

    private void styleCyberWindowButton(Button btn, String glowHex, boolean isClose, String symbol) {
        btn.setMinSize(34, 26);
        btn.setPrefSize(34, 26);
        btn.setMaxSize(34, 26);
        btn.setText(symbol);
        String base = "-fx-background-color: rgba(15,23,42,0.75); -fx-border-color: " + glowHex + "88; -fx-border-width: 1; "
                + "-fx-background-radius: 6; -fx-border-radius: 6; -fx-text-fill: #e2e8f0; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 0; -fx-cursor: hand;";
        String hover = "-fx-background-color: " + glowHex + "; -fx-border-color: " + glowHex + "; -fx-border-width: 1; "
                + "-fx-background-radius: 6; -fx-border-radius: 6; -fx-text-fill: #ffffff; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 0; -fx-cursor: hand;";
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> btn.setStyle(hover));
        btn.setOnMouseExited(e -> btn.setStyle(base));
    }

    private static boolean isEventInsideButton(javafx.event.EventTarget target) {
        if (!(target instanceof javafx.scene.Node node)) return false;
        while (node != null) {
            if (node instanceof ButtonBase) return true;
            node = node.getParent();
        }
        return false;
    }

    private void toggleWindowMaximize() {
        javafx.stage.Stage st = resolveStage();
        if (st == null) return;
        if (!customMaximized) {
            restoreX = Double.isNaN(st.getX()) ? 100 : st.getX();
            restoreY = Double.isNaN(st.getY()) ? 100 : st.getY();
            restoreW = Double.isNaN(st.getWidth()) || st.getWidth() < 860 ? 1280 : st.getWidth();
            restoreH = Double.isNaN(st.getHeight()) || st.getHeight() < 540 ? 720 : st.getHeight();
            var screens = javafx.stage.Screen.getScreensForRectangle(restoreX, restoreY, restoreW, restoreH);
            javafx.stage.Screen scr = screens.isEmpty() ? javafx.stage.Screen.getPrimary() : screens.get(0);
            javafx.geometry.Rectangle2D vb = scr.getVisualBounds();
            st.setX(vb.getMinX());
            st.setY(vb.getMinY());
            st.setWidth(vb.getWidth());
            st.setHeight(vb.getHeight());
            customMaximized = true;
            if (rootBorderPane != null) rootBorderPane.setStyle("-fx-border-width: 0;");
        } else {
            st.setX(restoreX);
            st.setY(restoreY);
            st.setWidth(Math.max(st.getMinWidth(), restoreW));
            st.setHeight(Math.max(st.getMinHeight(), restoreH));
            customMaximized = false;
            if (rootBorderPane != null) rootBorderPane.setStyle("");
        }
        LauncherSettings s = LauncherConfig.loadSettings();
        applyHeaderAndButtonVisuals(s.getHeaderColor(), s.getHeaderStyle(), s.getWindowButtonStyle());
    }

    private void showHeaderQuickStylePopup() {
        if (activeAccountPopup != null && activeAccountPopup.isShowing()) activeAccountPopup.hide();
        if (activeHeaderStylePopup != null && activeHeaderStylePopup.isShowing()) {
            activeHeaderStylePopup.hide();
            return;
        }
        if (headerQuickStyleButton == null || headerQuickStyleButton.getScene() == null) return;

        javafx.stage.Popup popup = new javafx.stage.Popup();
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
        activeHeaderStylePopup = popup;

        LauncherSettings cur = LauncherConfig.loadSettings();

        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(9);
        box.setPrefWidth(260);
        box.setStyle("-fx-background-color: #151922; -fx-background-radius: 12; -fx-border-color: #2B3548; "
                + "-fx-border-width: 1.2; -fx-border-radius: 12; -fx-padding: 12; "
                + "-fx-effect: dropshadow(one-pass-box, rgba(0,0,0,0.65), 18, 0.25, 0, 5);");

        Label title = new Label("HEADER COLOR & STYLE");
        title.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 10px; -fx-font-weight: bold;");

        javafx.scene.layout.HBox swatches = new javafx.scene.layout.HBox(6);
        swatches.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        for (String[] preset : HEADER_COLOR_PRESETS) {
            String hex = preset[1];
            Button sw = new Button();
            sw.setMinSize(22, 22);
            sw.setPrefSize(22, 22);
            sw.setMaxSize(22, 22);
            sw.setStyle("-fx-background-color: " + hex + "; -fx-background-radius: 11; "
                    + "-fx-border-color: rgba(255,255,255,0.5); -fx-border-radius: 11; -fx-border-width: 1; -fx-cursor: hand;");
            Tooltip.install(sw, new Tooltip(preset[0]));
            sw.setOnAction(ev -> updateAndSaveHeaderColor(hex));
            swatches.getChildren().add(sw);
        }

        ComboBox<String> styleBox = new ComboBox<>();
        styleBox.getItems().setAll("Gradient Accent", "Glass Dark", "Solid Custom", "Cyber Neon");
        styleBox.getSelectionModel().select(cur.getHeaderStyle());
        styleBox.setMaxWidth(Double.MAX_VALUE);
        styleBox.getStyleClass().add("version-dropdown");
        styleBox.setOnAction(ev -> {
            String val = styleBox.getValue();
            if (val != null) {
                if (headerStyleComboBox != null) headerStyleComboBox.getSelectionModel().select(val);
                else {
                    LauncherSettings s = LauncherConfig.loadSettings();
                    s.setHeaderStyle(val);
                    LauncherConfig.saveSettings(s);
                    applyHeaderAndButtonVisuals(s.getHeaderColor(), s.getHeaderStyle(), s.getWindowButtonStyle());
                }
            }
        });

        ComboBox<String> btnStyleBox = new ComboBox<>();
        btnStyleBox.getItems().setAll("Modern Windows 11", "Mac Traffic Lights", "Cyber Glow");
        btnStyleBox.getSelectionModel().select(cur.getWindowButtonStyle());
        btnStyleBox.setMaxWidth(Double.MAX_VALUE);
        btnStyleBox.getStyleClass().add("version-dropdown");
        btnStyleBox.setOnAction(ev -> {
            String val = btnStyleBox.getValue();
            if (val != null) {
                if (windowButtonStyleComboBox != null) windowButtonStyleComboBox.getSelectionModel().select(val);
                else {
                    LauncherSettings s = LauncherConfig.loadSettings();
                    s.setWindowButtonStyle(val);
                    LauncherConfig.saveSettings(s);
                    applyHeaderAndButtonVisuals(s.getHeaderColor(), s.getHeaderStyle(), s.getWindowButtonStyle());
                }
            }
        });

        Label styleLbl = new Label("Header Style");
        styleLbl.setStyle("-fx-text-fill: #cbd5e1; -fx-font-size: 11px;");
        Label btnLbl = new Label("Min / Max / Close Buttons");
        btnLbl.setStyle("-fx-text-fill: #cbd5e1; -fx-font-size: 11px;");

        box.getChildren().addAll(title, swatches, styleLbl, styleBox, btnLbl, btnStyleBox);
        popup.getContent().add(box);

        javafx.geometry.Bounds b = headerQuickStyleButton.localToScreen(headerQuickStyleButton.getBoundsInLocal());
        double x = b != null ? Math.max(10, b.getMaxX() - 260) : 800;
        double y = b != null ? b.getMaxY() + 6 : 44;
        popup.show(headerQuickStyleButton.getScene().getWindow(), x, y);
    }

    private void installStageEdgeResize(javafx.stage.Stage stage) {
        javafx.scene.Scene scene = stage.getScene();
        if (scene == null) return;

        scene.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_MOVED, e -> {
            if (customMaximized || isEventInsideButton(e.getTarget())) {
                resizeMask = 0;
                scene.setCursor(javafx.scene.Cursor.DEFAULT);
                return;
            }
            double x = e.getSceneX(), y = e.getSceneY();
            double w = scene.getWidth(), h = scene.getHeight();
            int mask = 0;
            if (y < RESIZE_MARGIN) mask |= 1;
            else if (y > h - RESIZE_MARGIN) mask |= 2;
            if (x < RESIZE_MARGIN) mask |= 4;
            else if (x > w - RESIZE_MARGIN) mask |= 8;
            resizeMask = mask;

            javafx.scene.Cursor c = switch (mask) {
                case 1 -> javafx.scene.Cursor.N_RESIZE;
                case 2 -> javafx.scene.Cursor.S_RESIZE;
                case 4 -> javafx.scene.Cursor.W_RESIZE;
                case 8 -> javafx.scene.Cursor.E_RESIZE;
                case 5 -> javafx.scene.Cursor.NW_RESIZE;
                case 9 -> javafx.scene.Cursor.NE_RESIZE;
                case 6 -> javafx.scene.Cursor.SW_RESIZE;
                case 10 -> javafx.scene.Cursor.SE_RESIZE;
                default -> javafx.scene.Cursor.DEFAULT;
            };
            scene.setCursor(c);
        });

        scene.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            if (isEventInsideButton(e.getTarget())) {
                resizeMask = 0;
                return;
            }
            if (resizeMask == 0 || customMaximized) return;
            resizeStartScreenX = e.getScreenX();
            resizeStartScreenY = e.getScreenY();
            resizeStartWinX = stage.getX();
            resizeStartWinY = stage.getY();
            resizeStartWinW = stage.getWidth();
            resizeStartWinH = stage.getHeight();
        });

        scene.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_DRAGGED, e -> {
            if (resizeMask == 0 || customMaximized) return;
            double dx = e.getScreenX() - resizeStartScreenX;
            double dy = e.getScreenY() - resizeStartScreenY;
            double minW = Math.max(860, stage.getMinWidth());
            double minH = Math.max(540, stage.getMinHeight());

            if ((resizeMask & 8) != 0) {
                stage.setWidth(Math.max(minW, resizeStartWinW + dx));
            }
            if ((resizeMask & 2) != 0) {
                stage.setHeight(Math.max(minH, resizeStartWinH + dy));
            }
            if ((resizeMask & 4) != 0) {
                double newW = Math.max(minW, resizeStartWinW - dx);
                stage.setX(resizeStartWinX + (resizeStartWinW - newW));
                stage.setWidth(newW);
            }
            if ((resizeMask & 1) != 0) {
                double newH = Math.max(minH, resizeStartWinH - dy);
                stage.setY(resizeStartWinY + (resizeStartWinH - newH));
                stage.setHeight(newH);
            }
            e.consume();
        });
    }

    private ScrollPane activeScrollPane = null;
    private javafx.animation.Timeline holdScrollTimeline = null;
    private javafx.animation.Timeline stepScrollTimeline = null;

    private void setQuickScrollTarget(ScrollPane target) {
        activeScrollPane = target;
        if (quickScrollBar != null) {
            boolean show = (target != null);
            quickScrollBar.setVisible(show);
            quickScrollBar.setManaged(show);
        }
    }

    private void setupEasyMouseScrolling() {
        versionComboBox.setVisibleRowCount(11);
        modLoaderComboBox.setVisibleRowCount(8);
        fabricLoaderVersionComboBox.setVisibleRowCount(11);

        installTouchDragOnScrollPane(settingsView);
        installTouchDragOnScrollPane(installationsScrollPane);
        installTouchDragOnScrollPane(modpacksScrollPane);
        installTouchDragOnScrollPane(modpackBrowseScrollPane);
        installTouchDragOnScrollPane(browseModsScrollPane);
        installTouchDragOnScrollPane(resourcePacksScrollPane);

        installComboPopupEasyScroll(versionComboBox);
        installComboPopupEasyScroll(modLoaderComboBox);
        installComboPopupEasyScroll(fabricLoaderVersionComboBox);

        setupQuickScrollButton(quickScrollUpButton, -1.0);
        setupQuickScrollButton(quickScrollDownButton, 1.0);
    }

    private void setupQuickScrollButton(Button btn, double direction) {
        if (btn == null) return;
        Tooltip.install(btn, new Tooltip(direction < 0
                ? "Click or hold to scroll UP (or drag any page with left mouse button)"
                : "Click or hold to scroll DOWN (or drag any page with left mouse button)"));
        btn.setOnAction(e -> stepActiveScrollPane(direction * 190.0));
        btn.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() != javafx.scene.input.MouseButton.PRIMARY) return;
            if (holdScrollTimeline != null) holdScrollTimeline.stop();
            holdScrollTimeline = new javafx.animation.Timeline(
                    new javafx.animation.KeyFrame(javafx.util.Duration.millis(28),
                            ev -> stepActiveScrollPane(direction * 32.0))
            );
            holdScrollTimeline.setDelay(javafx.util.Duration.millis(200));
            holdScrollTimeline.setCycleCount(javafx.animation.Animation.INDEFINITE);
            holdScrollTimeline.play();
        });
        btn.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_RELEASED, e -> {
            if (holdScrollTimeline != null) {
                holdScrollTimeline.stop();
            }
        });
    }

    private void stepActiveScrollPane(double deltaPixels) {
        ScrollPane sp = activeScrollPane;
        if (sp == null || sp.getContent() == null) return;
        double contentH = sp.getContent().getBoundsInLocal().getHeight();
        double viewportH = sp.getViewportBounds().getHeight();
        double scrollable = Math.max(1.0, contentH - viewportH);
        double targetV = Math.max(0.0, Math.min(1.0, sp.getVvalue() + (deltaPixels / scrollable)));
        if (stepScrollTimeline != null) {
            stepScrollTimeline.stop();
        }
        stepScrollTimeline = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.millis(95),
                        new javafx.animation.KeyValue(sp.vvalueProperty(), targetV, javafx.animation.Interpolator.EASE_OUT))
        );
        stepScrollTimeline.play();
    }

    /**
     * Enables smartphone / PojavLauncher-style left-click grab-and-drag scrolling on any ScrollPane
     * so the user can scroll smoothly by dragging anywhere on the page without a middle mouse wheel.
     */
    private void installTouchDragOnScrollPane(ScrollPane sp) {
        if (sp == null) return;
        final double[] dragStartY = {0.0};
        final double[] dragStartV = {0.0};
        final boolean[] isDragging = {false};

        sp.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() != javafx.scene.input.MouseButton.PRIMARY) return;
            if (isInteractiveInputTarget(e.getTarget())) return;
            dragStartY[0] = e.getScreenY();
            dragStartV[0] = sp.getVvalue();
            isDragging[0] = false;
        });

        sp.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_DRAGGED, e -> {
            if (!e.isPrimaryButtonDown()) return;
            if (isInteractiveInputTarget(e.getTarget())) return;
            double dy = dragStartY[0] - e.getScreenY();
            if (!isDragging[0] && Math.abs(dy) > 6.0) {
                isDragging[0] = true;
            }
            if (isDragging[0] && sp.getContent() != null) {
                double contentH = sp.getContent().getBoundsInLocal().getHeight();
                double viewportH = sp.getViewportBounds().getHeight();
                double scrollable = Math.max(1.0, contentH - viewportH);
                double newV = Math.max(0.0, Math.min(1.0, dragStartV[0] + (dy / scrollable)));
                sp.setVvalue(newV);
                e.consume();
            }
        });

        sp.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_CLICKED, e -> {
            if (isDragging[0]) {
                isDragging[0] = false;
                e.consume();
            }
        });
    }

    private static boolean isInteractiveInputTarget( javafx.event.EventTarget target) {
        if (!(target instanceof javafx.scene.Node node)) return false;
        javafx.scene.Node cur = node;
        while (cur != null) {
            if (cur instanceof ButtonBase
                    || cur instanceof Slider
                    || cur instanceof TextInputControl
                    || cur instanceof ScrollBar
                    || cur instanceof ColorPicker
                    || cur instanceof ComboBoxBase<?>) {
                return true;
            }
            cur = cur.getParent();
        }
        return false;
    }

    /**
     * Attaches hover-edge auto-scrolling and wide visible scrollbar support to a ComboBox popup ListView
     * so users can scroll long version lists without a mouse wheel or arrow keys.
     */
    private void installComboPopupEasyScroll(ComboBox<?> combo) {
        if (combo == null) return;
        combo.showingProperty().addListener((obs, wasShowing, isShowing) -> {
            if (!isShowing) return;
            Platform.runLater(() -> {
                if (combo.getSkin() instanceof javafx.scene.control.skin.ComboBoxListViewSkin<?> skin) {
                    javafx.scene.Node popupContent = skin.getPopupContent();
                    if (popupContent instanceof ListView<?> lv) {
                        if (lv.getProperties().putIfAbsent("kpe.easyScroll", Boolean.TRUE) == null) {
                            javafx.scene.Node vbarNode = lv.lookup(".scroll-bar:vertical");
                            if (vbarNode instanceof ScrollBar vbar) {
                                vbar.setUnitIncrement(0.08);
                                vbar.setBlockIncrement(0.30);
                            }
                        }
                        int selectedIdx = combo.getSelectionModel().getSelectedIndex();
                        if (selectedIdx >= 0) {
                            lv.scrollTo(Math.max(0, selectedIdx - 3));
                        }
                    }
                }
            });
        });
    }

    private void hideAllViews() {
        playView.setVisible(false);
        playView.setManaged(false);
        settingsView.setVisible(false);
        settingsView.setManaged(false);
        installationsView.setVisible(false);
        installationsView.setManaged(false);
        modpacksView.setVisible(false);
        modpacksView.setManaged(false);
        browseModsView.setVisible(false);
        browseModsView.setManaged(false);
        if (resourcePacksView != null) {
            resourcePacksView.setVisible(false);
            resourcePacksView.setManaged(false);
        }
        if (capesView != null) {
            capesView.setVisible(false);
            capesView.setManaged(false);
        }
        stopCapesAnimation();
        setQuickScrollTarget(null);
    }

    private void animateViewIn(javafx.scene.Node view) {
        if (view == null) return;
        view.setOpacity(0.0);
        view.setTranslateY(6.0);
        javafx.animation.Interpolator spline = javafx.animation.Interpolator.SPLINE(0.22, 1.0, 0.36, 1.0);
        javafx.animation.Timeline tl = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.millis(140),
                        new javafx.animation.KeyValue(view.opacityProperty(), 1.0, spline),
                        new javafx.animation.KeyValue(view.translateYProperty(), 0.0, spline))
        );
        tl.play();
    }

    private void showPlayView() {
        hideAllViews();
        playView.setVisible(true);
        playView.setManaged(true);
        animateViewIn(playView);
    }

    private javafx.animation.Timeline settingsStaggerTimeline;

    private void showSettingsView() {
        hideAllViews();
        settingsView.setVisible(true);
        settingsView.setManaged(true);
        setQuickScrollTarget(settingsView);
        settingsView.setOpacity(1.0);
        settingsView.setTranslateY(0.0);

        if (settingsStaggerTimeline != null) {
            settingsStaggerTimeline.stop();
        }
        animateViewIn(settingsView);
    }

    private int myGamesLoadGeneration = 0;

    private void showInstallationsView() {
        hideAllViews();
        installationsView.setVisible(true);
        installationsView.setManaged(true);
        setQuickScrollTarget(installationsScrollPane);
        animateViewIn(installationsView);
        refreshMyGamesAsync();
    }

    private void refreshMyGamesAsync() {
        final int gen = ++myGamesLoadGeneration;
        if (installationsListBox != null && installationsListBox.getChildren().isEmpty()) {
            Label loading = new Label("Scanning installed versions...");
            loading.getStyleClass().add("status-label");
            installationsListBox.getChildren().add(loading);
        }
        startDaemon(() -> {
            List<site.kpeclub.launcher.model.InstalledVersion> found = scanInstallationsBackground();
            Platform.runLater(() -> {
                if (gen != myGamesLoadGeneration) return;
                renderInstallationsList(found, gen);
            });
        }, "kpe-my-games-scan");
    }

    private void showModpacksView() {
        hideAllViews();
        modpacksView.setVisible(true);
        modpacksView.setManaged(true);
        updateModpackMatchMcLabel();
        boolean showingBrowse = modpackBrowsePane != null && modpackBrowsePane.isVisible();
        setQuickScrollTarget(showingBrowse ? modpackBrowseScrollPane : modpacksScrollPane);
        animateViewIn(modpacksView);
        loadModpacksList();
        if (!modpackBrowseLoadedOnce) {
            modpackBrowseLoadedOnce = true;
            runModpackSearch();
        }
    }

    private String resolveModrinthLoaderForBrowse() {
        String sel = modLoaderComboBox.getSelectionModel().getSelectedItem();
        if (sel == null) return "fabric";
        return switch (sel) {
            case "Forge" -> "forge";
            case "NeoForge" -> "neoforge";
            case "Quilt" -> "quilt";
            default -> "fabric";
        };
    }

    private void showBrowseModsView() {
        hideAllViews();
        browseModsView.setVisible(true);
        browseModsView.setManaged(true);
        setQuickScrollTarget(browseModsScrollPane);
        animateViewIn(browseModsView);
        String mcVersion = versionComboBox.getSelectionModel().getSelectedItem();
        String loaderSlug = resolveModrinthLoaderForBrowse();
        String loaderDisplay = switch (loaderSlug) {
            case "forge" -> "Forge";
            case "neoforge" -> "NeoForge";
            case "quilt" -> "Quilt";
            default -> "Fabric";
        };
        String selectedUiLoader = modLoaderComboBox.getSelectionModel().getSelectedItem();
        String displayLabel = "KPE Client".equals(selectedUiLoader) ? "KPE Client (Fabric)" : loaderDisplay;
        browseModsContextLabel.setText(mcVersion != null
                ? displayLabel + " mods that work with Minecraft " + mcVersion + ". One click installs them."
                : "Choose a Minecraft version on the Play screen first.");
        updateModsBanner();
        refreshCustomModsFolderBar();
        String key = mcVersion + "|" + loaderSlug;
        if (!key.equals(modBrowseLoadedFor)) {
            modBrowseLoadedFor = key;
            runModSearch();
        }
    }

    private void showResourcePacksView() {
        hideAllViews();
        if (resourcePacksView != null) {
            resourcePacksView.setVisible(true);
            resourcePacksView.setManaged(true);
            setQuickScrollTarget(resourcePacksScrollPane);
            animateViewIn(resourcePacksView);
        }
        String mcVersion = versionComboBox.getSelectionModel().getSelectedItem();
        if (resourcePacksContextLabel != null) {
            resourcePacksContextLabel.setText(mcVersion != null
                    ? "Resource packs that work with Minecraft " + mcVersion + ". Install from Modrinth or import a local .zip file."
                    : "Choose a Minecraft version on the Play screen first, or import a local .zip file.");
        }
        String rpKey = mcVersion == null ? "" : mcVersion;
        if (!rpKey.equals(rpBrowseLoadedFor)) {
            rpBrowseLoadedFor = rpKey;
            runResourcePackSearch();
        }
    }

    // ---------------- Capes tab ----------------

    private void stopCapesAnimation() {
        if (capesAnimTimeline != null) {
            capesAnimTimeline.stop();
            capesAnimTimeline = null;
        }
    }

    private void showCapesView() {
        hideAllViews();
        if (capesView != null) {
            capesView.setVisible(true);
            capesView.setManaged(true);
            setQuickScrollTarget(capesScrollPane);
            animateViewIn(capesView);
        }
        refreshCapesView();
    }

    private void refreshCapesView() {
        stopCapesAnimation();
        var state = site.kpeclub.launcher.util.CapeManager.loadState();
        String equippedName = site.kpeclub.launcher.util.CapeManager.getEquippedDisplayName(state);
        if (capesEquippedLabel != null) {
            capesEquippedLabel.setText(state.enabled ? "Equipped: " + equippedName : "None (Vanilla)");
            capesEquippedLabel.getStyleClass().removeAll("cape-badge-equipped", "cape-badge-static", "cape-badge-disable");
            capesEquippedLabel.getStyleClass().add(state.enabled ? "cape-badge-equipped" : "cape-badge-static");
            if (state.enabled) {
                capesEquippedLabel.setCursor(javafx.scene.Cursor.HAND);
                capesEquippedLabel.setTooltip(new Tooltip("Click to disable cape"));
                capesEquippedLabel.setOnMouseEntered(e -> {
                    capesEquippedLabel.setText("Disable: " + equippedName);
                    capesEquippedLabel.getStyleClass().remove("cape-badge-equipped");
                    if (!capesEquippedLabel.getStyleClass().contains("cape-badge-disable")) {
                        capesEquippedLabel.getStyleClass().add("cape-badge-disable");
                    }
                });
                capesEquippedLabel.setOnMouseExited(e -> {
                    capesEquippedLabel.setText("Equipped: " + equippedName);
                    capesEquippedLabel.getStyleClass().remove("cape-badge-disable");
                    if (!capesEquippedLabel.getStyleClass().contains("cape-badge-equipped")) {
                        capesEquippedLabel.getStyleClass().add("cape-badge-equipped");
                    }
                });
                capesEquippedLabel.setOnMouseClicked(e -> {
                    site.kpeclub.launcher.util.CapeManager.disableCape();
                    refreshCapesView();
                    if (consoleLabel != null) {
                        consoleLabel.setText("KPE cape disabled (using vanilla cape / none).");
                    }
                });
            } else {
                capesEquippedLabel.setCursor(javafx.scene.Cursor.DEFAULT);
                capesEquippedLabel.setTooltip(null);
                capesEquippedLabel.setOnMouseEntered(null);
                capesEquippedLabel.setOnMouseExited(null);
                capesEquippedLabel.setOnMouseClicked(null);
            }
        }

        java.util.List<Runnable> animUpdaters = new java.util.ArrayList<>();

        javafx.scene.image.Image[] activeFrames = null;
        int activeDelayMs = 110;
        String sub = "Click any official animated or static KPE cape below to enable or disable it.";
        if (state.enabled && state.selectedId != null && !state.selectedId.isBlank()) {
            var builtIn = site.kpeclub.launcher.util.CapeManager.findBuiltIn(state.selectedId);
            if (builtIn != null) {
                activeFrames = site.kpeclub.launcher.util.CapeManager.loadPreviewFrames(builtIn, 70, 112);
                activeDelayMs = builtIn.frameDelayMs() > 0 ? builtIn.frameDelayMs() : 110;
                String kindTag = builtIn.animated() ? "Animated Cape" : "Static Cape";
                sub = kindTag + " — " + builtIn.subtitle() + " (Active in KPE Client 1.16.5 & 1.21.11).";
            }
        }
        if (capesPreviewImage != null) {
            if (activeFrames != null && activeFrames.length > 0) {
                capesPreviewImage.setImage(activeFrames[0]);
                if (activeFrames.length > 1) {
                    final javafx.scene.image.Image[] fRef = activeFrames;
                    final int delayRef = activeDelayMs;
                    animUpdaters.add(() -> {
                        int idx = (int) ((System.currentTimeMillis() / delayRef) % fRef.length);
                        capesPreviewImage.setImage(fRef[idx]);
                    });
                }
            } else {
                capesPreviewImage.setImage(null);
            }
        }
        if (capesPreviewTitleLabel != null) {
            capesPreviewTitleLabel.setText(state.enabled ? equippedName : "No Cape Equipped");
        }
        if (capesPreviewSubLabel != null) capesPreviewSubLabel.setText(sub);

        if (capesAnimGalleryPane != null) capesAnimGalleryPane.getChildren().clear();
        if (capesGalleryPane != null) capesGalleryPane.getChildren().clear();

        for (var cape : site.kpeclub.launcher.util.CapeManager.BUILT_IN_CAPES) {
            boolean equipped = state.enabled && cape.id().equals(state.selectedId);
            javafx.scene.image.Image[] frames = site.kpeclub.launcher.util.CapeManager.loadPreviewFrames(cape, 60, 96);
            javafx.scene.layout.VBox card = buildCapeCard(cape, frames, equipped, animUpdaters);
            if (cape.animated() && capesAnimGalleryPane != null) {
                capesAnimGalleryPane.getChildren().add(card);
            } else if (capesGalleryPane != null) {
                capesGalleryPane.getChildren().add(card);
            }
        }

        if (!animUpdaters.isEmpty()) {
            capesAnimTimeline = new javafx.animation.Timeline(
                    new javafx.animation.KeyFrame(javafx.util.Duration.millis(90), e -> {
                        for (Runnable r : animUpdaters) r.run();
                    })
            );
            capesAnimTimeline.setCycleCount(javafx.animation.Animation.INDEFINITE);
            capesAnimTimeline.play();
        }
    }

    private javafx.scene.layout.VBox buildCapeCard(
            site.kpeclub.launcher.util.CapeManager.BuiltInCape cape,
            javafx.scene.image.Image[] frames,
            boolean equipped,
            java.util.List<Runnable> animUpdaters) {
        javafx.scene.layout.VBox card = new javafx.scene.layout.VBox(8);
        card.setAlignment(javafx.geometry.Pos.CENTER);
        card.setPrefWidth(148);
        card.getStyleClass().add("cape-card");
        if (equipped) card.getStyleClass().add("cape-card-equipped");

        javafx.scene.layout.StackPane previewFrame = new javafx.scene.layout.StackPane();
        previewFrame.setMinSize(72, 108);
        previewFrame.setMaxSize(72, 108);
        previewFrame.setStyle("-fx-background-color: rgba(2, 6, 23, 0.72); -fx-background-radius: 8; -fx-padding: 6;");
        javafx.scene.image.ImageView iv = new javafx.scene.image.ImageView(frames != null && frames.length > 0 ? frames[0] : null);
        iv.setFitWidth(60);
        iv.setFitHeight(96);
        iv.setPreserveRatio(true);
        iv.setSmooth(false);
        previewFrame.getChildren().add(iv);

        if (cape.animated() && frames != null && frames.length > 1) {
            final int delayMs = cape.frameDelayMs() > 0 ? cape.frameDelayMs() : 110;
            animUpdaters.add(() -> {
                int idx = (int) ((System.currentTimeMillis() / delayMs) % frames.length);
                iv.setImage(frames[idx]);
            });
        }

        Label titleLbl = new Label(cape.name());
        titleLbl.setStyle("-fx-text-fill: #F8FAFC; -fx-font-weight: bold; -fx-font-size: 12px;");
        titleLbl.setMaxWidth(128);
        titleLbl.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);

        Label badgeLbl = new Label(equipped ? "EQUIPPED" : (cape.animated() ? "ANIMATED" : "STATIC"));
        badgeLbl.getStyleClass().add(equipped ? "cape-badge-equipped" : (cape.animated() ? "cape-badge-anim" : "cape-badge-static"));

        if (equipped) {
            card.setOnMouseEntered(e -> {
                badgeLbl.setText("CLICK TO DISABLE");
                badgeLbl.getStyleClass().remove("cape-badge-equipped");
                if (!badgeLbl.getStyleClass().contains("cape-badge-disable")) {
                    badgeLbl.getStyleClass().add("cape-badge-disable");
                }
            });
            card.setOnMouseExited(e -> {
                badgeLbl.setText("EQUIPPED");
                badgeLbl.getStyleClass().remove("cape-badge-disable");
                if (!badgeLbl.getStyleClass().contains("cape-badge-equipped")) {
                    badgeLbl.getStyleClass().add("cape-badge-equipped");
                }
            });
        }

        card.setOnMouseClicked(e -> {
            if (e.getClickCount() == 1) {
                boolean nowEnabled = site.kpeclub.launcher.util.CapeManager.toggleCape(cape.id());
                refreshCapesView();
                if (consoleLabel != null) {
                    consoleLabel.setText(nowEnabled
                            ? "Equipped cape: " + cape.name() + " (live hot-reload active in KPE Client)"
                            : "Disabled cape: " + cape.name() + " (using vanilla cape / none).");
                }
            }
        });

        card.getChildren().addAll(previewFrame, titleLbl, badgeLbl);
        return card;
    }

    // ---------------- Installations tab ----------------

    private void setupInstallationsTab() {
        installationsFolderLabel.setText(LauncherConfig.VERSIONS_DIR.toString());
        refreshInstallationsButton.setOnAction(e -> refreshMyGamesAsync());
    }

    // ---------------- Modpacks tab ----------------

    private void setupModpacksTab() {
        importModpackButton.setOnAction(e -> handleImportModpack());

        if (modpackBrowseTabBtn != null && modpackInstalledTabBtn != null) {
            ToggleGroup tabGroup = new ToggleGroup();
            modpackBrowseTabBtn.setToggleGroup(tabGroup);
            modpackInstalledTabBtn.setToggleGroup(tabGroup);
            modpackBrowseTabBtn.setSelected(true);
            tabGroup.selectedToggleProperty().addListener((obs, old, now) -> {
                if (now == null) { if (old != null) old.setSelected(true); return; }
                boolean browse = (now == modpackBrowseTabBtn);
                setModpackSubPane(browse);
            });
        }

        if (modpackCategoryBox != null) {
            ToggleGroup catGroup = new ToggleGroup();
            String[][] cats = {
                    {"Popular", null},
                    {"Optimization", "optimization"},
                    {"Adventure", "adventure"},
                    {"Lightweight", "lightweight"},
                    {"Magic", "magic"},
                    {"Technology", "technology"}
            };
            for (String[] c : cats) {
                ToggleButton chip = new ToggleButton(c[0]);
                chip.getStyleClass().add("chip");
                chip.setToggleGroup(catGroup);
                chip.setUserData(c[1]);
                modpackCategoryBox.getChildren().add(chip);
            }
            ((ToggleButton) modpackCategoryBox.getChildren().get(0)).setSelected(true);
            catGroup.selectedToggleProperty().addListener((obs, old, now) -> {
                if (now == null) { if (old != null) old.setSelected(true); return; }
                modpackCategory = (String) now.getUserData();
                runModpackSearch();
            });
        }

        if (modpackSearchButton != null) {
            modpackSearchButton.setOnAction(e -> runModpackSearch());
        }
        if (modpackSearchField != null) {
            modpackSearchField.setOnAction(e -> runModpackSearch());
        }
        if (modpackLoaderComboBox != null) {
            modpackLoaderComboBox.getItems().setAll("All Loaders", "Fabric", "Quilt", "Forge", "NeoForge");
            modpackLoaderComboBox.getSelectionModel().select("All Loaders");
            modpackLoaderComboBox.setOnAction(e -> runModpackSearch());
        }
        if (modpackMatchMcCheckBox != null) {
            modpackMatchMcCheckBox.selectedProperty().addListener((obs, old, val) -> runModpackSearch());
        }
    }

    private void setModpackSubPane(boolean showBrowse) {
        if (modpackBrowsePane != null) {
            modpackBrowsePane.setVisible(showBrowse);
            modpackBrowsePane.setManaged(showBrowse);
        }
        if (modpackInstalledPane != null) {
            modpackInstalledPane.setVisible(!showBrowse);
            modpackInstalledPane.setManaged(!showBrowse);
        }
        setQuickScrollTarget(showBrowse ? modpackBrowseScrollPane : modpacksScrollPane);
        if (!showBrowse) {
            loadModpacksList();
        } else if (!modpackBrowseLoadedOnce) {
            modpackBrowseLoadedOnce = true;
            runModpackSearch();
        }
    }

    private String resolveModpackLoaderFilter() {
        if (modpackLoaderComboBox == null) return null;
        String sel = modpackLoaderComboBox.getSelectionModel().getSelectedItem();
        if (sel == null || "All Loaders".equals(sel)) return null;
        return sel.toLowerCase(java.util.Locale.ROOT);
    }

    private void updateModpackMatchMcLabel() {
        if (modpackMatchMcCheckBox == null) return;
        String mc = versionComboBox != null ? versionComboBox.getSelectionModel().getSelectedItem() : null;
        modpackMatchMcCheckBox.setText(mc != null ? "Only MC " + mc : "Match selected MC version");
    }

    private void runModpackSearch() {
        if (modpackSearchResultsBox == null) return;
        final int generation = ++modpackSearchGeneration;
        String query = modpackSearchField != null && modpackSearchField.getText() != null
                ? modpackSearchField.getText().trim() : "";
        String mcFilter = (modpackMatchMcCheckBox != null && modpackMatchMcCheckBox.isSelected() && versionComboBox != null)
                ? versionComboBox.getSelectionModel().getSelectedItem() : null;
        String loaderFilter = resolveModpackLoaderFilter();
        String loaderLabel = loaderFilter == null ? "Modrinth" : modpackLoaderComboBox.getSelectionModel().getSelectedItem();
        String category = modpackCategory;

        modpackSearchResultsBox.getChildren().clear();
        if (modpackSearchStatusLabel != null) {
            modpackSearchStatusLabel.setText(query.isEmpty()
                    ? "Loading popular " + (loaderFilter == null ? "" : loaderLabel + " ") + "modpacks" + (mcFilter != null ? " for Minecraft " + mcFilter : "") + "..."
                    : "Searching Modrinth modpacks...");
        }

        Task<List<site.kpeclub.launcher.model.ModSearchResult>> task = new Task<>() {
            @Override
            protected List<site.kpeclub.launcher.model.ModSearchResult> call() throws Exception {
                return new site.kpeclub.launcher.download.ModrinthClient().searchModpacks(query, mcFilter, loaderFilter, category);
            }
        };
        task.setOnSucceeded(e -> {
            if (generation != modpackSearchGeneration) return;
            var results = task.getValue();
            modpackSearchResultsBox.getChildren().clear();
            if (results.isEmpty()) {
                if (modpackSearchStatusLabel != null) {
                    modpackSearchStatusLabel.setText("No " + (loaderFilter == null ? "" : loaderLabel + " ") + "modpacks found"
                            + (mcFilter != null ? " for Minecraft " + mcFilter : "")
                            + ". Try another search term or change filters.");
                }
                return;
            }
            if (modpackSearchStatusLabel != null) {
                modpackSearchStatusLabel.setText(results.size() + " " + (loaderFilter == null ? "" : loaderLabel + " ") + "modpacks"
                        + (mcFilter != null ? " for Minecraft " + mcFilter : "") + ".");
            }
            modrinthIconFailed.clear(); // give transient icon download failures another chance
            java.util.List<java.util.function.Supplier<javafx.scene.Node>> cardFactories = new java.util.ArrayList<>();
            for (var r : results) {
                cardFactories.add(() -> buildModpackSearchCard(r, mcFilter, loaderFilter));
            }
            appendNodesOneByOne(modpackSearchResultsBox, cardFactories, 35, () -> generation != modpackSearchGeneration);
        });
        task.setOnFailed(e -> {
            if (generation == modpackSearchGeneration) {
                modpackBrowseLoadedOnce = false;
                if (modpackSearchStatusLabel != null) {
                    modpackSearchStatusLabel.setText("Could not load modpacks. Check your internet and try again.");
                }
            }
        });
        startDaemon(task, "kpe-modpack-search");
    }

    private site.kpeclub.launcher.model.ModpackInfo findInstalledModpackByTitle(String title) {
        if (title == null) return null;
        for (var p : LauncherConfig.loadModpacks()) {
            if (p.getName() != null && p.getName().equalsIgnoreCase(title)) {
                return p;
            }
        }
        return null;
    }

    private javafx.scene.layout.HBox buildModpackSearchCard(site.kpeclub.launcher.model.ModSearchResult result, String mcFilter, String loaderFilter) {
        javafx.scene.layout.StackPane icon = new javafx.scene.layout.StackPane();
        icon.getStyleClass().addAll("install-icon", "install-icon-fabric");
        icon.setMinSize(52, 52);
        icon.setMaxSize(52, 52);
        Label letter = new Label(result.getTitle().isEmpty() ? "P" : result.getTitle().substring(0, 1).toUpperCase());
        letter.getStyleClass().add("install-icon-letter");
        icon.getChildren().add(letter);
        loadCachedModrinthIcon(result.getIconUrl(), icon);

        Label name = new Label(result.getTitle());
        name.getStyleClass().add("install-name");
        name.setMinWidth(0);
        name.setMaxWidth(Double.MAX_VALUE);
        Label meta = new Label("by " + result.getAuthor() + "   ·   " + compactCount(result.getDownloads()) + " downloads   ·   " + (loaderFilter == null ? "Modrinth" : loaderFilter.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + loaderFilter.substring(1)));
        meta.getStyleClass().add("install-subtitle");
        meta.setMinWidth(0);
        meta.setMaxWidth(Double.MAX_VALUE);
        meta.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
        Label desc = new Label(result.getDescription());
        desc.getStyleClass().add("mod-desc");
        desc.setWrapText(true);
        desc.setMaxHeight(34);
        desc.setMinWidth(0);
        javafx.scene.layout.VBox text = new javafx.scene.layout.VBox(3, name, meta, desc);
        text.setMinWidth(0);
        javafx.scene.layout.HBox.setHgrow(text, javafx.scene.layout.Priority.ALWAYS);

        Button action = new Button();
        action.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        Button playBtn = new Button("Play");
        playBtn.getStyleClass().add("btn-play-small");
        playBtn.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);

        final site.kpeclub.launcher.model.ModpackInfo[] matchedRef = { null };
        Runnable refreshState = () -> {
            matchedRef[0] = findInstalledModpackByTitle(result.getTitle());
            boolean installed = matchedRef[0] != null;
            action.getStyleClass().removeAll("btn-play-small", "btn-installed");
            action.getStyleClass().add(installed ? "btn-installed" : "btn-play-small");
            action.setText(installed ? "Installed ✓" : "Install");
            action.setDisable(installed);
            playBtn.setVisible(installed);
            playBtn.setManaged(installed);
        };
        refreshState.run();

        playBtn.setOnAction(e -> {
            if (matchedRef[0] != null) handlePlayModpack(matchedRef[0]);
        });
        action.setOnAction(e -> handleInstallOnlineModpack(result, mcFilter, loaderFilter, action, refreshState));

        javafx.scene.layout.HBox buttons = new javafx.scene.layout.HBox(8, playBtn, action);
        buttons.setMinWidth(110);
        buttons.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);

        javafx.scene.layout.HBox card = new javafx.scene.layout.HBox(14, icon, text, buttons);
        card.getStyleClass().add("install-row");
        card.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return card;
    }

    private void handleInstallOnlineModpack(site.kpeclub.launcher.model.ModSearchResult result,
                                            String mcFilter,
                                            String loaderFilter,
                                            Button installBtn,
                                            Runnable refreshState) {
        installBtn.setDisable(true);
        installBtn.setText("Installing...");
        importModpackButton.setDisable(true);
        modpackImportProgress.setVisible(true);
        modpackImportProgress.setManaged(true);
        modpackImportProgress.setProgress(0.0);
        modpackImportStatusLabel.setText("Finding latest " + (loaderFilter == null ? "" : loaderFilter + " ") + "build for " + result.getTitle() + "...");

        Task<site.kpeclub.launcher.download.ModpackImporter.ImportResult> task = new Task<>() {
            @Override
            protected site.kpeclub.launcher.download.ModpackImporter.ImportResult call() throws Exception {
                site.kpeclub.launcher.download.ModrinthClient client = new site.kpeclub.launcher.download.ModrinthClient();
                var files = client.listVersions(result.getProjectId(), mcFilter, loaderFilter);
                site.kpeclub.launcher.download.ModrinthClient.ModFile chosen = null;
                for (var f : files) {
                    if (f.fileName() != null && f.fileName().toLowerCase(java.util.Locale.ROOT).endsWith(".mrpack")) {
                        chosen = f;
                        break;
                    }
                }
                if (chosen == null) {
                    throw new IllegalStateException("No " + (loaderFilter == null ? "" : loaderFilter + " ") + ".mrpack file available for " + result.getTitle()
                            + (mcFilter != null ? " on Minecraft " + mcFilter : "") + ".");
                }
                final String fileName = chosen.fileName();
                Platform.runLater(() -> modpackImportStatusLabel.setText("Downloading " + fileName + "..."));
                java.nio.file.Path mrpackPath = client.downloadModpackFile(chosen);
                try {
                    site.kpeclub.launcher.download.ModpackImporter importer =
                            new site.kpeclub.launcher.download.ModpackImporter();
                    return importer.importPack(mrpackPath, progress ->
                            Platform.runLater(() -> {
                                modpackImportProgress.setProgress(progress.fraction());
                                modpackImportStatusLabel.setText(String.format("%.0f%%  -  %s",
                                        progress.percent(), progress.currentFile()));
                            }));
                } finally {
                    try { java.nio.file.Files.deleteIfExists(mrpackPath); } catch (Exception ignored) {}
                }
            }
        };

        task.setOnSucceeded(ev -> {
            importModpackButton.setDisable(false);
            modpackImportProgress.setVisible(false);
            modpackImportProgress.setManaged(false);
            var importRes = task.getValue();
            List<site.kpeclub.launcher.model.ModpackInfo> packs = LauncherConfig.loadModpacks();
            packs.removeIf(p -> p.getName().equalsIgnoreCase(importRes.info().getName())
                    && p.getMinecraftVersion().equals(importRes.info().getMinecraftVersion()));
            packs.add(importRes.info());
            LauncherConfig.saveModpacks(packs);
            loadModpacksList();
            refreshState.run();
            modpackImportStatusLabel.setText("Installed " + importRes.info().getName()
                    + " (MC " + importRes.minecraftVersion() + ") successfully.");
        });
        task.setOnFailed(ev -> {
            importModpackButton.setDisable(false);
            modpackImportProgress.setVisible(false);
            modpackImportProgress.setManaged(false);
            refreshState.run();
            Throwable ex = task.getException();
            modpackImportStatusLabel.setText("Install failed: " + (ex != null ? ex.getMessage() : "Unknown error"));
        });
        startDaemon(task, "kpe-modpack-install");
    }

    private int modpacksLoadGeneration = 0;

    private void loadModpacksList() {
        final int gen = ++modpacksLoadGeneration;
        modpacksListBox.getChildren().clear();
        List<site.kpeclub.launcher.model.ModpackInfo> packs = LauncherConfig.loadModpacks();
        if (modpackInstalledTabBtn != null) {
            modpackInstalledTabBtn.setText(packs.isEmpty() ? "My Modpacks" : "My Modpacks (" + packs.size() + ")");
        }
        if (packs.isEmpty()) {
            Label empty = new Label("No modpacks installed yet — browse Modrinth or click \"Import .mrpack\" to add one.");
            empty.getStyleClass().add("status-label");
            modpacksListBox.getChildren().add(empty);
            return;
        }
        java.util.List<java.util.function.Supplier<javafx.scene.Node>> factories = new java.util.ArrayList<>();
        for (var pack : packs) {
            factories.add(() -> buildModpackRow(pack));
        }
        appendNodesOneByOne(modpacksListBox, factories, 45, () -> gen != modpacksLoadGeneration);
    }

    private javafx.scene.layout.HBox buildModpackRow(site.kpeclub.launcher.model.ModpackInfo pack) {
        javafx.scene.layout.StackPane icon = new javafx.scene.layout.StackPane();
        icon.getStyleClass().add("install-icon");
        icon.getStyleClass().add("install-icon-fabric");
        Label iconLetter = new Label("P");
        iconLetter.getStyleClass().add("install-icon-letter");
        icon.getChildren().add(iconLetter);

        Label name = new Label(pack.getName());
        name.getStyleClass().add("install-name");
        String loaderLabel = "fabric-loader".equals(pack.getLoader()) ? "Fabric" : pack.getLoader();
        Label subtitle = new Label(pack.getMinecraftVersion() + "  -  " + loaderLabel +
                (pack.getLoaderVersion() != null ? " " + pack.getLoaderVersion() : "") +
                "  -  " + pack.getFileCount() + " mods");
        subtitle.getStyleClass().add("install-subtitle");
        javafx.scene.layout.VBox textStack = new javafx.scene.layout.VBox(2, name, subtitle);

        Button playBtn = new Button("Play");
        playBtn.getStyleClass().add("btn-play-small");
        playBtn.setOnAction(e -> handlePlayModpack(pack));

        javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);

        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(12, icon, textStack, spacer, playBtn);
        row.getStyleClass().add("install-row");
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return row;
    }

    /** Sets this modpack's version + loader as active on the Play screen and launches it. */
    private void handlePlayModpack(site.kpeclub.launcher.model.ModpackInfo pack) {
        if (!versionComboBox.getItems().contains(pack.getMinecraftVersion())) {
            versionComboBox.getItems().add(0, pack.getMinecraftVersion());
        }
        String rawLoader = pack.getLoader() == null ? "" : pack.getLoader().toLowerCase(java.util.Locale.ROOT);
        String mappedLoader = switch (rawLoader) {
            case "fabric-loader", "fabric" -> "Fabric";
            case "quilt-loader", "quilt" -> "Quilt";
            case "neoforge" -> "NeoForge";
            case "forge" -> "Forge";
            default -> "Vanilla";
        };
        preferredFabricLoaderVersion = !"Vanilla".equals(mappedLoader) ? pack.getLoaderVersion() : null;
        String instId = pack.getInstanceId() != null && !pack.getInstanceId().isBlank()
                ? pack.getInstanceId()
                : site.kpeclub.launcher.download.ModpackImporter.deriveInstanceId(pack.getName(), pack.getMinecraftVersion());
        activeModpackInstanceDir = site.kpeclub.launcher.download.ModpackImporter.instanceDirFor(instId);
        try {
            versionComboBox.getSelectionModel().select(pack.getMinecraftVersion());
            modLoaderComboBox.getSelectionModel().select(mappedLoader);
            showPlayView();
            navPlayButton.setSelected(true);
            handlePlay();
        } finally {
            preferredFabricLoaderVersion = null;
            activeModpackInstanceDir = null;
        }
    }

    private void handleImportModpack() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import Modrinth Modpack");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Modrinth Modpack (*.mrpack)", "*.mrpack"));

        javafx.stage.Stage stage = (javafx.stage.Stage) importModpackButton.getScene().getWindow();
        java.io.File selected = chooser.showOpenDialog(stage);
        if (selected == null) return;

        // A modpack contains programs (mods) that run on your PC with your permissions — be clear about it.
        boolean trusted = ModernDialog.showConfirm(
                stage,
                ModernDialog.Tone.WARNING,
                "SECURITY CHECK",
                "Import Modpack",
                "Do you trust this modpack?",
                "A modpack installs mods, and mods are programs that can do anything on your PC.\n\n"
                        + "Only import modpacks from sources you trust (for example Modrinth).\n\nFile: " + selected.getName(),
                "Import Modpack",
                "Cancel"
        );
        if (!trusted) return;

        importModpackButton.setDisable(true);
        modpackImportProgress.setVisible(true);
        modpackImportProgress.setManaged(true);
        modpackImportProgress.setProgress(0);
        modpackImportStatusLabel.setText("Importing " + selected.getName() + "...");

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                site.kpeclub.launcher.download.ModpackImporter importer =
                        new site.kpeclub.launcher.download.ModpackImporter();

                var result = importer.importPack(selected.toPath(), progress ->
                        Platform.runLater(() -> {
                            modpackImportProgress.setProgress(progress.fraction());
                            modpackImportStatusLabel.setText(String.format("%.0f%%  -  %s",
                                    progress.percent(), progress.currentFile()));
                        }));

                Platform.runLater(() -> {
                    List<site.kpeclub.launcher.model.ModpackInfo> packs = LauncherConfig.loadModpacks();
                    packs.removeIf(p -> p.getName().equals(result.info().getName())
                            && p.getMinecraftVersion().equals(result.info().getMinecraftVersion()));
                    packs.add(result.info());
                    LauncherConfig.saveModpacks(packs);
                    loadModpacksList();
                    modpackImportStatusLabel.setText("Imported " + result.info().getName() + " successfully.");
                });
                return null;
            }
        };

        task.setOnSucceeded(e -> {
            importModpackButton.setDisable(false);
            modpackImportProgress.setVisible(false);
            modpackImportProgress.setManaged(false);
        });
        task.setOnFailed(e -> {
            importModpackButton.setDisable(false);
            modpackImportProgress.setVisible(false);
            modpackImportProgress.setManaged(false);
            Throwable ex = task.getException();
            modpackImportStatusLabel.setText("Import failed: " + (ex != null ? ex.getMessage() : "Unknown error"));
        });
        startDaemon(task, "kpe-modpack-import");
    }

    /**
     * Identifies which loader (if any) a version folder represents, checking both the
     * naming convention our own downloads use and the actual json content for installs
     * made by Fabric Installer / Forge Installer / OptiFine via the official launcher,
     * where naming isn't guaranteed and we need to inspect mainClass/libraries instead.
     */
    private site.kpeclub.launcher.model.InstalledVersion.LoaderType detectLoaderType(
            String id, java.nio.file.Path jsonPath) {
        // Our own Fabric downloads (via Fabric's meta API) always use this naming convention.
        if (id.startsWith("fabric-loader-")) {
            return site.kpeclub.launcher.model.InstalledVersion.LoaderType.FABRIC;
        }
        if (id.startsWith("quilt-loader-") || id.toLowerCase(java.util.Locale.ROOT).contains("quilt")) {
            return site.kpeclub.launcher.model.InstalledVersion.LoaderType.QUILT;
        }
        if (id.toLowerCase(java.util.Locale.ROOT).contains("neoforge")) {
            return site.kpeclub.launcher.model.InstalledVersion.LoaderType.NEOFORGE;
        }

        try {
            var json = com.google.gson.JsonParser
                    .parseString(java.nio.file.Files.readString(jsonPath)).getAsJsonObject();

            String mainClass = json.has("mainClass") ? json.get("mainClass").getAsString() : "";
            if (mainClass.contains("quiltmc") || mainClass.contains("quiltloader")) {
                return site.kpeclub.launcher.model.InstalledVersion.LoaderType.QUILT;
            }
            if (mainClass.contains("fabricmc")) {
                return site.kpeclub.launcher.model.InstalledVersion.LoaderType.FABRIC;
            }
            if (mainClass.contains("optifine")) {
                return site.kpeclub.launcher.model.InstalledVersion.LoaderType.OPTIFINE;
            }

            // mainClass alone isn't always conclusive (Forge and NeoForge both use
            // BootstrapLauncher; Quilt and Fabric both use Knot) — check libraries next.
            boolean hasFabric = false, hasQuilt = false, hasNeoForge = false, hasForge = false, hasOptifine = false;
            if (json.has("libraries") && json.get("libraries").isJsonArray()) {
                for (var libEl : json.getAsJsonArray("libraries")) {
                    if (!libEl.isJsonObject() || !libEl.getAsJsonObject().has("name")) continue;
                    String name = libEl.getAsJsonObject().get("name").getAsString().toLowerCase();
                    if (name.contains("optifine")) hasOptifine = true;
                    if (name.contains("quiltmc")) hasQuilt = true;
                    if (name.contains("fabricmc")) hasFabric = true;
                    if (name.contains("neoforge")) hasNeoForge = true;
                    if (name.contains("minecraftforge")) hasForge = true;
                }
            }
            if (hasOptifine) return site.kpeclub.launcher.model.InstalledVersion.LoaderType.OPTIFINE;
            if (hasQuilt) return site.kpeclub.launcher.model.InstalledVersion.LoaderType.QUILT;
            if (hasNeoForge) return site.kpeclub.launcher.model.InstalledVersion.LoaderType.NEOFORGE;
            if (hasFabric) return site.kpeclub.launcher.model.InstalledVersion.LoaderType.FABRIC;
            if (hasForge) return site.kpeclub.launcher.model.InstalledVersion.LoaderType.FORGE;

            if (mainClass.contains("knot")) {
                return site.kpeclub.launcher.model.InstalledVersion.LoaderType.FABRIC;
            }
            if (mainClass.contains("forge") || id.toLowerCase().contains("forge")
                    || mainClass.contains("fml") || mainClass.contains("bootstraplauncher")) {
                return site.kpeclub.launcher.model.InstalledVersion.LoaderType.FORGE;
            }
        } catch (Exception e) {
            // Fall through to VANILLA — can't read the file, treat it as unremarkable
            // rather than failing the whole scan over one bad entry.
        }

        return site.kpeclub.launcher.model.InstalledVersion.LoaderType.VANILLA;
    }

    private void loadInstallationsList() {
        refreshMyGamesAsync();
    }

    private List<site.kpeclub.launcher.model.InstalledVersion> scanInstallationsBackground() {
        List<site.kpeclub.launcher.model.InstalledVersion> found = new ArrayList<>();
        try {
            if (!java.nio.file.Files.exists(LauncherConfig.VERSIONS_DIR)) return found;
            try (var stream = java.nio.file.Files.list(LauncherConfig.VERSIONS_DIR)) {
                stream.filter(java.nio.file.Files::isDirectory)
                        .forEach(dir -> {
                            String id = dir.getFileName().toString();
                            java.nio.file.Path json = dir.resolve(id + ".json");
                            if (!isValidCachedVersionJson(json)) return;

                            java.nio.file.Path ownJar = dir.resolve(id + ".jar");
                            boolean hasOwnJar = java.nio.file.Files.exists(ownJar);
                            if (!hasOwnJar) {
                                try {
                                    var jsonObj = com.google.gson.JsonParser
                                            .parseString(java.nio.file.Files.readString(json)).getAsJsonObject();
                                    if (!jsonObj.has("inheritsFrom")) return;
                                } catch (Exception e) {
                                    return;
                                }
                            }

                            var loaderType = detectLoaderType(id, json);
                            long size = folderSizeBytes(dir);
                            found.add(new site.kpeclub.launcher.model.InstalledVersion(id, loaderType, size));
                        });
            }

            // Synthesize KPE Client installation entries whenever the KPE Client JAR is actually
            // installed for a supported Minecraft version and its Fabric loader profile exists on disk.
            //
            // The JAR is removed from mods/ again once the game exits (it crashes other launchers),
            // so the row must NOT depend on the JAR still being there. Three sources are combined:
            //   1. the JAR present in mods/ (game currently installed / running),
            //   2. the private launcher cache .kpelauncher/kpe-client-mods/ (custom mods folder mode),
            //   3. the persisted install records in kpeclient-installations.json — written when the
            //      player actually installed KPE Client for a version, so the row survives the JAR
            //      cleanup and the player can still launch it again.
            LauncherSettings kpeSettings = LauncherConfig.loadSettings();
            java.util.Set<String> diskKpe = site.kpeclub.launcher.launch.FpsBoost
                    .detectInstalledKpeClientModVersions(LauncherConfig.GAME_DIR);
            java.util.Set<String> recordedKpe = LauncherConfig.loadKpeClientInstalledVersions();
            java.util.Set<String> installedKpeVersions = new java.util.LinkedHashSet<>();
            for (String mcVer : site.kpeclub.launcher.launch.FpsBoost.KPE_CLIENT_SUPPORTED_VERSIONS_ORDERED) {
                boolean customFolder = kpeSettings.getCustomModsFolder("kpe-client:" + mcVer) != null;
                if (diskKpe.contains(mcVer)) {
                    installedKpeVersions.add(mcVer);
                } else if (customFolder) {
                    try {
                        java.nio.file.Path cached = site.kpeclub.launcher.launch.FpsBoost
                                .extractBundledKpeClientModToCache(mcVer);
                        if (cached != null && java.nio.file.Files.isRegularFile(cached)) {
                            installedKpeVersions.add(mcVer);
                        }
                    } catch (Exception ignored) {
                    }
                } else if (recordedKpe.contains(mcVer)
                        && site.kpeclub.launcher.launch.FpsBoost.isKpeClientSupportedVersion(mcVer)) {
                    // The player installed KPE Client for this version before; the JAR was cleaned up
                    // after the last game exit, but launching the row installs it again.
                    installedKpeVersions.add(mcVer);
                }
            }

            if (!installedKpeVersions.isEmpty()) {
                List<site.kpeclub.launcher.model.InstalledVersion> kpeEntries = new ArrayList<>();
                for (String mcVer : site.kpeclub.launcher.launch.FpsBoost.KPE_CLIENT_SUPPORTED_VERSIONS_ORDERED) {
                    if (!installedKpeVersions.contains(mcVer)) continue;
                    site.kpeclub.launcher.model.InstalledVersion fabricMatch = null;
                    for (var inst : found) {
                        if (inst.getLoaderType() == site.kpeclub.launcher.model.InstalledVersion.LoaderType.FABRIC
                                && mcVer.equals(fabricMcVersion(inst.getVersionId()))) {
                            fabricMatch = inst;
                            break;
                        }
                    }
                    if (fabricMatch != null) {
                        long modSize = site.kpeclub.launcher.launch.FpsBoost
                                .getInstalledKpeClientModSizeBytes(mcVer, LauncherConfig.GAME_DIR);
                        if (modSize == 0L) {
                            try {
                                java.nio.file.Path cached = site.kpeclub.launcher.launch.FpsBoost
                                        .extractBundledKpeClientModToCache(mcVer);
                                if (cached != null && java.nio.file.Files.isRegularFile(cached)) {
                                    modSize = java.nio.file.Files.size(cached);
                                }
                            } catch (Exception ignored) {
                            }
                        }
                        kpeEntries.add(new site.kpeclub.launcher.model.InstalledVersion(
                                fabricMatch.getVersionId(),
                                site.kpeclub.launcher.model.InstalledVersion.LoaderType.KPE_CLIENT,
                                fabricMatch.getSizeBytes() + modSize));
                    }
                }
                if (!kpeEntries.isEmpty()) {
                    found.addAll(0, kpeEntries);
                }
            }
        } catch (java.io.IOException ignored) {}
        return found;
    }

    private void renderInstallationsList(List<site.kpeclub.launcher.model.InstalledVersion> found, int gen) {
        installationsListBox.getChildren().clear();
        if (found.isEmpty()) {
            Label empty = new Label("No installations found yet — download a version from the Play tab first.");
            empty.getStyleClass().add("status-label");
            installationsListBox.getChildren().add(empty);
            return;
        }
        java.util.List<java.util.function.Supplier<javafx.scene.Node>> factories = new java.util.ArrayList<>();
        for (var installation : found) {
            factories.add(() -> buildInstallationRow(installation));
        }
        appendNodesOneByOne(installationsListBox, factories, 40, () -> gen != myGamesLoadGeneration);
    }

    // ---------------- Browse Mods tab (Modrinth search + download) ----------------

    /** Wires up the Browse Mods tab's search field/button. Filters by whatever Minecraft
     *  version + loader is currently selected on the Play screen (re-read fresh on every
     *  search, so switching version/loader on the Play tab affects the next search here). */
    private String modCategory = null; // null = most popular
    private String modBrowseLoadedFor = "";

    private void setupBrowseModsTab() {
        // Category "chips" so nobody has to know what to type.
        ToggleGroup group = new ToggleGroup();
        String[][] cats = {{"Popular", null}, {"More FPS", "optimization"}, {"Useful", "utility"},
                {"Adventure", "adventure"}, {"Looks nice", "decoration"}, {"Technology", "technology"}};
        for (String[] c : cats) {
            ToggleButton chip = new ToggleButton(c[0]);
            chip.getStyleClass().add("chip");
            chip.setToggleGroup(group);
            chip.setUserData(c[1]);
            modCategoryBox.getChildren().add(chip);
        }
        ((ToggleButton) modCategoryBox.getChildren().get(0)).setSelected(true);
        group.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) { if (old != null) old.setSelected(true); return; }
            modCategory = (String) now.getUserData();
            runModSearch();
        });

        modSearchButton.setOnAction(e -> runModSearch());
        modSearchField.setOnAction(e -> runModSearch());
        modFabricButton.setOnAction(e -> {
            modLoaderComboBox.getSelectionModel().select("Fabric");
            updateModsBanner();
        });

        if (changeModsFolderButton != null) {
            changeModsFolderButton.setOnAction(e -> {
                String key = currentBrowseModsProfileKey();
                if (key == null) {
                    statusLabel.setText("Choose a Minecraft version and Mod Loader on the Play screen first.");
                    return;
                }
                showCustomModsFolderDialog(key, currentBrowseModsProfileLabel());
            });
        }
        if (openModsFolderButton != null) {
            openModsFolderButton.setOnAction(e -> {
                java.nio.file.Path dir = resolveCurrentBrowseModsDir();
                openFolderInExplorer(dir);
            });
        }
        if (resetModsFolderButton != null) {
            resetModsFolderButton.setOnAction(e -> {
                String key = currentBrowseModsProfileKey();
                if (key == null) return;
                LauncherSettings s = LauncherConfig.loadSettings();
                s.setCustomModsFolder(key, null);
                LauncherConfig.saveSettings(s);
                refreshCustomModsFolderBar();
                refreshModCardStates();
                refreshMyGamesAsync();
                if (modSearchStatusLabel != null) {
                    modSearchStatusLabel.setText("Mods folder reset to default — showing mods in the default mods folder.");
                }
            });
        }
        refreshCustomModsFolderBar();
        setupResourcePackInstaller();
    }

    private String resourcePackCategory = null;
    private String rpBrowseLoadedFor = "";
    private int rpSearchGeneration = 0;

    private void setupResourcePackInstaller() {
        if (resourcePackCategoryBox == null) return;
        ToggleGroup rpGroup = new ToggleGroup();
        String[][] cats = {
                {"Popular", null}, {"Vanilla-like", "vanilla-like"}, {"Simple", "simplistic"},
                {"Realistic", "realistic"}, {"GUI", "gui"}, {"Themed", "themed"}
        };
        for (String[] c : cats) {
            ToggleButton chip = new ToggleButton(c[0]);
            chip.getStyleClass().add("chip");
            chip.setToggleGroup(rpGroup);
            chip.setUserData(c[1]);
            resourcePackCategoryBox.getChildren().add(chip);
        }
        ((ToggleButton) resourcePackCategoryBox.getChildren().get(0)).setSelected(true);
        rpGroup.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) { if (old != null) old.setSelected(true); return; }
            resourcePackCategory = (String) now.getUserData();
            runResourcePackSearch();
        });

        resourcePackSearchButton.setOnAction(e -> runResourcePackSearch());
        resourcePackSearchField.setOnAction(e -> runResourcePackSearch());
        openResourcePacksFolderButton.setOnAction(e ->
                openFolderInExplorer(site.kpeclub.launcher.util.ContentScanner.resourcePacksDir()));
        importResourcePackButton.setOnAction(e -> handleImportResourcePackZip());
    }

    private void handleImportResourcePackZip() {
        javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
        chooser.setTitle("Import Resource Pack (.zip)");
        chooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Resource Pack (*.zip)", "*.zip"));
        java.io.File selected = chooser.showOpenDialog(
                resourcePacksView != null && resourcePacksView.getScene() != null ? resourcePacksView.getScene().getWindow() : null);
        if (selected == null) return;
        try {
            java.nio.file.Path imported = site.kpeclub.launcher.download.ResourcePackInstaller.importLocalZip(selected.toPath());
            resourcePackSearchStatusLabel.setText("Imported resource pack: " + imported.getFileName() + ".");
            refreshMyGamesAsync();
        } catch (java.io.IOException ex) {
            resourcePackSearchStatusLabel.setText("Could not import resource pack: " + ex.getMessage());
        }
    }

    private void runResourcePackSearch() {
        if (resourcePackSearchResultsBox == null) return;
        final int generation = ++rpSearchGeneration;
        String mc = versionComboBox.getSelectionModel().getSelectedItem();
        resourcePackSearchResultsBox.getChildren().clear();
        if (mc == null) {
            resourcePackSearchStatusLabel.setText("Go to Play and choose a Minecraft version first.");
            return;
        }
        String query = resourcePackSearchField.getText() == null ? "" : resourcePackSearchField.getText().trim();
        String category = resourcePackCategory;
        resourcePackSearchStatusLabel.setText(query.isEmpty() ? "Loading popular resource packs..." : "Searching resource packs...");

        Task<List<site.kpeclub.launcher.model.ModSearchResult>> task = new Task<>() {
            @Override
            protected List<site.kpeclub.launcher.model.ModSearchResult> call() throws Exception {
                return new site.kpeclub.launcher.download.ModrinthClient().searchResourcePacks(query, mc, category);
            }
        };
        task.setOnSucceeded(e -> {
            if (generation != rpSearchGeneration) return;
            var results = task.getValue();
            resourcePackSearchResultsBox.getChildren().clear();
            if (results.isEmpty()) {
                resourcePackSearchStatusLabel.setText("No resource packs found for Minecraft " + mc + ". Try another word or category.");
                return;
            }
            resourcePackSearchStatusLabel.setText(results.size() + " resource packs for Minecraft " + mc + ".");
            modrinthIconFailed.clear(); // give transient icon download failures another chance
            java.util.List<java.util.function.Supplier<javafx.scene.Node>> cardFactories = new java.util.ArrayList<>();
            for (var r : results) {
                cardFactories.add(() -> buildResourcePackCard(r, mc));
            }
            appendNodesOneByOne(resourcePackSearchResultsBox, cardFactories, 35, () -> generation != rpSearchGeneration);
        });
        task.setOnFailed(e -> {
            if (generation == rpSearchGeneration) {
                rpBrowseLoadedFor = "";
                resourcePackSearchStatusLabel.setText("Could not load resource packs. Check your internet and try again.");
            }
        });
        Thread t = new Thread(task, "kpe-rp-search");
        t.setDaemon(true);
        t.start();
    }

    private javafx.scene.layout.HBox buildResourcePackCard(site.kpeclub.launcher.model.ModSearchResult result, String mcVersion) {
        javafx.scene.layout.StackPane icon = new javafx.scene.layout.StackPane();
        icon.getStyleClass().addAll("install-icon", "install-icon-vanilla");
        icon.setMinSize(52, 52); icon.setMaxSize(52, 52);
        Label letter = new Label(result.getTitle().isEmpty() ? "R" : result.getTitle().substring(0, 1).toUpperCase());
        letter.getStyleClass().add("install-icon-letter");
        icon.getChildren().add(letter);
        loadCachedModrinthIcon(result.getIconUrl(), icon);

        Label name = new Label(result.getTitle());
        name.getStyleClass().add("install-name");
        name.setMinWidth(0);
        name.setMaxWidth(Double.MAX_VALUE);
        Label meta = new Label("by " + result.getAuthor() + "   ·   " + compactCount(result.getDownloads()) + " downloads");
        meta.getStyleClass().add("install-subtitle");
        meta.setMinWidth(0);
        meta.setMaxWidth(Double.MAX_VALUE);
        meta.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
        Label desc = new Label(result.getDescription());
        desc.getStyleClass().add("mod-desc");
        desc.setWrapText(true);
        desc.setMaxHeight(34);
        desc.setMinWidth(0);
        javafx.scene.layout.VBox text = new javafx.scene.layout.VBox(3, name, meta, desc);
        text.setMinWidth(0);
        javafx.scene.layout.HBox.setHgrow(text, javafx.scene.layout.Priority.ALWAYS);

        Button action = new Button();
        action.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        Button remove = new Button("Remove");
        remove.getStyleClass().add("btn-outline-small");
        remove.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        Runnable showState = () -> {
            boolean installed = site.kpeclub.launcher.download.ResourcePackInstaller.isInstalledFor(result.getProjectId(), mcVersion)
                    || site.kpeclub.launcher.download.ResourcePackInstaller.isInstalledFor(result.getSlug(), mcVersion);
            action.getStyleClass().removeAll("btn-play-small", "btn-installed");
            action.getStyleClass().add(installed ? "btn-installed" : "btn-play-small");
            action.setText(installed ? "Installed ✓" : "Install");
            action.setDisable(installed);
            remove.setVisible(installed);
            remove.setManaged(installed);
        };
        showState.run();

        action.setOnAction(e -> {
            action.setDisable(true);
            action.setText("Installing...");
            Task<String> task = new Task<>() {
                @Override
                protected String call() throws Exception {
                    return new site.kpeclub.launcher.download.ResourcePackInstaller().install(result.getProjectId(), mcVersion);
                }
            };
            task.setOnSucceeded(ev -> {
                showState.run();
                resourcePackSearchStatusLabel.setText(result.getTitle() + " installed into resourcepacks. Enable it in Minecraft Options > Resource Packs.");
                refreshMyGamesAsync();
            });
            task.setOnFailed(ev -> {
                showState.run();
                Throwable ex = task.getException();
                resourcePackSearchStatusLabel.setText(ex instanceof java.io.IOException && ex.getMessage() != null
                        && ex.getMessage().startsWith("This resource pack has no")
                        ? ex.getMessage() : "Could not install " + result.getTitle() + ". Check your internet.");
            });
            Thread t = new Thread(task, "kpe-rp-install");
            t.setDaemon(true);
            t.start();
        });
        remove.setOnAction(e -> {
            try {
                site.kpeclub.launcher.download.ResourcePackInstaller.remove(result.getProjectId());
                site.kpeclub.launcher.download.ResourcePackInstaller.remove(result.getSlug());
                resourcePackSearchStatusLabel.setText(result.getTitle() + " removed.");
                refreshMyGamesAsync();
            } catch (java.io.IOException ex) {
                resourcePackSearchStatusLabel.setText("Could not remove: " + ex.getMessage());
            }
            showState.run();
        });

        javafx.scene.layout.VBox buttons = new javafx.scene.layout.VBox(6, action, remove);
        buttons.setAlignment(javafx.geometry.Pos.CENTER);
        buttons.setMinWidth(110);

        javafx.scene.layout.HBox card = new javafx.scene.layout.HBox(14, icon, text, buttons);
        card.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        card.getStyleClass().add("mod-card");
        return card;
    }

    private void updateModsBanner() {
        String sel = modLoaderComboBox.getSelectionModel().getSelectedItem();
        boolean hasModLoader = "KPE Client".equals(sel) || "Fabric".equals(sel) || "Quilt".equals(sel) || "Forge".equals(sel) || "NeoForge".equals(sel);
        boolean showBanner = !hasModLoader && !modFabricBannerDismissed;
        modFabricBanner.setVisible(showBanner);
        modFabricBanner.setManaged(showBanner);
    }

    private int modSearchGeneration = 0;

    /** "Installed" state refreshers of the mod cards currently shown in the Mods tab. */
    private final java.util.List<Runnable> modCardStateRefreshers = new java.util.ArrayList<>();

    /** Re-checks every visible mod card against the active mods folder (after a folder change or reset). */
    private void refreshModCardStates() {
        for (Runnable r : new java.util.ArrayList<>(modCardStateRefreshers)) {
            try {
                r.run();
            } catch (Exception ignored) {
                // one broken card must not stop the others from updating
            }
        }
    }

    private void runModSearch() {
        final int generation = ++modSearchGeneration;
        String mc = versionComboBox.getSelectionModel().getSelectedItem();
        String loaderSlug = resolveModrinthLoaderForBrowse();
        modSearchResultsBox.getChildren().clear();
        modCardStateRefreshers.clear();
        if (mc == null) {
            modSearchStatusLabel.setText("Go to Play and choose a Minecraft version first.");
            return;
        }
        String query = modSearchField.getText() == null ? "" : modSearchField.getText().trim();
        String category = modCategory;
        modSearchStatusLabel.setText(query.isEmpty() ? "Loading popular " + loaderSlug + " mods..." : "Searching...");

        Task<List<site.kpeclub.launcher.model.ModSearchResult>> task = new Task<>() {
            @Override
            protected List<site.kpeclub.launcher.model.ModSearchResult> call() throws Exception {
                return new site.kpeclub.launcher.download.ModrinthClient().search(query, mc, loaderSlug, category);
            }
        };
        task.setOnSucceeded(e -> {
            if (generation != modSearchGeneration) return; // an older, slower search finished late — ignore it
            var results = task.getValue();
            modSearchResultsBox.getChildren().clear();
            if (results.isEmpty()) {
                modSearchStatusLabel.setText("No mods found for Minecraft " + mc + ". Try another word or category.");
                return;
            }
            modSearchStatusLabel.setText(results.size() + " mods for Minecraft " + mc + ".");
            modrinthIconFailed.clear(); // give transient icon download failures another chance
            java.util.List<java.util.function.Supplier<javafx.scene.Node>> cardFactories = new java.util.ArrayList<>();
            for (var r : results) {
                cardFactories.add(() -> buildModCard(r, mc));
            }
            appendNodesOneByOne(modSearchResultsBox, cardFactories, 35, () -> generation != modSearchGeneration);
        });
        task.setOnFailed(e -> {
            if (generation == modSearchGeneration) {
                modBrowseLoadedFor = ""; // let the next visit to this tab try again
                modSearchStatusLabel.setText("Could not load mods. Check your internet and try again.");
            }
        });
        Thread t = new Thread(task, "kpe-mod-search");
        t.setDaemon(true);
        t.start();
    }

    private final java.util.Map<String, javafx.scene.image.Image> modrinthIconCache =
            java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, javafx.scene.image.Image> eldest) {
                    return size() > 120;
                }
            });

    private final java.util.Set<String> modrinthIconInFlight =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final java.util.Set<String> modrinthIconFailed =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final java.util.concurrent.ExecutorService modrinthIconExecutor =
            java.util.concurrent.Executors.newFixedThreadPool(4, r -> {
                Thread t = new Thread(r, "kpe-modrinth-icon");
                t.setDaemon(true);
                return t;
            });

    /**
     * Decodes a Modrinth icon into a JavaFX Image. Most Modrinth icons are WebP, which JavaFX 21
     * cannot decode natively; the bundled ImageIO WebP reader converts them to PNG first.
     */
    private static volatile boolean modrinthIconDecodeWarned;

    private static javafx.scene.image.Image decodeModrinthIcon(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        try {
            byte[] imageBytes = (site.kpeclub.launcher.util.WebpSupport.isWebp(bytes)
                    || site.kpeclub.launcher.util.WebpSupport.isGif(bytes))
                    ? site.kpeclub.launcher.util.WebpSupport.convertToPng(bytes)
                    : bytes;
            if (imageBytes == null) return null;
            javafx.scene.image.Image img = new javafx.scene.image.Image(
                    new java.io.ByteArrayInputStream(imageBytes), 52, 52, true, true);
            return (img.isError() || img.getWidth() <= 0) ? null : img;
        } catch (Throwable e) {
            if (!modrinthIconDecodeWarned) {
                modrinthIconDecodeWarned = true;
                System.err.println("[Icons] Could not decode mod icon: " + e);
            }
            return null;
        }
    }

    private static void applyModrinthIconView(javafx.scene.layout.StackPane icon, javafx.scene.image.Image img) {
        if (img == null || img.isError() || img.getWidth() <= 0) return;
        javafx.scene.image.ImageView view = new javafx.scene.image.ImageView(img);
        view.setFitWidth(52);
        view.setFitHeight(52);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(52, 52);
        clip.setArcWidth(14);
        clip.setArcHeight(14);
        view.setClip(clip);
        icon.getChildren().setAll(view);
    }

    private void loadCachedModrinthIcon(String iconUrl, javafx.scene.layout.StackPane icon) {
        if (iconUrl == null || !site.kpeclub.launcher.util.Safe.isTrustedFileHost(iconUrl)) return;
        javafx.scene.image.Image cached = modrinthIconCache.get(iconUrl);
        if (cached != null && !cached.isError() && cached.getWidth() > 0) {
            applyModrinthIconView(icon, cached);
            return;
        }
        if (modrinthIconFailed.contains(iconUrl)) return;
        // Avoid unbounded duplicate fetches while still retrying on later searches if needed
        if (!modrinthIconInFlight.add(iconUrl)) return;

        modrinthIconExecutor.submit(() -> {
            try {
                java.net.http.HttpRequest req = java.net.http.HttpRequest.newBuilder(java.net.URI.create(iconUrl))
                        .timeout(java.time.Duration.ofSeconds(10))
                        .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                        .header("Accept", "image/png,image/jpeg,image/gif,image/bmp;q=1.0,image/*;q=0.5")
                        .GET()
                        .build();
                java.net.http.HttpResponse<byte[]> resp = site.kpeclub.launcher.util.FileDownloader.http()
                        .send(req, java.net.http.HttpResponse.BodyHandlers.ofByteArray());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    modrinthIconFailed.add(iconUrl);
                    return;
                }
                byte[] bytes = resp.body();
                if (bytes == null || bytes.length == 0 || bytes.length > 2 * 1024 * 1024) {
                    modrinthIconFailed.add(iconUrl);
                    return;
                }
                javafx.scene.image.Image img = decodeModrinthIcon(bytes);
                if (img == null) {
                    modrinthIconFailed.add(iconUrl);
                    return;
                }
                modrinthIconCache.put(iconUrl, img);
                Platform.runLater(() -> applyModrinthIconView(icon, img));
            } catch (Exception ignored) {
                modrinthIconFailed.add(iconUrl);
            } finally {
                modrinthIconInFlight.remove(iconUrl);
            }
        });
    }

    private static String compactCount(long n) {
        if (n >= 1_000_000) return String.format(java.util.Locale.ROOT, "%.1fM", n / 1_000_000.0);
        if (n >= 1_000) return String.format(java.util.Locale.ROOT, "%.0fk", n / 1_000.0);
        return String.valueOf(n);
    }

    private javafx.scene.layout.HBox buildModCard(site.kpeclub.launcher.model.ModSearchResult result, String mcVersion) {
        // icon: letter first, real picture on top once it has loaded
        javafx.scene.layout.StackPane icon = new javafx.scene.layout.StackPane();
        icon.getStyleClass().addAll("install-icon", "install-icon-fabric");
        icon.setMinSize(52, 52); icon.setMaxSize(52, 52);
        Label letter = new Label(result.getTitle().isEmpty() ? "?" : result.getTitle().substring(0, 1).toUpperCase());
        letter.getStyleClass().add("install-icon-letter");
        icon.getChildren().add(letter);
        loadCachedModrinthIcon(result.getIconUrl(), icon);

        Label name = new Label(result.getTitle());
        name.getStyleClass().add("install-name");
        name.setMinWidth(0);
        name.setMaxWidth(Double.MAX_VALUE);
        Label meta = new Label("by " + result.getAuthor() + "   ·   " + compactCount(result.getDownloads()) + " downloads");
        meta.getStyleClass().add("install-subtitle");
        meta.setMinWidth(0);
        meta.setMaxWidth(Double.MAX_VALUE);
        meta.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
        Label desc = new Label(result.getDescription());
        desc.getStyleClass().add("mod-desc");
        desc.setWrapText(true);
        desc.setMaxHeight(34);
        desc.setMinWidth(0);
        javafx.scene.layout.VBox text = new javafx.scene.layout.VBox(3, name, meta, desc);
        text.setMinWidth(0);
        javafx.scene.layout.HBox.setHgrow(text, javafx.scene.layout.Priority.ALWAYS);

        Button action = new Button();
        action.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        Button remove = new Button("Remove");
        remove.getStyleClass().add("btn-outline-small");
        remove.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        Runnable showState = () -> {
            final String loaderNow = resolveModrinthLoaderForBrowse();
            boolean installed = inBrowseModsFolder(() ->
                    site.kpeclub.launcher.download.ModInstaller.isInstalledFor(result.getProjectId(), mcVersion, loaderNow)
                    || site.kpeclub.launcher.download.ModInstaller.isInstalledFor(result.getSlug(), mcVersion, loaderNow));
            action.getStyleClass().removeAll("btn-play-small", "btn-installed");
            action.getStyleClass().add(installed ? "btn-installed" : "btn-play-small");
            action.setText(installed ? "Installed ✓" : "Install");
            action.setDisable(installed);
            remove.setVisible(installed);
            remove.setManaged(installed);
        };
        showState.run();
        modCardStateRefreshers.add(showState);

        action.setOnAction(e -> {
            action.setDisable(true);
            action.setText("Installing...");
            final String activeLoaderSlug = resolveModrinthLoaderForBrowse();
            final java.nio.file.Path targetFolder = browseCustomModsFolder();
            Task<List<String>> task = new Task<>() {
                @Override
                protected List<String> call() throws Exception {
                    return site.kpeclub.launcher.download.ModInstaller.inFolder(targetFolder, () ->
                            new site.kpeclub.launcher.download.ModInstaller().install(result.getProjectId(), mcVersion, activeLoaderSlug));
                }
            };
            task.setOnSucceeded(ev -> {
                showState.run();
                int extra = Math.max(0, task.getValue().size() - 1);
                String currentSel = modLoaderComboBox.getSelectionModel().getSelectedItem();
                if (currentSel == null || "Vanilla".equals(currentSel) || "OptiFine".equals(currentSel)) {
                    modLoaderComboBox.getSelectionModel().select("Fabric");
                }
                updateModsBanner();
                modSearchStatusLabel.setText(result.getTitle() + " is installed"
                        + (extra > 0 ? " (and " + extra + " needed extra mod" + (extra > 1 ? "s" : "") + ")" : "")
                        + ". Go to Play and press PLAY.");
            });
            task.setOnFailed(ev -> {
                showState.run();
                Throwable ex = task.getException();
                modSearchStatusLabel.setText(ex instanceof java.io.IOException && ex.getMessage() != null
                        && ex.getMessage().startsWith("This mod has no")
                        ? ex.getMessage() : "Could not install " + result.getTitle() + ". Check your internet.");
            });
            Thread t = new Thread(task, "kpe-mod-install");
            t.setDaemon(true);
            t.start();
        });
        remove.setOnAction(e -> {
            try {
                site.kpeclub.launcher.download.ModInstaller.inFolder(browseCustomModsFolder(), () -> {
                    site.kpeclub.launcher.download.ModInstaller.remove(result.getProjectId(), mcVersion, resolveModrinthLoaderForBrowse());
                    site.kpeclub.launcher.download.ModInstaller.remove(result.getSlug(), mcVersion, resolveModrinthLoaderForBrowse());
                    return null;
                });
                modSearchStatusLabel.setText(result.getTitle() + " removed.");
            } catch (Exception ex) {
                modSearchStatusLabel.setText("Could not remove: " + ex.getMessage());
            }
            showState.run();
        });

        javafx.scene.layout.VBox buttons = new javafx.scene.layout.VBox(6, action, remove);
        buttons.setAlignment(javafx.geometry.Pos.CENTER);
        buttons.setMinWidth(110);

        javafx.scene.layout.HBox card = new javafx.scene.layout.HBox(14, icon, text, buttons);
        card.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        card.getStyleClass().add("mod-card");
        return card;
    }

    private void openFolderInExplorer(java.nio.file.Path dir) {
        try {
            java.nio.file.Files.createDirectories(dir); // so "Folder" works even before anything's installed
            new ProcessBuilder(site.kpeclub.launcher.util.Safe.windowsExe("explorer.exe"), dir.toAbsolutePath().toString()).start();
        } catch (java.io.IOException e) {
            statusLabel.setText("Could not open folder: " + e.getMessage());
        }
    }

    /** Builds one row: icon, name + subtitle, Play / folder / delete buttons — matches the
     *  official Minecraft Launcher's Installations tab layout. */
    private javafx.scene.layout.HBox buildInstallationRow(site.kpeclub.launcher.model.InstalledVersion installation) {
        var loaderType = installation.getLoaderType();

        javafx.scene.layout.StackPane icon = createLoaderIcon(loaderType);

        String displayName = installation.isModded()
                ? loaderType.getLabel() + " " + fabricMcVersion(installation.getVersionId())
                : installation.getVersionId();
        Label name = new Label(displayName);
        name.getStyleClass().add("install-name");
        boolean isKpeRow = loaderType == site.kpeclub.launcher.model.InstalledVersion.LoaderType.KPE_CLIENT;
        String modsProfileKey = isKpeRow
                ? "kpe-client:" + fabricMcVersion(installation.getVersionId())
                : installation.getVersionId();
        // Same resolution order as a real launch: KPE key, exact build key, then loader-level key.
        java.nio.file.Path customModsForRow = LauncherConfig.loadSettings()
                .resolveCustomModsFolder(installation.getVersionId(), isKpeRow);
        String customModsText = customModsForRow != null ? customModsForRow.toString() : null;
        String subText = installation.getVersionId() + "  -  " + String.format("%.1f MB", installation.getSizeMB());
        if (customModsText != null) {
            subText += "  |  Mods: " + customModsText;
        }
        Label subtitle = new Label(subText);
        subtitle.getStyleClass().add("install-subtitle");
        subtitle.setMinWidth(0);
        subtitle.setMaxWidth(Double.MAX_VALUE);
        subtitle.setTextOverrun(javafx.scene.control.OverrunStyle.CENTER_ELLIPSIS);
        if (customModsText != null) {
            subtitle.setTooltip(new javafx.scene.control.Tooltip("Custom mods folder: " + customModsText));
        }

        name.setMinWidth(0);
        name.setMaxWidth(Double.MAX_VALUE);
        javafx.scene.layout.VBox textStack = new javafx.scene.layout.VBox(2, name, subtitle);
        textStack.setMinWidth(0);
        javafx.scene.layout.HBox.setHgrow(textStack, javafx.scene.layout.Priority.ALWAYS);

        Button playBtn = new Button("Play");
        playBtn.getStyleClass().add("btn-play-small");
        playBtn.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        playBtn.setOnAction(e -> handlePlayInstallation(installation));

        javafx.scene.control.MenuButton moreBtn = new javafx.scene.control.MenuButton("⋯");
        moreBtn.getStyleClass().add("install-more-btn");
        moreBtn.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        moreBtn.setTooltip(new javafx.scene.control.Tooltip("More options"));

        if (installation.isModded()) {
            javafx.scene.control.MenuItem changeModsItem = new javafx.scene.control.MenuItem(
                    customModsText != null ? "Change Mods Folder (Custom)..." : "Change Mods Folder...");
            changeModsItem.setOnAction(e -> showCustomModsFolderDialog(modsProfileKey, displayName));

            javafx.scene.control.MenuItem openModsItem = new javafx.scene.control.MenuItem("Open Mods Folder");
            openModsItem.setOnAction(e -> {
                java.nio.file.Path dir = customModsForRow != null
                        ? customModsForRow
                        : LauncherConfig.GAME_DIR.resolve("mods");
                openFolderInExplorer(dir);
            });
            moreBtn.getItems().addAll(changeModsItem, openModsItem);

            if (customModsForRow != null) {
                javafx.scene.control.MenuItem resetModsItem = new javafx.scene.control.MenuItem("Reset Mods Folder to Default");
                resetModsItem.setOnAction(e -> {
                    LauncherSettings s = LauncherConfig.loadSettings();
                    s.setCustomModsFolder(modsProfileKey, null);
                    if (!isKpeRow) {
                        // Also clear a folder that was set for the whole loader + MC version (Mods tab).
                        String mc = fabricMcVersion(installation.getVersionId());
                        String slug = LauncherSettings.detectLoaderSlug(installation.getVersionId());
                        if (mc != null && slug != null) s.setCustomModsFolder(slug + ":" + mc, null);
                    }
                    LauncherConfig.saveSettings(s);
                    refreshCustomModsFolderBar();
                    refreshModCardStates();
                    refreshMyGamesAsync();
                });
                moreBtn.getItems().add(resetModsItem);
            }
            moreBtn.getItems().add(new javafx.scene.control.SeparatorMenuItem());
        }

        javafx.scene.control.MenuItem openFolderItem = new javafx.scene.control.MenuItem("Open Version Folder");
        openFolderItem.setOnAction(e -> openInstallationFolder(installation));

        javafx.scene.control.MenuItem deleteItem = new javafx.scene.control.MenuItem("Delete");
        deleteItem.setOnAction(e -> handleDeleteInstallation(installation));

        moreBtn.getItems().addAll(openFolderItem, new javafx.scene.control.SeparatorMenuItem(), deleteItem);

        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(10, icon, textStack, playBtn, moreBtn);
        row.getStyleClass().add("install-row");
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return row;
    }

    /** Extracts the underlying vanilla Minecraft version for a modded install's display name.
     *  Prefers reading "inheritsFrom" from the version json (works for Forge, OptiFine, and
     *  Fabric-via-official-installer, whose folder names vary), falling back to Fabric's own
     *  "fabric-loader-<loader>-<mc>" naming convention for Fabric installs via our launcher. */
    private static String classifyVersionIconKey(String versionId) {
        if (versionId == null || versionId.isBlank()) return "VANILLA";
        String low = versionId.toLowerCase(java.util.Locale.ROOT);
        if (low.contains("fabric")) return "FABRIC";
        if (low.contains("quilt")) return "QUILT";
        if (low.contains("neoforge")) return "NEOFORGE";
        if (low.contains("forge")) return "FORGE";
        if (low.contains("optifine")) return "OPTIFINE";
        if (low.startsWith("b1.") || low.startsWith("a1.") || low.startsWith("c0.")
                || low.startsWith("rd-") || low.startsWith("inf-")) {
            return "OLD";
        }
        if (isSnapshotVersionId(low)) {
            return "SNAPSHOT";
        }
        return "VANILLA";
    }

    private static boolean isSnapshotVersionId(String low) {
        if (low.contains("-pre") || low.contains("-rc") || low.contains("snapshot")) return true;
        if (low.length() == 6
                && Character.isDigit(low.charAt(0))
                && Character.isDigit(low.charAt(1))
                && low.charAt(2) == 'w'
                && Character.isDigit(low.charAt(3))
                && Character.isDigit(low.charAt(4))) {
            char c5 = low.charAt(5);
            return c5 >= 'a' && c5 <= 'z';
        }
        return false;
    }

    private final java.util.Set<String> installedMcVersionsSet =
            java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final java.util.Map<String, java.util.Set<String>> installedLoadersByMcMap =
            new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String, java.util.Set<String>> installedBuildsByLoaderAndMcMap =
            new java.util.concurrent.ConcurrentHashMap<>();

    private boolean isMcVersionInstalled(String mcVersion) {
        return mcVersion != null && installedMcVersionsSet.contains(mcVersion);
    }

    private boolean isModLoaderInstalledForSelectedMc(String loaderName) {
        if (loaderName == null) return false;
        String mcVersion = versionComboBox != null ? versionComboBox.getSelectionModel().getSelectedItem() : null;
        if (mcVersion == null) return false;
        String lookupLoader = "KPE Client".equals(loaderName) ? "Fabric" : loaderName;
        java.util.Set<String> loaders = installedLoadersByMcMap.get(mcVersion);
        return loaders != null && loaders.contains(lookupLoader);
    }

    private boolean isLoaderBuildInstalledForSelectedMc(String buildItem) {
        if (buildItem == null || buildItem.isBlank()) return false;
        String mcVersion = versionComboBox != null ? versionComboBox.getSelectionModel().getSelectedItem() : null;
        String loaderName = modLoaderComboBox != null ? modLoaderComboBox.getSelectionModel().getSelectedItem() : null;
        if (mcVersion == null || loaderName == null) return false;
        String lookupLoader = "KPE Client".equals(loaderName) ? "Fabric" : loaderName;
        java.util.Set<String> builds = installedBuildsByLoaderAndMcMap.get(lookupLoader + "|" + mcVersion);
        if (builds == null || builds.isEmpty()) return false;
        String clean = buildItem.contains(" ")
                ? buildItem.substring(0, buildItem.indexOf(' ')).trim()
                : buildItem.trim();
        return builds.contains(clean) || builds.contains(buildItem.trim());
    }

    private static void applyCellInstalledClass(javafx.scene.control.ListCell<?> cell, boolean installed) {
        var classes = cell.getStyleClass();
        if (installed) {
            classes.remove("cell-uninstalled");
            if (!classes.contains("cell-installed")) {
                classes.add("cell-installed");
            }
        } else {
            classes.remove("cell-installed");
            if (!classes.contains("cell-uninstalled")) {
                classes.add("cell-uninstalled");
            }
        }
    }

    private static void applyDropdownInstalledClass(javafx.scene.control.ComboBox<?> box, boolean installed) {
        if (box == null) return;
        var classes = box.getStyleClass();
        if (installed) {
            classes.remove("dropdown-uninstalled");
            if (!classes.contains("dropdown-installed")) {
                classes.add("dropdown-installed");
            }
        } else {
            classes.remove("dropdown-installed");
            if (!classes.contains("dropdown-uninstalled")) {
                classes.add("dropdown-uninstalled");
            }
        }
    }

    private boolean isCurrentSelectionReadyOnDisk() {
        String selMc = versionComboBox != null ? versionComboBox.getSelectionModel().getSelectedItem() : null;
        String selLoader = modLoaderComboBox != null ? modLoaderComboBox.getSelectionModel().getSelectedItem() : "Vanilla";
        String selBuild = fabricLoaderVersionComboBox != null ? fabricLoaderVersionComboBox.getSelectionModel().getSelectedItem() : null;
        if (selMc == null) return false;
        if (selLoader == null || "Vanilla".equals(selLoader)) {
            return isModLoaderInstalledForSelectedMc("Vanilla");
        }
        if ("KPE Client".equals(selLoader)) {
            return isModLoaderInstalledForSelectedMc("KPE Client");
        }
        if (selBuild != null && !selBuild.isBlank()) {
            return isLoaderBuildInstalledForSelectedMc(selBuild);
        }
        return isModLoaderInstalledForSelectedMc(selLoader);
    }

    private void refreshComboBoxInstalledStyles() {
        String selMc = versionComboBox != null ? versionComboBox.getSelectionModel().getSelectedItem() : null;
        String selLoader = modLoaderComboBox != null ? modLoaderComboBox.getSelectionModel().getSelectedItem() : null;
        String selBuild = fabricLoaderVersionComboBox != null ? fabricLoaderVersionComboBox.getSelectionModel().getSelectedItem() : null;

        boolean mcInst = isMcVersionInstalled(selMc);
        boolean loaderInst = isModLoaderInstalledForSelectedMc(selLoader);
        boolean buildInst = isLoaderBuildInstalledForSelectedMc(selBuild);

        applyDropdownInstalledClass(versionComboBox, mcInst);
        applyDropdownInstalledClass(modLoaderComboBox, loaderInst);
        applyDropdownInstalledClass(fabricLoaderVersionComboBox, buildInst);

        if (modLoaderComboBox != null && modLoaderComboBox.getButtonCell() != null) {
            applyCellInstalledClass(modLoaderComboBox.getButtonCell(), loaderInst);
        }
        if (versionComboBox != null && versionComboBox.getButtonCell() != null) {
            applyCellInstalledClass(versionComboBox.getButtonCell(), mcInst);
        }
        if (fabricLoaderVersionComboBox != null && fabricLoaderVersionComboBox.getButtonCell() != null) {
            applyCellInstalledClass(fabricLoaderVersionComboBox.getButtonCell(), buildInst);
        }

        boolean readyOnDisk = isCurrentSelectionReadyOnDisk();
        if (installStateBadge != null) {
            installStateBadge.getStyleClass().removeAll("pojav-install-pill-ready", "pojav-install-pill-download");
            if (readyOnDisk) {
                installStateBadge.setText("● INSTALLED & READY");
                installStateBadge.getStyleClass().add("pojav-install-pill-ready");
            } else {
                installStateBadge.setText("⬇ NEEDS DOWNLOAD");
                installStateBadge.getStyleClass().add("pojav-install-pill-download");
            }
        }
        if (playButton != null && !playButton.isDisabled()) {
            playButton.getStyleClass().removeAll("btn-play-install", "btn-play-active");
            if (!playButton.getStyleClass().contains("btn-play")) {
                playButton.getStyleClass().add("btn-play");
            }
            if (readyOnDisk) {
                playButton.setText("▶  PLAY");
            } else {
                playButton.setText("⬇  INSTALL & PLAY");
                playButton.getStyleClass().add("btn-play-install");
            }
        }
    }

    private void applyBottomProgressFill(double fraction, boolean animate) {
        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        lastBottomProgressFraction = clamped;
        if (pojavTaskDrawer == null || bottomProgressFill == null) return;
        double totalW = pojavTaskDrawer.getWidth();
        if (totalW <= 1.0 && rootBorderPane != null) {
            totalW = rootBorderPane.getWidth();
        }
        double targetW = Math.max(0.0, totalW * clamped);
        if (bottomFillAnim != null) {
            bottomFillAnim.stop();
        }
        // Low-CPU: update width directly instead of spawning a layout-thrashing Timeline on every progress tick.
        bottomProgressFill.setPrefWidth(targetW);
        bottomProgressFill.setMaxWidth(targetW);
        if (bottomProgressTopLine != null) {
            bottomProgressTopLine.setPrefWidth(targetW);
            bottomProgressTopLine.setMaxWidth(targetW);
        }
    }

    private void openPojavTaskDrawer(String phaseText, String detailText) {
        downloadSpeedSampleTimeMs = System.currentTimeMillis();
        downloadSpeedSampleMb = 0.0;
        smoothedSpeedMbPerSec = 0.0;

        if (consoleBarRow != null) {
            consoleBarRow.setVisible(false);
            consoleBarRow.setManaged(false);
        }
        if (pojavTaskDrawer != null) {
            if (!pojavTaskDrawer.isVisible()) {
                pojavTaskDrawer.setOpacity(0.0);
                pojavTaskDrawer.setTranslateY(8.0);
                pojavTaskDrawer.setVisible(true);
                pojavTaskDrawer.setManaged(true);
                animateNodeReveal(pojavTaskDrawer, 160);
            }
        }
        if (taskPhaseBadge != null) {
            taskPhaseBadge.getStyleClass().removeAll("pojav-phase-badge-launch");
            if (!taskPhaseBadge.getStyleClass().contains("pojav-phase-badge")) {
                taskPhaseBadge.getStyleClass().add("pojav-phase-badge");
            }
            taskPhaseBadge.setText(phaseText);
        }
        if (taskSpeedSizeLabel != null) {
            taskSpeedSizeLabel.setText("Preparing...");
        }
        if (taskPercentBadge != null) {
            taskPercentBadge.setText("0%");
        }
        if (playButton != null) {
            playButton.setDisable(true);
            playButton.getStyleClass().removeAll("btn-play-install");
            if (!playButton.getStyleClass().contains("btn-play-active")) {
                playButton.getStyleClass().add("btn-play-active");
            }
            playButton.setText("⏳ " + phaseText + "...");
        }
        downloadProgress.setVisible(false);
        downloadProgress.setManaged(false);
        downloadProgress.setProgress(0.0);
        applyBottomProgressFill(0.0, false);
        progressDetailLabel.setVisible(true);
        progressDetailLabel.setManaged(true);
        progressDetailLabel.setText(detailText);
        cancelButton.setVisible(true);
        cancelButton.setManaged(true);
        cancelButton.setDisable(false);
    }

    private long lastPojavUiUpdateMs = 0L;
    private String lastPojavUiPhase = "";

    private void updatePojavTaskProgress(String phaseText, String versionLabel, site.kpeclub.launcher.download.DownloadProgress progress) {
        double pct = Math.max(0.0, Math.min(100.0, progress.percent()));
        long now = System.currentTimeMillis();
        boolean phaseChanged = phaseText != null && !phaseText.equals(lastPojavUiPhase);
        if (!phaseChanged && pct > 0.0 && pct < 99.9 && (now - lastPojavUiUpdateMs) < 90L) {
            return;
        }
        lastPojavUiUpdateMs = now;
        lastPojavUiPhase = phaseText != null ? phaseText : "";

        double dlMb = progress.downloadedMB();
        double totMb = Math.max(dlMb, progress.totalMB());
        if (dlMb < downloadSpeedSampleMb) {
            downloadSpeedSampleTimeMs = now;
            downloadSpeedSampleMb = dlMb;
            smoothedSpeedMbPerSec = 0.0;
        }
        long dt = now - downloadSpeedSampleTimeMs;
        if (dt >= 220 && dlMb >= downloadSpeedSampleMb) {
            double instSpeed = ((dlMb - downloadSpeedSampleMb) * 1000.0) / dt;
            smoothedSpeedMbPerSec = smoothedSpeedMbPerSec <= 0.01
                    ? instSpeed
                    : (smoothedSpeedMbPerSec * 0.65 + instSpeed * 0.35);
            downloadSpeedSampleTimeMs = now;
            downloadSpeedSampleMb = dlMb;
        }

        downloadProgress.setProgress(progress.fraction());
        applyBottomProgressFill(progress.fraction(), true);
        if (taskPhaseBadge != null) {
            taskPhaseBadge.setText(phaseText);
        }
        if (taskPercentBadge != null) {
            taskPercentBadge.setText(String.format(java.util.Locale.ROOT, "%.0f%%", pct));
        }
        if (taskSpeedSizeLabel != null) {
            String speedStr = smoothedSpeedMbPerSec >= 0.1
                    ? String.format(java.util.Locale.ROOT, "  •  %.1f MB/s", smoothedSpeedMbPerSec)
                    : "";
            taskSpeedSizeLabel.setText(String.format(java.util.Locale.ROOT, "%.1f / %.1f MB%s", dlMb, totMb, speedStr));
        }
        String fileStr = progress.currentFile() != null ? progress.currentFile() : "";
        progressDetailLabel.setText(versionLabel + (fileStr.isEmpty() ? "" : "  —  " + fileStr));
        statusLabel.setText(String.format(java.util.Locale.ROOT, "Downloading %s (%.0f%%)...", versionLabel, pct));
        consoleLabel.setText(String.format(java.util.Locale.ROOT, "%.0f%%  -  %.1f / %.1f MB  (%s)", pct, dlMb, totMb, fileStr));
        if (playButton != null) {
            playButton.setText(String.format(java.util.Locale.ROOT, "⏳ %.0f%%  Downloading", pct));
        }
    }

    private void setPojavLaunchingState(String versionLabel) {
        downloadProgress.setProgress(1.0);
        applyBottomProgressFill(1.0, true);
        if (taskPhaseBadge != null) {
            if (!taskPhaseBadge.getStyleClass().contains("pojav-phase-badge-launch")) {
                taskPhaseBadge.getStyleClass().add("pojav-phase-badge-launch");
            }
            taskPhaseBadge.setText("LAUNCHING");
        }
        if (taskPercentBadge != null) {
            taskPercentBadge.setText("100%");
        }
        if (taskSpeedSizeLabel != null) {
            taskSpeedSizeLabel.setText(" Starting JVM...");
        }
        progressDetailLabel.setText("Starting Minecraft " + versionLabel + "...");
        statusLabel.setText("Launching " + versionLabel + "...");
        consoleLabel.setText("Launching " + versionLabel + "...");
        if (playButton != null) {
            playButton.setText("▶  LAUNCHING...");
        }
    }

    private void setupComboBoxIcons() {
        // 1. Mod Loader ComboBox: caches graphic per cell and highlights loaders installed for the active MC version
        javafx.util.Callback<javafx.scene.control.ListView<String>, javafx.scene.control.ListCell<String>> loaderCellFactory =
                lv -> new javafx.scene.control.ListCell<>() {
                    private String lastKey = null;
                    private javafx.scene.Node cachedGraphic = null;

                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty || item == null || item.isBlank()) {
                            setText(null);
                            setGraphic(null);
                            getStyleClass().removeAll("cell-installed", "cell-uninstalled");
                        } else {
                            setText(item);
                            setGraphicTextGap(8);
                            if (!item.equals(lastKey) || cachedGraphic == null) {
                                lastKey = item;
                                cachedGraphic = createLoaderIconSized(loaderTypeFromName(item), 20);
                            }
                            setGraphic(cachedGraphic);
                            applyCellInstalledClass(this, isModLoaderInstalledForSelectedMc(item));
                        }
                    }
                };
        modLoaderComboBox.setCellFactory(loaderCellFactory);
        modLoaderComboBox.setButtonCell(loaderCellFactory.call(null));
        modLoaderComboBox.setOnShowing(e -> {
            refreshComboBoxInstalledStyles();
            if (modLoaderComboBox.getSkin() instanceof javafx.scene.control.skin.ComboBoxListViewSkin<?> skin
                    && skin.getPopupContent() instanceof ListView<?> lv) {
                lv.refresh();
            }
        });

        // 2. Minecraft Version ComboBox: reuses the existing graphic node across versions of the same category
        //    and applies O(1) .cell-installed / .cell-uninstalled background styling!
        javafx.util.Callback<javafx.scene.control.ListView<String>, javafx.scene.control.ListCell<String>> versionCellFactory =
                lv -> new javafx.scene.control.ListCell<>() {
                    private String lastIconKey = null;
                    private javafx.scene.Node cachedGraphic = null;

                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty || item == null || item.isBlank()) {
                            setText(null);
                            setGraphic(null);
                            getStyleClass().removeAll("cell-installed", "cell-uninstalled");
                        } else {
                            setText(item);
                            setGraphicTextGap(8);
                            String key = classifyVersionIconKey(item);
                            if (!key.equals(lastIconKey) || cachedGraphic == null) {
                                lastIconKey = key;
                                cachedGraphic = createVersionIconSized(item, 20);
                            }
                            setGraphic(cachedGraphic);
                            applyCellInstalledClass(this, isMcVersionInstalled(item));
                        }
                    }
                };
        versionComboBox.setCellFactory(versionCellFactory);
        versionComboBox.setButtonCell(versionCellFactory.call(null));

        // 3. Loader Build Version ComboBox: reuses graphic per active Mod Loader and highlights installed builds
        javafx.util.Callback<javafx.scene.control.ListView<String>, javafx.scene.control.ListCell<String>> buildCellFactory =
                lv -> new javafx.scene.control.ListCell<>() {
                    private String lastLoader = null;
                    private javafx.scene.Node cachedGraphic = null;

                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty || item == null || item.isBlank()) {
                            setText(null);
                            setGraphic(null);
                            getStyleClass().removeAll("cell-installed", "cell-uninstalled");
                        } else {
                            setText(item);
                            setGraphicTextGap(8);
                            String activeLoader = modLoaderComboBox.getSelectionModel().getSelectedItem();
                            String key = activeLoader == null ? "Vanilla" : activeLoader;
                            if (!key.equals(lastLoader) || cachedGraphic == null) {
                                lastLoader = key;
                                cachedGraphic = createLoaderIconSized(loaderTypeFromName(key), 18);
                            }
                            setGraphic(cachedGraphic);
                            applyCellInstalledClass(this, isLoaderBuildInstalledForSelectedMc(item));
                        }
                    }
                };
        fabricLoaderVersionComboBox.setCellFactory(buildCellFactory);
        fabricLoaderVersionComboBox.setButtonCell(buildCellFactory.call(null));
    }

    private static site.kpeclub.launcher.model.InstalledVersion.LoaderType loaderTypeFromName(String name) {
        if (name == null) return site.kpeclub.launcher.model.InstalledVersion.LoaderType.VANILLA;
        return switch (name.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "fabric" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.FABRIC;
            case "kpe client" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.KPE_CLIENT;
            case "quilt" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.QUILT;
            case "forge" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.FORGE;
            case "neoforge" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.NEOFORGE;
            case "optifine" -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.OPTIFINE;
            default -> site.kpeclub.launcher.model.InstalledVersion.LoaderType.VANILLA;
        };
    }

    private javafx.scene.layout.StackPane createVersionIconSized(String versionId, double size) {
        String low = versionId == null ? "" : versionId.toLowerCase(java.util.Locale.ROOT);
        if (low.contains("fabric")) {
            return createLoaderIconSized(site.kpeclub.launcher.model.InstalledVersion.LoaderType.FABRIC, size);
        } else if (low.contains("quilt")) {
            return createLoaderIconSized(site.kpeclub.launcher.model.InstalledVersion.LoaderType.QUILT, size);
        } else if (low.contains("neoforge")) {
            return createLoaderIconSized(site.kpeclub.launcher.model.InstalledVersion.LoaderType.NEOFORGE, size);
        } else if (low.contains("forge")) {
            return createLoaderIconSized(site.kpeclub.launcher.model.InstalledVersion.LoaderType.FORGE, size);
        } else if (low.contains("optifine")) {
            return createLoaderIconSized(site.kpeclub.launcher.model.InstalledVersion.LoaderType.OPTIFINE, size);
        }

        boolean isOld = low.startsWith("b1.") || low.startsWith("a1.") || low.startsWith("c0.") || low.startsWith("rd-") || low.startsWith("inf-");
        boolean isSnapshot = !isOld && isSnapshotVersionId(low);

        if (!isOld && !isSnapshot) {
            return createLoaderIconSized(site.kpeclub.launcher.model.InstalledVersion.LoaderType.VANILLA, size);
        }

        double s = size / 36.0;
        javafx.scene.canvas.Canvas canvas = new javafx.scene.canvas.Canvas(size, size);
        var g = canvas.getGraphicsContext2D();

        if (isSnapshot) {
            // Command Block icon for Snapshots / Pre-releases
            g.setFill(javafx.scene.paint.Color.web("#9A5B3E"));
            g.fillRect(0, 0, size, size);
            g.setFill(javafx.scene.paint.Color.web("#C87D55"));
            g.fillRect(3 * s, 3 * s, 30 * s, 30 * s);
            g.setFill(javafx.scene.paint.Color.web("#475569"));
            g.fillRect(9 * s, 9 * s, 18 * s, 18 * s);
            g.setFill(javafx.scene.paint.Color.web("#F59E0B"));
            g.fillRect(13 * s, 13 * s, 4 * s, 4 * s);
            g.fillRect(19 * s, 13 * s, 4 * s, 4 * s);
            g.setFill(javafx.scene.paint.Color.web("#38BDF8"));
            g.fillRect(16 * s, 19 * s, 4 * s, 4 * s);
        } else {
            // Classic Cobblestone / Old Alpha-Beta block icon
            g.setFill(javafx.scene.paint.Color.web("#475569"));
            g.fillRect(0, 0, size, size);
            g.setFill(javafx.scene.paint.Color.web("#64748B"));
            g.fillRect(3 * s, 3 * s, 13 * s, 12 * s);
            g.fillRect(19 * s, 4 * s, 14 * s, 11 * s);
            g.fillRect(4 * s, 18 * s, 15 * s, 14 * s);
            g.fillRect(21 * s, 19 * s, 12 * s, 13 * s);
            g.setFill(javafx.scene.paint.Color.web("#94A3B8"));
            g.fillRect(5 * s, 5 * s, 7 * s, 6 * s);
            g.fillRect(22 * s, 21 * s, 6 * s, 6 * s);
        }

        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(size, size);
        clip.setArcWidth(9 * s);
        clip.setArcHeight(9 * s);
        canvas.setClip(clip);

        javafx.scene.layout.StackPane box = new javafx.scene.layout.StackPane(canvas);
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }

    private javafx.scene.layout.StackPane createLoaderIcon(
            site.kpeclub.launcher.model.InstalledVersion.LoaderType loaderType) {
        return createLoaderIconSized(loaderType, 36);
    }

    private javafx.scene.layout.StackPane createLoaderIconSized(
            site.kpeclub.launcher.model.InstalledVersion.LoaderType loaderType, double size) {
        double s = size / 36.0;
        javafx.scene.canvas.Canvas canvas = new javafx.scene.canvas.Canvas(size, size);
        var g = canvas.getGraphicsContext2D();
        switch (loaderType) {
            case VANILLA -> {
                // Classic Minecraft Grass Block pixel-art icon
                g.setFill(javafx.scene.paint.Color.web("#7B5230"));
                g.fillRect(0, 0, size, size);
                g.setFill(javafx.scene.paint.Color.web("#5D3C21"));
                g.fillRect(4 * s, 18 * s, 5 * s, 5 * s);
                g.fillRect(22 * s, 24 * s, 6 * s, 5 * s);
                g.fillRect(12 * s, 28 * s, 5 * s, 4 * s);
                g.setFill(javafx.scene.paint.Color.web("#93643D"));
                g.fillRect(15 * s, 17 * s, 5 * s, 4 * s);
                g.fillRect(27 * s, 16 * s, 5 * s, 5 * s);
                g.setFill(javafx.scene.paint.Color.web("#58A83E"));
                g.fillRect(0, 0, size, 11 * s);
                g.fillRect(0, 11 * s, 7 * s, 4 * s);
                g.fillRect(12 * s, 11 * s, 8 * s, 5 * s);
                g.fillRect(25 * s, 11 * s, 11 * s, 3 * s);
                g.setFill(javafx.scene.paint.Color.web("#72C850"));
                g.fillRect(3 * s, 2 * s, 10 * s, 4 * s);
                g.fillRect(19 * s, 3 * s, 9 * s, 4 * s);
                g.setFill(javafx.scene.paint.Color.web("#3E7B2B"));
                g.fillRect(7 * s, 11 * s, 5 * s, 2 * s);
                g.fillRect(20 * s, 11 * s, 5 * s, 2 * s);
            }
            case KPE_CLIENT -> {
                // Branded KPE Client electric-blue badge with bold white K monogram
                g.setFill(javafx.scene.paint.Color.web("#1D4ED8"));
                g.fillRect(0, 0, size, size);
                g.setFill(javafx.scene.paint.Color.web("#3B82F6"));
                g.fillRect(0, 0, size, 10 * s);
                g.setFill(javafx.scene.paint.Color.web("#60A5FA"));
                g.fillRect(0, size - 4 * s, size, 4 * s);
                g.setFill(javafx.scene.paint.Color.WHITE);
                g.setFont(javafx.scene.text.Font.font("System", javafx.scene.text.FontWeight.BLACK, 20 * s));
                g.fillText("K", 11 * s, 25 * s);
            }
            case FABRIC -> {
                // Fabric woven parchment / scroll icon
                g.setFill(javafx.scene.paint.Color.web("#E8DEC8"));
                g.fillRect(0, 0, size, size);
                g.setFill(javafx.scene.paint.Color.web("#CFC1A5"));
                g.fillRect(0, 27 * s, size, 9 * s);
                g.setFill(javafx.scene.paint.Color.web("#3B312B"));
                g.fillRoundRect(7 * s, 7 * s, 22 * s, 16 * s, 4 * s, 4 * s);
                g.setFill(javafx.scene.paint.Color.web("#F4EDE0"));
                g.fillRect(10 * s, 10 * s, 16 * s, 3 * s);
                g.fillRect(10 * s, 16 * s, 11 * s, 3 * s);
                g.setFill(javafx.scene.paint.Color.web("#8C735B"));
                g.fillRect(11 * s, 25 * s, 14 * s, 4 * s);
            }
            case QUILT -> {
                // Quilt patchwork diamond emblem on deep violet
                g.setFill(javafx.scene.paint.Color.web("#2E1065"));
                g.fillRect(0, 0, size, size);
                g.setFill(javafx.scene.paint.Color.web("#7C3AED"));
                g.fillRect(6 * s, 6 * s, 11 * s, 11 * s);
                g.setFill(javafx.scene.paint.Color.web("#EC4899"));
                g.fillRect(19 * s, 6 * s, 11 * s, 11 * s);
                g.setFill(javafx.scene.paint.Color.web("#38BDF8"));
                g.fillRect(6 * s, 19 * s, 11 * s, 11 * s);
                g.setFill(javafx.scene.paint.Color.web("#C084FC"));
                g.fillRect(19 * s, 19 * s, 11 * s, 11 * s);
            }
            case NEOFORGE -> {
                // NeoForge copper/orange fox-gear badge
                g.setFill(javafx.scene.paint.Color.web("#271713"));
                g.fillRect(0, 0, size, size);
                g.setFill(javafx.scene.paint.Color.web("#EA580C"));
                g.fillPolygon(new double[]{7 * s, 13 * s, 15 * s}, new double[]{24 * s, 8 * s, 20 * s}, 3);
                g.fillPolygon(new double[]{29 * s, 23 * s, 21 * s}, new double[]{24 * s, 8 * s, 20 * s}, 3);
                g.setFill(javafx.scene.paint.Color.web("#FB923C"));
                g.fillPolygon(new double[]{7 * s, 29 * s, 18 * s}, new double[]{18 * s, 18 * s, 30 * s}, 3);
                g.setFill(javafx.scene.paint.Color.web("#FDE047"));
                g.fillRect(13 * s, 21 * s, 3 * s, 3 * s);
                g.fillRect(20 * s, 21 * s, 3 * s, 3 * s);
            }
            case FORGE -> {
                // Forge metallic anvil icon on dark slate
                g.setFill(javafx.scene.paint.Color.web("#1F2633"));
                g.fillRect(0, 0, size, size);
                g.setFill(javafx.scene.paint.Color.web("#F59E0B"));
                g.fillRect(0, 31 * s, size, 5 * s);
                g.setFill(javafx.scene.paint.Color.web("#CBD5E1"));
                g.fillRect(6 * s, 10 * s, 24 * s, 5 * s);
                g.fillRect(10 * s, 15 * s, 16 * s, 4 * s);
                g.setFill(javafx.scene.paint.Color.web("#94A3B8"));
                g.fillRect(13 * s, 19 * s, 10 * s, 6 * s);
                g.fillRect(8 * s, 25 * s, 20 * s, 4 * s);
            }
            case OPTIFINE -> {
                // Authentic OptiFine crimson cape badge with bold golden pixel "OF"
                g.setFill(javafx.scene.paint.Color.web("#6B141A"));
                g.fillRect(0, 0, size, size);
                g.setFill(javafx.scene.paint.Color.web("#991B1B"));
                g.fillRect(3 * s, 3 * s, 30 * s, 30 * s);
                // Gold pixel 'O' (x: 6..16, y: 10..26)
                g.setFill(javafx.scene.paint.Color.web("#FACC15"));
                g.fillRect(6 * s, 10 * s, 10 * s, 3.2 * s);
                g.fillRect(6 * s, 22.8 * s, 10 * s, 3.2 * s);
                g.fillRect(6 * s, 10 * s, 3.2 * s, 16 * s);
                g.fillRect(12.8 * s, 10 * s, 3.2 * s, 16 * s);
                // Gold pixel 'F' (x: 20..30, y: 10..26)
                g.fillRect(20 * s, 10 * s, 3.2 * s, 16 * s);
                g.fillRect(20 * s, 10 * s, 10 * s, 3.2 * s);
                g.fillRect(20 * s, 16.8 * s, 8 * s, 3.2 * s);
            }
        }
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(size, size);
        clip.setArcWidth(9 * s);
        clip.setArcHeight(9 * s);
        canvas.setClip(clip);

        javafx.scene.layout.StackPane box = new javafx.scene.layout.StackPane(canvas);
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }

    private String fabricMcVersion(String versionId) {
        try {
            java.nio.file.Path json = LauncherConfig.VERSIONS_DIR.resolve(versionId).resolve(versionId + ".json");
            if (java.nio.file.Files.exists(json)) {
                var jsonObj = com.google.gson.JsonParser
                        .parseString(java.nio.file.Files.readString(json)).getAsJsonObject();
                if (jsonObj.has("inheritsFrom")) {
                    return jsonObj.get("inheritsFrom").getAsString();
                }
            }
        } catch (Exception ignored) {
            // fall through to the naming-convention guess below
        }
        for (String prefix : new String[]{"fabric-loader-", "quilt-loader-"}) {
            if (versionId.startsWith(prefix)) {
                String rest = versionId.substring(prefix.length());
                int nextDash = rest.indexOf('-');
                if (nextDash >= 0 && nextDash + 1 < rest.length()) {
                    return rest.substring(nextDash + 1);
                }
            }
        }
        int firstDash = versionId.indexOf('-');
        if (firstDash > 0) {
            String firstToken = versionId.substring(0, firstDash);
            if (firstToken.startsWith("1.")) {
                return firstToken;
            }
        }
        int lastDash = versionId.lastIndexOf('-');
        return lastDash >= 0 ? versionId.substring(lastDash + 1) : versionId;
    }

    /** Extracts the Fabric loader version from a "fabric-loader-<loader>-<mc>" folder id, if possible. */
    private String extractFabricLoaderVersion(String versionId, String mcVersion) {
        String prefix = "fabric-loader-";
        String suffix = "-" + mcVersion;
        if (versionId.startsWith(prefix) && versionId.endsWith(suffix)
                && versionId.length() > prefix.length() + suffix.length()) {
            return versionId.substring(prefix.length(), versionId.length() - suffix.length());
        }
        return null;
    }

    private long folderSizeBytes(java.nio.file.Path dir) {
        try (var stream = java.nio.file.Files.walk(dir)) {
            return stream.filter(java.nio.file.Files::isRegularFile)
                    .mapToLong(p -> {
                        try {
                            return java.nio.file.Files.size(p);
                        } catch (java.io.IOException e) {
                            return 0L;
                        }
                    })
                    .sum();
        } catch (Exception e) {
            return 0L;
        }
    }

    /** Sets this installation as the active Play-screen selection, then immediately triggers
     *  the same launch flow as the main Play button (download-if-needed + launch). */
    private void handlePlayInstallation(site.kpeclub.launcher.model.InstalledVersion installation) {
        var loaderType = installation.getLoaderType();

        if (loaderType == site.kpeclub.launcher.model.InstalledVersion.LoaderType.FORGE
                || loaderType == site.kpeclub.launcher.model.InstalledVersion.LoaderType.NEOFORGE
                || loaderType == site.kpeclub.launcher.model.InstalledVersion.LoaderType.QUILT
                || loaderType == site.kpeclub.launcher.model.InstalledVersion.LoaderType.OPTIFINE) {
            String mcVersion = fabricMcVersion(installation.getVersionId());
            suppressSelectionSave = true;
            try {
                if (mcVersion != null && !mcVersion.isBlank()) {
                    if (!versionComboBox.getItems().contains(mcVersion)) {
                        versionComboBox.getItems().add(0, mcVersion);
                    }
                    versionComboBox.getSelectionModel().select(mcVersion);
                }
                String loaderName = loaderType.getLabel();
                if (modLoaderComboBox.getItems().contains(loaderName)) {
                    modLoaderComboBox.getSelectionModel().select(loaderName);
                }
            } finally {
                suppressSelectionSave = false;
            }
            saveSelectedVersionAndLoader();
            launchInstalledVersionDirectly(installation);
            return;
        }

        if (loaderType == site.kpeclub.launcher.model.InstalledVersion.LoaderType.KPE_CLIENT) {
            String mcVersion = fabricMcVersion(installation.getVersionId());
            String loaderVer = extractFabricLoaderVersion(installation.getVersionId(), mcVersion);
            preferredFabricLoaderVersion = loaderVer;
            boolean prevSuppress = suppressSelectionSave;
            suppressSelectionSave = true;
            try {
                modLoaderComboBox.getSelectionModel().select("KPE Client");
                // The KPE Client whitelist is applied by the loader listener above; make sure the
                // version combo actually lists the requested whitelisted version before selecting it.
                if (mcVersion != null && !mcVersion.isBlank()
                        && site.kpeclub.launcher.launch.FpsBoost.isKpeClientSupportedVersion(mcVersion)) {
                    if (!versionComboBox.getItems().contains(mcVersion)) {
                        versionComboBox.getItems().add(0, mcVersion);
                    }
                    versionComboBox.getSelectionModel().select(mcVersion);
                }
            } finally {
                suppressSelectionSave = prevSuppress;
            }
            try {
                showPlayView();
                navPlayButton.setSelected(true);
                handlePlay();
            } finally {
                preferredFabricLoaderVersion = null;
            }
            return;
        }

        if (installation.isFabric()) {
            String mcVersion = fabricMcVersion(installation.getVersionId());
            String loaderVer = extractFabricLoaderVersion(installation.getVersionId(), mcVersion);
            if (loaderVer == null) {
                // Custom-named Fabric installation (e.g. from official installer) — launch directly
                launchInstalledVersionDirectly(installation);
                return;
            }
            if (!versionComboBox.getItems().contains(mcVersion)) {
                versionComboBox.getItems().add(0, mcVersion);
            }
            preferredFabricLoaderVersion = loaderVer;
            try {
                versionComboBox.getSelectionModel().select(mcVersion);
                modLoaderComboBox.getSelectionModel().select("Fabric");
                showPlayView();
                navPlayButton.setSelected(true);
                handlePlay();
            } finally {
                preferredFabricLoaderVersion = null;
            }
            return;
        } else {
            if (!versionComboBox.getItems().contains(installation.getVersionId())) {
                versionComboBox.getItems().add(0, installation.getVersionId());
            }
            versionComboBox.getSelectionModel().select(installation.getVersionId());
            modLoaderComboBox.getSelectionModel().select("Vanilla");
        }
        showPlayView();
        navPlayButton.setSelected(true);
        handlePlay(); // reuse the exact same download-if-needed + launch flow as the main Play button
    }

    /** Launches an already-cached installation directly by its exact version ID, skipping
     *  the Play screen's version/loader dropdown resolution entirely — used for loader
     *  types (Forge, OptiFine, or custom-named Fabric profiles) that dropdown doesn't have a picker for. */
    private void launchInstalledVersionDirectly(site.kpeclub.launcher.model.InstalledVersion installation) {
        if (session == null) {
            showPlayView();
            navPlayButton.setSelected(true);
            statusLabel.setText("Select a Premium or Cracked account first.");
            showAccountSwitcherDialog();
            return;
        }
        if (runningGameProcess != null && runningGameProcess.isAlive()) {
            if (!confirmLaunchWhileRunning()) {
                statusLabel.setText("Launch cancelled — another instance is already running.");
                return;
            }
        }

        showPlayView();
        navPlayButton.setSelected(true);

        final int[] resolution = getResolution();
        final String versionId = installation.getVersionId();

        openPojavTaskDrawer("PREPARING", "Checking files for " + versionId + "...");
        statusLabel.setText("Preparing " + versionId + "...");
        consoleLabel.setText("Checking files for " + versionId + " (" +
                installation.getLoaderType().getLabel() + ")...");

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                JavaChoice choice = JavaChoice.from(LauncherConfig.loadSettings());
                PlatformInfo.Arch arch = choice.arch();

                java.nio.file.Path versionJsonPath = LauncherConfig.VERSIONS_DIR
                        .resolve(versionId).resolve(versionId + ".json");
                JsonObject versionJson = com.google.gson.JsonParser
                        .parseString(java.nio.file.Files.readString(versionJsonPath)).getAsJsonObject();
                if (versionJson.has("inheritsFrom")) {
                    JsonObject resolved = site.kpeclub.launcher.util.VersionInheritanceResolver
                            .resolve(versionJson, LauncherConfig.VERSIONS_DIR);
                    if (resolved != null) versionJson = resolved;
                }

                if (!GameDownloader.isFullyDownloaded(versionId, arch) && versionJson.has("downloads")) {
                    Platform.runLater(() -> {
                        if (taskPhaseBadge != null) taskPhaseBadge.setText("DOWNLOADING");
                        progressDetailLabel.setText("Downloading " + versionId + "...");
                        statusLabel.setText("Downloading " + versionId + "...");
                        playButton.setText("⏳ DOWNLOADING...");
                    });
                    try {
                        new GameDownloader().downloadVersion(
                                versionJson, arch,
                                progress -> Platform.runLater(() -> updatePojavTaskProgress("DOWNLOADING", versionId, progress)),
                                this::isCancelled);
                    } catch (java.io.IOException ignored) {
                        Platform.runLater(() -> consoleLabel.setText(
                                "Could not verify files (offline?) — trying to launch anyway."));
                    }
                }

                if (isCancelled()) return null;

                ensureJavaFor(versionId, choice, versionJson, this::isCancelled);

                if (isCancelled()) return null;

                if (!GameLauncher.isLegacy1165OrOlder(versionId, versionJson)) {
                    ensureMesaIfBypassEnabled(arch, this::isCancelled);
                }

                if (isCancelled()) return null;

                Platform.runLater(() -> setPojavLaunchingState(versionId));

                try {
                    site.kpeclub.launcher.launch.FpsBoost.removeBundledKpeClientMods(LauncherConfig.GAME_DIR);
                } catch (Exception ignored) {
                }
                String loaderName = installation.getLoaderType().getLabel().toLowerCase(java.util.Locale.ROOT);
                if (List.of("forge", "neoforge", "quilt", "fabric").contains(loaderName)) {
                    JsonObject raw = com.google.gson.JsonParser
                            .parseString(java.nio.file.Files.readString(versionJsonPath)).getAsJsonObject();
                    boolean hasCustomMods = LauncherConfig.loadSettings().resolveCustomModsFolder(versionId, false) != null;
                    if (!hasCustomMods && raw.has("inheritsFrom")) {
                        try {
                            site.kpeclub.launcher.download.ModInstaller.syncModsForVersion(
                                    raw.get("inheritsFrom").getAsString(), loaderName);
                        } catch (Exception ignored) {
                        }
                    }
                }

                MinecraftSession launchSession = freshSession(session);
                if (isCancelled()) return null;
                Process launchedProcess = new GameLauncher().launch(
                        versionId, launchSession, null, null,
                        resolution[0], resolution[1], choice);
                if (isCancelled()) { // cancelled while Java was starting
                    launchedProcess.destroy();
                    return null;
                }
                runningGameProcess = launchedProcess;
                watchForCrash(launchedProcess);
                cleanUpClientModOnExit(launchedProcess);
                return null;
            }
        };

        currentDownloadTask = task;

        task.setOnSucceeded(e -> {
            statusLabel.setText("Minecraft is starting... this can take a minute.");
            consoleLabel.setText("Minecraft launched (" + GameLauncher.lastJavaUsed() + ").");
            resetDownloadUi();
            hideLauncherWhileGameRunningIfConfigured();
        });
        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            String msg = ex != null ? ex.getMessage() : "Unknown error";
            statusLabel.setText("Could not start Minecraft: " + msg);
            consoleLabel.setText("Launch failed: " + msg);
            resetDownloadUi();
        });
        task.setOnCancelled(e -> {
            statusLabel.setText("Launch cancelled.");
            consoleLabel.setText("Launch cancelled.");
            resetDownloadUi();
        });
        startDaemon(task, "kpe-direct-launch");
    }

    private void openInstallationFolder(site.kpeclub.launcher.model.InstalledVersion installation) {
        java.nio.file.Path dir = LauncherConfig.VERSIONS_DIR.resolve(installation.getVersionId());
        try {
            new ProcessBuilder(site.kpeclub.launcher.util.Safe.windowsExe("explorer.exe"), dir.toAbsolutePath().toString()).start();
        } catch (java.io.IOException e) {
            statusLabel.setText("Could not open folder: " + e.getMessage());
        }
    }

    private void handleDeleteInstallation(site.kpeclub.launcher.model.InstalledVersion installation) {
        if (installation.getLoaderType() == site.kpeclub.launcher.model.InstalledVersion.LoaderType.KPE_CLIENT) {
            String mcVersion = fabricMcVersion(installation.getVersionId());
            boolean confirmed = ModernDialog.showConfirm(
                    resolveStage(),
                    ModernDialog.Tone.DANGER,
                    "REMOVE KPE CLIENT",
                    "Remove KPE Client",
                    "Remove KPE Client " + mcVersion + "?",
                    "This removes the KPE Client mod for Minecraft " + mcVersion +
                            " from your installations list. Your Fabric " + mcVersion + " profile will remain intact.",
                    "Remove",
                    "Cancel"
            );
            if (!confirmed) return;
            try {
                site.kpeclub.launcher.launch.FpsBoost.removeBundledKpeClientModForVersion(mcVersion, LauncherConfig.GAME_DIR);
                LauncherConfig.unmarkKpeClientInstalled(mcVersion);
                loaderDropdownCache.clear();
                refreshInstalledIndexAsync();
                statusLabel.setText("Removed KPE Client " + mcVersion);
                loadInstallationsList();
            } catch (java.io.IOException e) {
                statusLabel.setText("Could not remove KPE Client: " + e.getMessage());
            }
            return;
        }

        boolean confirmed = ModernDialog.showConfirm(
                resolveStage(),
                ModernDialog.Tone.DANGER,
                "DELETE VERSION",
                "Delete Installation",
                "Delete " + installation.getVersionId() + "?",
                "This removes the version files from disk (" +
                        String.format("%.1f MB", installation.getSizeMB()) + "). This action cannot be undone.",
                "Delete",
                "Cancel"
        );
        if (!confirmed) return;

        java.nio.file.Path dir = LauncherConfig.VERSIONS_DIR.resolve(installation.getVersionId());
        try {
            deleteRecursively(dir);
            loaderDropdownCache.clear();
            refreshInstalledIndexAsync();
            statusLabel.setText("Deleted " + installation.getVersionId());
            loadInstallationsList();
        } catch (java.io.IOException e) {
            statusLabel.setText("Could not delete: " + e.getMessage());
        }
    }

    private void deleteRecursively(java.nio.file.Path dir) throws java.io.IOException {
        if (dir == null || !java.nio.file.Files.exists(dir)) return;
        java.nio.file.Files.walkFileTree(dir, java.util.EnumSet.noneOf(java.nio.file.FileVisitOption.class), 16,
                new java.nio.file.SimpleFileVisitor<>() {
                    @Override
                    public java.nio.file.FileVisitResult preVisitDirectory(
                            java.nio.file.Path d, java.nio.file.attribute.BasicFileAttributes attrs) {
                        if (!d.equals(dir) && (attrs.isSymbolicLink() || attrs.isOther())) {
                            try { java.nio.file.Files.deleteIfExists(d); } catch (java.io.IOException ignored) {}
                            return java.nio.file.FileVisitResult.SKIP_SUBTREE;
                        }
                        return java.nio.file.FileVisitResult.CONTINUE;
                    }

                    @Override
                    public java.nio.file.FileVisitResult visitFile(
                            java.nio.file.Path file, java.nio.file.attribute.BasicFileAttributes attrs) {
                        try { java.nio.file.Files.deleteIfExists(file); } catch (java.io.IOException ignored) {}
                        return java.nio.file.FileVisitResult.CONTINUE;
                    }

                    @Override
                    public java.nio.file.FileVisitResult postVisitDirectory(
                            java.nio.file.Path d, java.io.IOException exc) {
                        try { java.nio.file.Files.deleteIfExists(d); } catch (java.io.IOException ignored) {}
                        return java.nio.file.FileVisitResult.CONTINUE;
                    }
                });
    }

    // ---------------- Resolution settings ----------------

    private javafx.animation.PauseTransition selectionSaveDebounce;

    private void scheduleSaveSelectedVersionAndLoader() {
        if (suppressSelectionSave) return;
        if (selectionSaveDebounce == null) {
            selectionSaveDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(220));
            selectionSaveDebounce.setOnFinished(e -> saveSelectedVersionAndLoader());
        }
        selectionSaveDebounce.playFromStart();
    }

    private void saveSelectedVersionAndLoader() {
        if (suppressSelectionSave) return;
        // Run on the FX thread like every other settings writer so a slow background write can never
        // overwrite newer settings (custom mods folders, wallpaper, Java path, ...) with a stale snapshot.
        synchronized (LauncherConfig.class) {
            LauncherSettings settings = LauncherConfig.loadSettings();
            final String ver = versionComboBox.getSelectionModel().getSelectedItem();
            final String loader = modLoaderComboBox.getSelectionModel().getSelectedItem();
            final String fabricVer = fabricLoaderVersionComboBox.getSelectionModel().getSelectedItem();
            if (ver != null) settings.setLastSelectedVersion(ver);
            if (loader != null) settings.setLastSelectedModLoader(loader);
            if (fabricVer != null) settings.setLastSelectedFabricLoaderVersion(fabricVer);
            LauncherConfig.saveSettings(settings);
        }
    }

    /** Synchronously persists the active version/loader selection before shutdown so rapid closes never lose it. */
    private void flushPendingSelectionSave() {
        if (selectionSaveDebounce != null) {
            selectionSaveDebounce.stop();
        }
        if (suppressSelectionSave || versionComboBox == null) return;
        final String ver = versionComboBox.getSelectionModel().getSelectedItem();
        final String loader = modLoaderComboBox != null ? modLoaderComboBox.getSelectionModel().getSelectedItem() : null;
        final String fabricVer = fabricLoaderVersionComboBox != null ? fabricLoaderVersionComboBox.getSelectionModel().getSelectedItem() : null;
        if (ver == null && loader == null && fabricVer == null) return;
        try {
            LauncherSettings settings = LauncherConfig.loadSettings();
            if (ver != null) settings.setLastSelectedVersion(ver);
            if (loader != null) settings.setLastSelectedModLoader(loader);
            if (fabricVer != null) settings.setLastSelectedFabricLoaderVersion(fabricVer);
            LauncherConfig.saveSettings(settings);
        } catch (Exception ignored) {
            // Best-effort save on exit
        }
    }

    /** Re-selects the last-used version + mod loader once the version dropdown has been
     *  populated (called after loadVersions() completes). If the saved version isn't in
     *  the list (e.g. offline and never downloaded), leaves whatever loadVersions() already
     *  auto-selected as a sensible fallback rather than leaving nothing selected. */
    private void restoreSelectedVersionAndLoader(String savedVersion, String savedLoader) {
        suppressSelectionSave = true;
        try {
            boolean kpeLoader = "KPE Client".equals(savedLoader);
            if (savedLoader != null && modLoaderComboBox.getItems().contains(savedLoader)) {
                modLoaderComboBox.getSelectionModel().select(savedLoader);
            }
            boolean versionAllowed = savedVersion != null
                    && versionComboBox.getItems().contains(savedVersion)
                    && (!kpeLoader || site.kpeclub.launcher.launch.FpsBoost.isKpeClientSupportedVersion(savedVersion));
            if (versionAllowed) {
                versionComboBox.getSelectionModel().select(savedVersion);
            }
        } finally {
            suppressSelectionSave = false;
        }
        // Fabric loader version dropdown populates asynchronously (network call) via the
        // versionComboBox listener above — restoring its selection happens once it loads,
        // see loadFabricLoaderVersions()'s task.setOnSucceeded.
    }

    private void setupResolutionField(TextField field, int defaultVal, int minVal, int maxVal) {
        field.textProperty().addListener((obs, old, val) -> {
            if (val == null) return;
            String digits = val.replaceAll("[^0-9]", "");
            if (digits.length() > 5) digits = digits.substring(0, 5);
            if (!digits.equals(val)) {
                field.setText(digits);
                return;
            }
            saveResolutionSettings();
        });
        field.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                normalizeResolutionField(field, defaultVal, minVal, maxVal);
                saveResolutionSettings();
            }
        });
        field.setOnAction(e -> {
            normalizeResolutionField(field, defaultVal, minVal, maxVal);
            saveResolutionSettings();
        });
    }

    private void normalizeResolutionField(TextField field, int defaultVal, int minVal, int maxVal) {
        try {
            String raw = field.getText() == null ? "" : field.getText().trim();
            if (raw.isEmpty()) {
                field.setText(String.valueOf(defaultVal));
                return;
            }
            int parsed = Integer.parseInt(raw);
            int clamped = Math.max(minVal, Math.min(maxVal, parsed));
            if (clamped != parsed) {
                field.setText(String.valueOf(clamped));
            }
        } catch (NumberFormatException e) {
            field.setText(String.valueOf(defaultVal));
        }
    }

    private void loadResolutionSettings() {
        LauncherSettings settings = LauncherConfig.loadSettings();
        int w = Math.max(320, Math.min(7680, settings.getGameWidth() > 0 ? settings.getGameWidth() : 1280));
        int h = Math.max(240, Math.min(4320, settings.getGameHeight() > 0 ? settings.getGameHeight() : 720));
        widthField.setText(String.valueOf(w));
        heightField.setText(String.valueOf(h));
    }

    private void saveResolutionSettings() {
        try {
            int width = Integer.parseInt(widthField.getText().trim());
            int height = Integer.parseInt(heightField.getText().trim());
            if (width < 320 || width > 7680 || height < 240 || height > 4320) {
                return; // wait until focus loss or valid range before saving
            }
            LauncherSettings settings = LauncherConfig.loadSettings();
            settings.setGameWidth(width);
            settings.setGameHeight(height);
            LauncherConfig.saveSettings(settings);
        } catch (NumberFormatException ignored) {
            // user is mid-typing (e.g. field temporarily empty) — don't save garbage
        }
    }

    private void loadKeepOpenSetting() {
        LauncherSettings settings = LauncherConfig.loadSettings();
        keepOpenCheckBox.setSelected(settings.isKeepLauncherOpenWhileGameRunning());
    }

    private void saveKeepOpenSetting() {
        LauncherSettings settings = LauncherConfig.loadSettings();
        settings.setKeepLauncherOpenWhileGameRunning(keepOpenCheckBox.isSelected());
        LauncherConfig.saveSettings(settings);
    }

    // ---------------- Wallpaper & Theme ----------------

    /** RAM slider, Java path, version-type toggles and the 32/64-bit info line. */
    private void setupAdvancedSettings() {
        LauncherSettings s = LauncherConfig.loadSettings();

        // --- system info (probed asynchronously so Settings tab never blocks) ---
        boolean launcher64 = PlatformInfo.isLauncherJvm64Bit();
        systemInfoLabel.setText("Checking system hardware...");
        startDaemon(() -> {
            long totalMb = PlatformInfo.totalPhysicalMemoryMb();
            String desc = PlatformInfo.describe();
            Platform.runLater(() -> systemInfoLabel.setText("Your PC: " + desc
                    + (totalMb > 0 ? ", " + Math.round(totalMb / 1024.0) + " GB RAM" : "")
                    + ". Launcher is " + (launcher64 ? "64" : "32") + "-bit. "
                    + "Minecraft uses " + (PlatformInfo.isOs64Bit() ? "64-bit" : "32-bit") + " Java automatically."));
        }, "kpe-sysinfo-probe");

        // --- RAM ---
        int max = PlatformInfo.maxSafeHeapMb(PlatformInfo.isOs64Bit());
        ramSlider.setMax(Math.max(1024, Math.min(max, 16384)));
        ramSlider.setMin(512);
        ramHintLabel.setText(PlatformInfo.isOs64Bit()
                ? "Auto picks a good amount for your PC. More RAM helps with mods and big worlds."
                : "32-bit Windows can only give Minecraft about 1 GB of RAM.");
        int saved = s.getRamMb();
        ramSlider.setValue(saved > 0 ? saved : Math.min(2048, ramSlider.getMax()));
        ramValueLabel.setText(saved > 0 ? formatRam(saved) : "Auto");
        javafx.animation.PauseTransition ramSaveDebounce =
                new javafx.animation.PauseTransition(javafx.util.Duration.millis(250));
        final boolean[] suppressRamSave = { false };
        ramSaveDebounce.setOnFinished(ev -> {
            if (suppressRamSave[0]) return;
            int mb = (int) (Math.round(ramSlider.getValue() / 256.0) * 256);
            LauncherSettings cur = LauncherConfig.loadSettings();
            cur.setRamMb(mb);
            LauncherConfig.saveSettings(cur);
        });
        ramSlider.valueProperty().addListener((obs, o, v) -> {
            if (suppressRamSave[0]) return;
            int mb = (int) (Math.round(v.doubleValue() / 256.0) * 256);
            ramValueLabel.setText(formatRam(mb));
            ramSaveDebounce.playFromStart();
        });
        ramAutoButton.setOnAction(e -> {
            ramSaveDebounce.stop();
            suppressRamSave[0] = true;
            try {
                ramSlider.setValue(Math.min(2048, ramSlider.getMax()));
            } finally {
                suppressRamSave[0] = false;
            }
            LauncherSettings cur = LauncherConfig.loadSettings();
            cur.setRamMb(0);
            LauncherConfig.saveSettings(cur);
            ramValueLabel.setText("Auto");
        });

        // --- version types ---
        showSnapshotsCheckBox.setSelected(s.isShowSnapshots());
        showOldVersionsCheckBox.setSelected(s.isShowOldVersions());
        showSnapshotsCheckBox.selectedProperty().addListener((obs, o, v) -> {
            LauncherSettings cur = LauncherConfig.loadSettings();
            cur.setShowSnapshots(v);
            LauncherConfig.saveSettings(cur);
            loadVersions();
        });
        showOldVersionsCheckBox.selectedProperty().addListener((obs, o, v) -> {
            LauncherSettings cur = LauncherConfig.loadSettings();
            cur.setShowOldVersions(v);
            LauncherConfig.saveSettings(cur);
            loadVersions();
        });

        // --- FPS boost & Old PC GPU driver bypass ---
        fpsBoostCheckBox.setSelected(s.isFpsBoost());
        fpsBoostCheckBox.selectedProperty().addListener((obs, o, v) -> {
            LauncherSettings cur = LauncherConfig.loadSettings();
            cur.setFpsBoost(v);
            LauncherConfig.saveSettings(cur);
        });
        driverBypassCheckBox.setSelected(s.isBypassDriverCheck());
        driverBypassCheckBox.selectedProperty().addListener((obs, o, v) -> {
            LauncherSettings cur = LauncherConfig.loadSettings();
            cur.setBypassDriverCheck(v);
            LauncherConfig.saveSettings(cur);
            if (v) {
                PlatformInfo.Arch arch = PlatformInfo.minecraftArch();
                if (site.kpeclub.launcher.launch.FpsBoost.isMesaInstalled(arch)) {
                    updateMesaButtonLabel();
                    fpsHintLabel.setText("Driver bypass ON (Mesa3D ready): runs Minecraft 1.16.5 and 1.17+ on old Intel Q45 / GMA / HD GPUs.");
                } else {
                    autoDownloadMesaFromSettings();
                }
            } else {
                startDaemon(site.kpeclub.launcher.launch.FpsBoost::cleanupStagedMesaDlls, "kpe-mesa-clean");
                fpsHintLabel.setText("Driver bypass OFF: uses standard Windows OpenGL driver checks.");
            }
        });
        if (!s.isBypassDriverCheck()) {
            startDaemon(() -> {
                boolean modernPc = PlatformInfo.supportsAllMinecraftVersionsNatively();
                if (modernPc) {
                    Platform.runLater(() -> {
                        if (!LauncherConfig.loadSettings().isBypassDriverCheck()) {
                            if (driverBypassCheckBox != null) {
                                driverBypassCheckBox.setVisible(false);
                                driverBypassCheckBox.setManaged(false);
                            }
                            if (importMesaButton != null) {
                                importMesaButton.setVisible(false);
                                importMesaButton.setManaged(false);
                            }
                            if (performanceHeadingLabel != null) {
                                performanceHeadingLabel.setText("Performance");
                            }
                            if (fpsHintLabel != null) {
                                fpsHintLabel.setText("Tip: Boost FPS applies smoother Java settings and high process priority.");
                            }
                        }
                    });
                }
            }, "kpe-gpu-capability-check");
        }
        if (importMesaButton != null) {
            updateMesaButtonLabel();
            importMesaButton.setOnAction(e -> {
                PlatformInfo.Arch arch = PlatformInfo.minecraftArch();
                if (!site.kpeclub.launcher.launch.FpsBoost.isMesaInstalled(arch)) {
                    driverBypassCheckBox.setSelected(true);
                    autoDownloadMesaFromSettings();
                    return;
                }
                FileChooser fc = new FileChooser();
                fc.setTitle("Select Mesa3D opengl32.dll or Mesa3D .zip / .7z archive");
                fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                        "Mesa3D OpenGL DLL or Archive", "opengl32.dll", "*.dll", "*.zip", "*.7z"));
                java.io.File chosen = fc.showOpenDialog(playButton.getScene().getWindow());
                if (chosen == null) return;
                try {
                    int count = site.kpeclub.launcher.launch.FpsBoost.importMesaFile(
                            chosen.toPath(), arch);
                    driverBypassCheckBox.setSelected(true);
                    updateMesaButtonLabel();
                    fpsHintLabel.setText("Mesa3D OpenGL wrapper installed (" + count
                            + " DLLs). Minecraft 1.16.5 and 1.17+ can now run on old GPUs!");
                } catch (java.io.IOException ex) {
                    fpsHintLabel.setText("Could not load Mesa3D: " + ex.getMessage());
                }
            });
        }
        installFpsModsButton.setOnAction(e -> {
            String mc = versionComboBox.getSelectionModel().getSelectedItem();
            if (mc == null) {
                fpsHintLabel.setText("Choose a Minecraft version on the Play screen first.");
                return;
            }
            installFpsModsButton.setDisable(true);
            fpsHintLabel.setText("Downloading FPS mods for " + mc + "...");
            Task<java.util.List<String>> task = new Task<>() {
                @Override
                protected java.util.List<String> call() throws Exception {
                    return site.kpeclub.launcher.launch.FpsBoost.installFpsMods(mc);
                }
            };
            task.setOnSucceeded(ev -> {
                installFpsModsButton.setDisable(false);
                var done = task.getValue();
                if (!done.isEmpty()) {
                    modLoaderComboBox.getSelectionModel().select("Fabric");
                }
                fpsHintLabel.setText(done.isEmpty()
                        ? "No FPS mods are available for " + mc + " (they need Minecraft 1.16 or newer)."
                        : "Installed: " + String.join(", ", done)
                          + ". Switched Mod Loader to Fabric on the Play screen.");
            });
            task.setOnFailed(ev -> {
                installFpsModsButton.setDisable(false);
                fpsHintLabel.setText("Could not download (check your internet).");
            });
            startDaemon(task, "kpe-fps-mods");
        });
        lowGraphicsButton.setOnAction(e -> {
            try {
                site.kpeclub.launcher.launch.FpsBoost.applyLowGraphics();
                fpsHintLabel.setText("Done. Graphics are now set to Fast with a lower render distance. Start the game to see it.");
            } catch (java.io.IOException ex) {
                fpsHintLabel.setText("Could not change options: " + ex.getMessage());
            }
        });

        // --- Java ---
        javaPathField.setText(s.getJavaPath() == null ? "" : s.getJavaPath());
        javaPathField.setOnAction(e -> saveJavaSettings());
        javaPathField.focusedProperty().addListener((obs, o, f) -> { if (!f) saveJavaSettings(); });
        extraJvmField.setText(s.getExtraJvmArgs());
        extraJvmField.setOnAction(e -> saveJavaSettings());
        extraJvmField.focusedProperty().addListener((obs, o, f) -> { if (!f) saveJavaSettings(); });
        browseJavaButton.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Choose java.exe or javaw.exe");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Java", "java.exe", "javaw.exe"));
            java.io.File f = fc.showOpenDialog(playButton.getScene().getWindow());
            if (f != null) {
                javaPathField.setText(f.getAbsolutePath());
                saveJavaSettings();
            }
        });
        clearJavaButton.setOnAction(e -> {
            javaPathField.setText("");
            saveJavaSettings();
            refreshAutoDetectedJavaPrompt();
        });
        refreshAutoDetectedJavaPrompt();
    }

    private void refreshAutoDetectedJavaPrompt() {
        Task<String> detectTask = new Task<>() {
            @Override
            protected String call() {
                java.nio.file.Path best = site.kpeclub.launcher.download.JreManager.detectBestJavaOnSystem(
                        PlatformInfo.minecraftArch());
                if (best == null) return null;
                site.kpeclub.launcher.util.JavaProbe.Info info = site.kpeclub.launcher.util.JavaProbe.probe(best);
                if (info == null) return best.toString();
                return "Auto-detected Java " + info.majorVersion() + " (" + (info.is64Bit() ? "64-bit" : "32-bit")
                        + "): " + best;
            }
        };
        detectTask.setOnSucceeded(ev -> {
            String found = detectTask.getValue();
            if (found != null && !found.isBlank()) {
                javaPathField.setPromptText(found);
            } else {
                javaPathField.setPromptText("Automatic (Mojang's Java for your PC)");
            }
        });
        startDaemon(detectTask, "kpe-java-autodetect");
    }

    private void saveJavaSettings() {
        LauncherSettings cur = LauncherConfig.loadSettings();
        cur.setJavaPath(javaPathField.getText());
        cur.setExtraJvmArgs(extraJvmField.getText() == null ? "" : extraJvmField.getText());
        LauncherConfig.saveSettings(cur);
    }

    private static String formatRam(int mb) {
        return mb % 1024 == 0 ? (mb / 1024) + " GB" : String.format(java.util.Locale.ROOT, "%.1f GB", mb / 1024.0);
    }

    private void setupThemeComboBox() {
        themeComboBox.getItems().addAll("Dark", "Light", "System");
        LauncherSettings settings = LauncherConfig.loadSettings();
        String current = settings.getTheme();
        themeComboBox.getSelectionModel().select(
                themeComboBox.getItems().contains(current) ? current : "Dark");

        themeComboBox.getSelectionModel().selectedItemProperty().addListener((obs, old, val) -> {
            if (val == null) return;
            javafx.scene.Scene scene = themeComboBox.getScene();
            if (scene != null) {
                site.kpeclub.launcher.util.ThemeManager.reapply(scene, val);
            }
        });
    }

    private void setupBannerBrightnessSlider() {
        LauncherSettings settings = LauncherConfig.loadSettings();
        double initial = Math.max(0.0, Math.min(1.0, settings.getBannerBrightness()));
        bannerBrightnessSlider.setValue(initial);
        applyBannerBrightness(initial);

        javafx.animation.PauseTransition brightnessSaveDebounce =
                new javafx.animation.PauseTransition(javafx.util.Duration.millis(250));
        brightnessSaveDebounce.setOnFinished(ev -> {
            double brightness = Math.max(0.0, Math.min(1.0, bannerBrightnessSlider.getValue()));
            LauncherSettings current = LauncherConfig.loadSettings();
            current.setBannerBrightness(brightness);
            LauncherConfig.saveSettings(current);
        });
        bannerBrightnessSlider.valueProperty().addListener((obs, old, val) -> {
            double brightness = Math.max(0.0, Math.min(1.0, val.doubleValue()));
            applyBannerBrightness(brightness);
            brightnessSaveDebounce.playFromStart();
        });
    }

    /**
     * Adjusts the dark overlay's opacity on top of both the Play screen hero banner and the
     * Settings live preview (0.0 = 88% darkened, 0.65 = 31% darkened default, 1.0 = 0% overlay / full image brightness).
     */
    private void applyBannerBrightness(double brightness) {
        double clamped = Math.max(0.0, Math.min(1.0, brightness));
        double overlayOpacity = (1.0 - clamped) * 0.88;
        if (heroBannerOverlay != null) {
            heroBannerOverlay.setOpacity(overlayOpacity);
        }
        if (wallpaperPreviewOverlay != null) {
            wallpaperPreviewOverlay.setOpacity(overlayOpacity);
        }
        if (bannerBrightnessValueLabel != null) {
            bannerBrightnessValueLabel.setText(Math.round(clamped * 100) + "%");
        }
    }

    // ---------------- Uninstall data preference ----------------

    /** The installer (KPEClubLauncher.iss) reads this same setting from settings.json
     *  before showing its own Keep/Delete prompt on uninstall — if the player already
     *  chose here, the uninstaller skips asking and just does what was chosen. */
    private void setupLauncherUpdater() {
        if (checkUpdateButton != null) {
            checkUpdateButton.setOnAction(e -> handleCheckForUpdates(false));
        }
        if (applyLocalUpdateButton != null) {
            applyLocalUpdateButton.setOnAction(e -> {
                FileChooser fc = new FileChooser();
                fc.setTitle("Select KPE Launcher Setup .exe to Update");
                fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                        "KPE Launcher Installer (*.exe)", "KPE-Launcher-Setup-*.exe", "KPE-Club-Launcher-Setup-*.exe", "*.exe"));
                java.io.File chosen = fc.showOpenDialog(playButton.getScene().getWindow());
                if (chosen == null) return;
                try {
                    updateStatusLabel.setText("Starting installer to update KPE Launcher...");
                    site.kpeclub.launcher.download.LauncherUpdater.runInstallerAndExit(chosen.toPath(), false);
                } catch (Exception ex) {
                    updateStatusLabel.setText("Could not launch installer: " + ex.getMessage());
                }
            });
        }
        handleCheckForUpdates(true);
    }

    /** Restores checkUpdateButton to its normal "Check for Updates" behaviour. */
    private void resetCheckUpdateButton() {
        if (checkUpdateButton == null) return;
        checkUpdateButton.setDisable(false);
        checkUpdateButton.setText("Check for Updates");
        checkUpdateButton.setOnAction(ev -> handleCheckForUpdates(false));
    }

    private void handleCheckForUpdates(boolean silentStartupCheck) {
        if (checkUpdateButton != null) {
            if (!silentStartupCheck) checkUpdateButton.setDisable(true);
            if (!silentStartupCheck) updateStatusLabel.setText("Checking for updates...");
        }
        Task<site.kpeclub.launcher.download.LauncherUpdater.UpdateInfo> task = new Task<>() {
            @Override
            protected site.kpeclub.launcher.download.LauncherUpdater.UpdateInfo call() throws Exception {
                return site.kpeclub.launcher.download.LauncherUpdater.checkForUpdate();
            }
        };
        task.setOnSucceeded(e -> {
            var info = task.getValue();
            if (info == null) {
                resetCheckUpdateButton();
                if (!silentStartupCheck && updateStatusLabel != null) {
                    updateStatusLabel.setText("You are running the latest version (v"
                            + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION + ").");
                }
                return;
            }
            String msg = "Update available: v" + info.version()
                    + (info.notes().isBlank() ? "" : " — " + info.notes());
            if (updateStatusLabel != null) updateStatusLabel.setText(msg);
            consoleLabel.setText(msg + " (Go to Settings > Launcher Updates to install)");
            if (checkUpdateButton != null) {
                checkUpdateButton.setText("Download & Install v" + info.version());
                checkUpdateButton.setOnAction(ev -> downloadAndInstallLauncherUpdate(info));
            }
        });
        task.setOnFailed(e -> {
            resetCheckUpdateButton();
            if (!silentStartupCheck && updateStatusLabel != null) {
                updateStatusLabel.setText("You are on v"
                        + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION
                        + " (no online update manifest found; use 'Update from Setup .exe...' to install a newer build manually).");
            }
        });
        startDaemon(task, "kpe-update-check");
    }

    private void downloadAndInstallLauncherUpdate(site.kpeclub.launcher.download.LauncherUpdater.UpdateInfo info) {
        if (updateStatusLabel != null) {
            updateStatusLabel.setText("Downloading KPE Launcher v" + info.version() + "...");
        }
        Task<java.nio.file.Path> dlTask = new Task<>() {
            @Override
            protected java.nio.file.Path call() throws Exception {
                return site.kpeclub.launcher.download.LauncherUpdater.downloadUpdateInstaller(
                        info,
                        p -> Platform.runLater(() -> {
                            if (updateStatusLabel != null) {
                                updateStatusLabel.setText(String.format(java.util.Locale.ROOT,
                                        "Downloading update v%s: %.0f%% (%.1f / %.1f MB)",
                                        info.version(), p.percent(), p.downloadedMB(), p.totalMB()));
                            }
                        }),
                        this::isCancelled);
            }
        };
        Runnable restoreInstallButton = this::resetCheckUpdateButton;
        if (checkUpdateButton != null) {
            checkUpdateButton.setDisable(false);
            checkUpdateButton.setText("Cancel update");
            checkUpdateButton.setOnAction(ev -> {
                checkUpdateButton.setDisable(true);
                dlTask.cancel();
            });
        }
        dlTask.setOnCancelled(e -> {
            restoreInstallButton.run();
            if (updateStatusLabel != null) updateStatusLabel.setText("Update cancelled.");
        });
        dlTask.setOnSucceeded(e -> {
            try {
                site.kpeclub.launcher.download.LauncherUpdater.runInstallerAndExit(dlTask.getValue(), true);
            } catch (Exception ex) {
                restoreInstallButton.run();
                if (updateStatusLabel != null) {
                    updateStatusLabel.setText("Update blocked: " + ex.getMessage());
                }
            }
        });
        dlTask.setOnFailed(e -> {
            restoreInstallButton.run();
            Throwable ex = dlTask.getException();
            if (updateStatusLabel != null) {
                updateStatusLabel.setText("Update download failed: " + (ex != null ? ex.getMessage() : "unknown error"));
            }
        });
        startDaemon(dlTask, "kpe-update-download");
    }

    private void setupUninstallDataComboBox() {
        uninstallDataComboBox.getItems().addAll("Ask me when uninstalling", "Keep my settings", "Delete my settings");

        LauncherSettings settings = LauncherConfig.loadSettings();
        String saved = settings.getUninstallDataPreference();
        if ("Keep".equals(saved)) {
            uninstallDataComboBox.getSelectionModel().select("Keep my settings");
        } else if ("Delete".equals(saved)) {
            uninstallDataComboBox.getSelectionModel().select("Delete my settings");
        } else {
            uninstallDataComboBox.getSelectionModel().select("Ask me when uninstalling");
        }

        uninstallDataComboBox.getSelectionModel().selectedItemProperty().addListener((obs, old, val) -> {
            if (val == null) return;
            LauncherSettings current = LauncherConfig.loadSettings();
            if ("Keep my settings".equals(val)) {
                current.setUninstallDataPreference("Keep");
            } else if ("Delete my settings".equals(val)) {
                current.setUninstallDataPreference("Delete");
            } else {
                current.setUninstallDataPreference(null); // back to "ask every time"
            }
            LauncherConfig.saveSettings(current);
        });
    }

    private void updateWallpaperStatusLabel() {
        LauncherSettings settings = LauncherConfig.loadSettings();
        String customPath = settings.getCustomWallpaperPath();
        if (customPath != null && !customPath.isBlank() && java.nio.file.Files.isRegularFile(java.nio.file.Paths.get(customPath))) {
            String fileName = java.nio.file.Paths.get(customPath).getFileName().toString();
            // Strip internal timestamp prefix ("wallpaper-1700000000000-") when displaying to the user
            if (fileName.startsWith("wallpaper-")) {
                int secondDash = fileName.indexOf('-', "wallpaper-".length());
                if (secondDash > 0 && secondDash + 1 < fileName.length()) {
                    fileName = fileName.substring(secondDash + 1);
                }
            }
            wallpaperStatusLabel.setText("Custom wallpaper: " + fileName);
        } else {
            wallpaperStatusLabel.setText("Using default KPE Launcher background.");
        }
    }

    private void handleChangeWallpaper() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose Wallpaper Image");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "Image files (*.png, *.jpg, *.jpeg, *.gif, *.bmp)", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));

        javafx.stage.Stage stage = (javafx.stage.Stage) changeWallpaperButton.getScene().getWindow();
        java.io.File selected = chooser.showOpenDialog(stage);
        if (selected == null) return;

        try {
            java.nio.file.Path sourcePath = selected.toPath().toAbsolutePath().normalize();
            javafx.scene.image.Image decoded = decodeImageFromFile(sourcePath);
            if (decoded == null) {
                wallpaperStatusLabel.setText("Could not load image (unsupported or corrupted file). Use a standard PNG or JPG.");
                statusLabel.setText("Could not set wallpaper: unsupported or corrupted image format.");
                return;
            }

            java.nio.file.Files.createDirectories(LauncherConfig.WALLPAPER_DIR);
            String safeOrigName = selected.getName().replaceAll("[^a-zA-Z0-9._-]", "_");
            if (safeOrigName.isBlank()) safeOrigName = "image.png";
            java.nio.file.Path dest = LauncherConfig.WALLPAPER_DIR
                    .resolve("wallpaper-" + System.currentTimeMillis() + "-" + safeOrigName)
                    .toAbsolutePath().normalize();

            if (!sourcePath.equals(dest)) {
                java.nio.file.Files.copy(sourcePath, dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }

            // Clean up any older wallpaper copies after the new one is safely written
            if (java.nio.file.Files.exists(LauncherConfig.WALLPAPER_DIR)) {
                try (var stream = java.nio.file.Files.list(LauncherConfig.WALLPAPER_DIR)) {
                    stream.filter(p -> !p.toAbsolutePath().normalize().equals(dest))
                          .forEach(p -> {
                              try { java.nio.file.Files.deleteIfExists(p); } catch (java.io.IOException ignored) {}
                          });
                }
            }

            LauncherSettings settings = LauncherConfig.loadSettings();
            settings.setCustomWallpaperPath(dest.toString());
            LauncherConfig.saveSettings(settings);

            applyDecodedBannerImage(decoded);
            updateWallpaperStatusLabel();
            statusLabel.setText("Wallpaper updated: " + selected.getName());
            consoleLabel.setText("Applied custom wallpaper: " + selected.getName()
                    + " (" + (int) decoded.getWidth() + "x" + (int) decoded.getHeight() + ")");
        } catch (java.io.IOException e) {
            wallpaperStatusLabel.setText("Could not set wallpaper: " + e.getMessage());
            statusLabel.setText("Could not set wallpaper: " + e.getMessage());
        }
    }

    private void handleResetWallpaper() {
        LauncherSettings settings = LauncherConfig.loadSettings();
        settings.setCustomWallpaperPath(null);
        LauncherConfig.saveSettings(settings);

        if (heroBannerPane != null) {
            heroBannerPane.getChildren().removeIf(node -> node instanceof javafx.scene.image.ImageView);
        }
        if (wallpaperPreviewPane != null) {
            wallpaperPreviewPane.getChildren().removeIf(node -> node instanceof javafx.scene.image.ImageView);
        }

        try {
            if (java.nio.file.Files.exists(LauncherConfig.WALLPAPER_DIR)) {
                try (var stream = java.nio.file.Files.list(LauncherConfig.WALLPAPER_DIR)) {
                    stream.forEach(p -> {
                        try { java.nio.file.Files.deleteIfExists(p); } catch (java.io.IOException ignored) {}
                    });
                }
            }
        } catch (java.io.IOException ignored) {}

        loadHeroBannerImage();
        updateWallpaperStatusLabel();
        statusLabel.setText("Wallpaper reset to default.");
        consoleLabel.setText("Wallpaper reset to default KPE Launcher background.");
    }

    /** Reads current width/height fields, falling back to 1280x720 if invalid. */
    private int[] getResolution() {
        normalizeResolutionField(widthField, 1280, 320, 7680);
        normalizeResolutionField(heightField, 720, 240, 4320);
        saveResolutionSettings();
        int width = 1280;
        int height = 720;
        try {
            width = Integer.parseInt(widthField.getText().trim());
            height = Integer.parseInt(heightField.getText().trim());
        } catch (NumberFormatException ignored) {
        }
        width = Math.max(320, Math.min(7680, width));
        height = Math.max(240, Math.min(4320, height));
        return new int[]{width, height};
    }

    // ---------------- Versions ----------------

    /**
     * Restricts {@code versionComboBox} to the KPE Client version whitelist (e.g. 1.21.11, 1.16.5)
     * when {@code KPE Client} is selected, and restores all available Minecraft versions for any
     * other loader.
     */
    private void applyVersionWhitelistForLoader(String selectedLoader) {
        if (versionComboBox == null) return;
        boolean prevSuppress = suppressSelectionSave;
        suppressSelectionSave = true;
        try {
            String prevSelected = versionComboBox.getSelectionModel().getSelectedItem();
            if ("KPE Client".equals(selectedLoader)) {
                List<String> allowed = site.kpeclub.launcher.launch.FpsBoost.KPE_CLIENT_SUPPORTED_VERSIONS_ORDERED;
                if (!versionComboBox.getItems().equals(allowed)) {
                    versionComboBox.getItems().setAll(allowed);
                }
                if (prevSelected != null && allowed.contains(prevSelected)) {
                    versionComboBox.getSelectionModel().select(prevSelected);
                } else {
                    // Default to the newest whitelisted version so a previously selected (now hidden)
                    // version never lingers in the combo box as a stale value.
                    if (!allowed.isEmpty()) {
                        versionComboBox.getSelectionModel().selectFirst();
                    }
                }
                consoleLabel.setText("KPE Client supports Minecraft: " + String.join(", ", allowed));
            } else if (!allAvailableMcVersions.isEmpty()) {
                if (!versionComboBox.getItems().equals(allAvailableMcVersions)) {
                    versionComboBox.getItems().setAll(allAvailableMcVersions);
                    if (prevSelected != null && allAvailableMcVersions.contains(prevSelected)) {
                        versionComboBox.getSelectionModel().select(prevSelected);
                    } else {
                        versionComboBox.getSelectionModel().selectFirst();
                    }
                }
            }
        } finally {
            suppressSelectionSave = prevSuppress;
        }
    }

    private void loadVersions() {
        LauncherSettings savedSettings = LauncherConfig.loadSettings();
        final String targetSavedVersion = savedSettings.getLastSelectedVersion();
        final String targetSavedLoader = savedSettings.getLastSelectedModLoader();

        // Scan locally cached versions in background first so UI thread never blocks on disk I/O
        startDaemon(() -> {
            List<String> localScanned = scanLocallyCachedVersions();
            Platform.runLater(() -> {
                if (versionComboBox.getItems().isEmpty() && !localScanned.isEmpty()) {
                    suppressSelectionSave = true;
                    try {
                        allAvailableMcVersions.clear();
                        allAvailableMcVersions.addAll(localScanned);
                        applyVersionWhitelistForLoader(modLoaderComboBox.getSelectionModel().getSelectedItem());
                        if (versionComboBox.getSelectionModel().getSelectedItem() == null && !versionComboBox.getItems().isEmpty()) {
                            versionComboBox.getSelectionModel().selectFirst();
                        }
                        consoleLabel.setText(localScanned.size() + " locally installed version(s) found.");
                    } finally {
                        suppressSelectionSave = false;
                    }
                    restoreSelectedVersionAndLoader(targetSavedVersion, targetSavedLoader);
                }
            });
        }, "kpe-local-version-scan");

        Task<List<VersionEntry>> task = new Task<>() {
            @Override
            protected List<VersionEntry> call() throws Exception {
                return new VersionManifest().fetchVersionList();
            }
        };
        task.setOnSucceeded(e -> {
            List<VersionEntry> versions = task.getValue();
            LauncherSettings vs = LauncherConfig.loadSettings();
            String currentSelected = versionComboBox.getSelectionModel().getSelectedItem();
            String savedVersion = targetSavedVersion != null ? targetSavedVersion : vs.getLastSelectedVersion();
            String currentOrSavedVersion = (userChangedVersionSelection && currentSelected != null)
                    ? currentSelected
                    : (savedVersion != null ? savedVersion : currentSelected);
            String currentOrSavedLoader = vs.getLastSelectedModLoader() != null
                    ? vs.getLastSelectedModLoader() : targetSavedLoader;

            suppressSelectionSave = true;
            try {
                // Mojang's own order first (newest first); versions that exist only on this PC go last.
                List<String> ordered = new ArrayList<>();
                versions.stream()
                        .filter(v -> v.type().equals("release")
                                || (vs.isShowSnapshots() && v.type().equals("snapshot"))
                                || (vs.isShowOldVersions() && v.type().startsWith("old_")))
                        .map(VersionEntry::id)
                        .forEach(ordered::add);
                for (String local : new ArrayList<>(versionComboBox.getItems())) {
                    if (!ordered.contains(local)) ordered.add(local);
                }
                allAvailableMcVersions.clear();
                allAvailableMcVersions.addAll(ordered);
                applyVersionWhitelistForLoader(modLoaderComboBox.getSelectionModel().getSelectedItem());
                if (currentOrSavedVersion != null && versionComboBox.getItems().contains(currentOrSavedVersion)) {
                    versionComboBox.getSelectionModel().select(currentOrSavedVersion);
                } else if (currentSelected != null && versionComboBox.getItems().contains(currentSelected)) {
                    versionComboBox.getSelectionModel().select(currentSelected);
                }
                if (versionComboBox.getSelectionModel().getSelectedItem() == null
                        && !versionComboBox.getItems().isEmpty()) {
                    versionComboBox.getSelectionModel().selectFirst();
                }
            } finally {
                suppressSelectionSave = false;
            }
            restoreSelectedVersionAndLoader(currentOrSavedVersion, currentOrSavedLoader); // in case the saved version was only in the online list
            if (!"Vanilla".equals(modLoaderComboBox.getSelectionModel().getSelectedItem())) {
                loadFabricLoaderVersions();
            }
        });
        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            String reason = ex != null && ex.getMessage() != null ? " (" + ex.getClass().getSimpleName() + ": " + ex.getMessage() + ")" : "";
            if (versionComboBox.getItems().isEmpty()) {
                statusLabel.setText("No internet. Connect to the internet once to download Minecraft.");
            } else {
                statusLabel.setText("No internet. Showing only the versions already on this PC.");
            }
            if (!reason.isEmpty()) {
                consoleLabel.setText("Network check failed" + reason);
            }
        });
        Thread t = new Thread(task, "kpe-version-manifest");
        t.setDaemon(true);
        t.start();
    }

    /** Newest first by NUMBERS, so 1.21.1 comes before 1.8.9 (plain text order gets this wrong). */
    static int compareVersionIdsDesc(String a, String b) {
        return -compareVersionIds(a, b);
    }

    static int compareVersionIds(String a, String b) {
        String[] pa = a.split("[.\\-]"), pb = b.split("[.\\-]");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            boolean missX = i >= pa.length, missY = i >= pb.length;
            String x = missX ? "" : pa[i], y = missY ? "" : pb[i];
            boolean nx = x.matches("\\d+"), ny = y.matches("\\d+");
            int c;
            if (missX || missY) {
                // Shorter id vs longer id: 1.20.1 is newer than 1.20, but 1.20 is newer than 1.20-pre1.
                boolean extraIsNumber = missX ? ny : nx;
                c = extraIsNumber ? (missX ? -1 : 1) : (missX ? 1 : -1);
            } else if (nx && ny) c = Long.compare(Long.parseLong(x), Long.parseLong(y));
            else if (nx != ny) c = nx ? 1 : -1;       // 1.20 is newer than 1.20-pre1
            else c = x.compareTo(y);
            if (c != 0) return c;
        }
        return 0;
    }

    /**
     * Scans .minecraft/versions/ for already-installed versions (from this launcher OR the official one)
     * and rebuilds the O(1) in-memory installed lookup sets for Minecraft versions, Mod Loaders, and Loader Builds.
     */
    private List<String> scanLocallyCachedVersions() {
        List<String> cached = new ArrayList<>();
        java.util.Set<String> newMcSet = new java.util.HashSet<>();
        java.util.Map<String, java.util.Set<String>> newLoadersByMc = new java.util.HashMap<>();
        java.util.Map<String, java.util.Set<String>> newBuildsByLoaderMc = new java.util.HashMap<>();

        try {
            if (java.nio.file.Files.exists(LauncherConfig.VERSIONS_DIR)) {
                try (var stream = java.nio.file.Files.list(LauncherConfig.VERSIONS_DIR)) {
                    stream.filter(java.nio.file.Files::isDirectory)
                            .forEach(dir -> {
                                String id = dir.getFileName().toString();
                                java.nio.file.Path json = dir.resolve(id + ".json");
                                if (!isValidCachedVersionJson(json)) return;

                                var loaderType = detectLoaderType(id, json);
                                if (loaderType == site.kpeclub.launcher.model.InstalledVersion.LoaderType.VANILLA) {
                                    // Client jar on disk is enough (official-launcher installs have no .kpe-ok marker).
                                    if (java.nio.file.Files.exists(dir.resolve(id + ".jar"))) {
                                        if (!cached.contains(id)) cached.add(id);
                                        newMcSet.add(id);
                                        newLoadersByMc.computeIfAbsent(id, k -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add("Vanilla");
                                    }
                                } else {
                                    String mcVer = fabricMcVersion(id);
                                    if (mcVer != null && !mcVer.isBlank()) {
                                        if (!cached.contains(mcVer)) cached.add(mcVer);
                                        boolean baseJarPresent = java.nio.file.Files.isRegularFile(
                                                LauncherConfig.VERSIONS_DIR.resolve(mcVer).resolve(mcVer + ".jar"));
                                        String loaderLabel = loaderType.getLabel();
                                        if (baseJarPresent) {
                                            newMcSet.add(mcVer);
                                            newLoadersByMc.computeIfAbsent(mcVer, k -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(loaderLabel);
                                        }

                                        String cleanBuild = extractCleanLoaderBuildVersion(loaderLabel, mcVer, id);
                                        java.util.Set<String> buildSet = newBuildsByLoaderMc.computeIfAbsent(
                                                loaderLabel + "|" + mcVer, k -> java.util.concurrent.ConcurrentHashMap.newKeySet());
                                        buildSet.add(id);
                                        if (cleanBuild != null && !cleanBuild.isBlank()) {
                                            buildSet.add(cleanBuild);
                                        }
                                    }
                                }
                            });
                }
            }
            cached.sort(MainController::compareVersionIdsDesc);
        } catch (java.io.IOException ignored) {}

        installedMcVersionsSet.clear();
        installedMcVersionsSet.addAll(newMcSet);
        installedLoadersByMcMap.clear();
        installedLoadersByMcMap.putAll(newLoadersByMc);
        installedBuildsByLoaderAndMcMap.clear();
        installedBuildsByLoaderAndMcMap.putAll(newBuildsByLoaderMc);

        Platform.runLater(this::refreshComboBoxInstalledStyles);
        return cached;
    }

    private void refreshInstalledIndexAsync() {
        startDaemon(this::scanLocallyCachedVersions, "kpe-refresh-installed-idx");
    }

    // ---------------- Account Management (Top-Left Profile: Premium & Cracked) ----------------

    private void updateProfileHeaderUi() {
        if (accountLabel != null) accountLabel.setMnemonicParsing(false);
        if (launchAccountHintLabel != null) launchAccountHintLabel.setMnemonicParsing(false);
        if (floatingAccountButton != null) floatingAccountButton.setMnemonicParsing(false);

        if (session == null) {
            accountLabel.setText("Select Account");
            accountStatusLabel.setText("Click to switch");
            accountStatusLabel.setStyle("-fx-text-fill: -kpe-text-dim;");
            if (launchAccountHintLabel != null) {
                launchAccountHintLabel.setText("SELECT ACCOUNT FIRST");
            }
            if (floatingAccountButton != null) {
                floatingAccountButton.setGraphic(null);
                floatingAccountButton.setText("Select Account ▾");
            }
            renderProfileAvatar(null, false);
            return;
        }
        accountLabel.setText(session.username());
        if (isOnlineSession) {
            accountStatusLabel.setText("PREMIUM • MICROSOFT");
            accountStatusLabel.setStyle("-fx-text-fill: #10B981;");
            if (launchAccountHintLabel != null) {
                launchAccountHintLabel.setText("PREMIUM • " + session.username().toUpperCase(java.util.Locale.ROOT));
            }
        } else {
            accountStatusLabel.setText("CRACKED • OFFLINE");
            accountStatusLabel.setStyle("-fx-text-fill: #F59E0B;");
            if (launchAccountHintLabel != null) {
                launchAccountHintLabel.setText("CRACKED • " + session.username().toUpperCase(java.util.Locale.ROOT));
            }
        }
        if (floatingAccountButton != null) {
            javafx.scene.canvas.Canvas miniHead = createMiniHeadCanvas(session.username(), isOnlineSession, 20);
            javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(3.5);
            dot.setFill(javafx.scene.paint.Color.web(isOnlineSession ? "#10B981" : "#F59E0B"));
            dot.setStroke(javafx.scene.paint.Color.web("#0F172A"));
            dot.setStrokeWidth(1.2);
            javafx.scene.layout.StackPane.setAlignment(dot, javafx.geometry.Pos.BOTTOM_RIGHT);
            javafx.scene.layout.StackPane headBadge = new javafx.scene.layout.StackPane(miniHead, dot);
            floatingAccountButton.setGraphic(headBadge);
            floatingAccountButton.setGraphicTextGap(8);
            floatingAccountButton.setText(session.username() + " ▾");
        }
        renderProfileAvatar(session.username(), isOnlineSession);
    }

    /**
     * Draws the player's real 8x8 Minecraft skin face (8,8) + 3D hat overlay (40,8) onto the Canvas
     * if cached in %APPDATA%\.kpelauncher\skins\<username>.png; returns true if drawn from real skin.
     */
    private boolean drawRealSkinHeadIfCached(javafx.scene.canvas.Canvas canvas, String username, double size) {
        try {
            java.nio.file.Path skinFile = MicrosoftAuth.cachedSkinFile(username);
            if (skinFile == null || !java.nio.file.Files.isRegularFile(skinFile)) return false;
            javafx.scene.image.Image img = new javafx.scene.image.Image(skinFile.toUri().toString(), false);
            if (img.isError() || img.getWidth() < 64 || img.getHeight() < 32 || img.getPixelReader() == null) {
                return false;
            }
            var pr = img.getPixelReader();
            var g = canvas.getGraphicsContext2D();
            g.clearRect(0, 0, size, size);

            // 1. Base 8x8 head face at (8..15, 8..15)
            for (int py = 0; py < 8; py++) {
                double y0 = Math.floor(py * size / 8.0);
                double y1 = Math.floor((py + 1) * size / 8.0);
                for (int px = 0; px < 8; px++) {
                    double x0 = Math.floor(px * size / 8.0);
                    double x1 = Math.floor((px + 1) * size / 8.0);
                    g.setFill(pr.getColor(8 + px, 8 + py));
                    g.fillRect(x0, y0, Math.max(1, x1 - x0), Math.max(1, y1 - y0));
                }
            }

            // 2. 3D Hat / Hair overlay layer at (40..47, 8..15)
            for (int py = 0; py < 8; py++) {
                double y0 = Math.floor(py * size / 8.0);
                double y1 = Math.floor((py + 1) * size / 8.0);
                for (int px = 0; px < 8; px++) {
                    javafx.scene.paint.Color c = pr.getColor(40 + px, 8 + py);
                    if (c.getOpacity() > 0.05) {
                        double x0 = Math.floor(px * size / 8.0);
                        double x1 = Math.floor((px + 1) * size / 8.0);
                        g.setFill(c);
                        g.fillRect(x0, y0, Math.max(1, x1 - x0), Math.max(1, y1 - y0));
                    }
                }
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void renderProfileAvatar(String username, boolean premium) {
        if (avatarContainer == null) return;
        avatarContainer.getChildren().clear();
        javafx.scene.canvas.Canvas canvas = new javafx.scene.canvas.Canvas(38, 38);
        var g = canvas.getGraphicsContext2D();

        if (username == null || username.isBlank()) {
            g.setFill(javafx.scene.paint.Color.web("#334155"));
            g.fillRoundRect(0, 0, 38, 38, 10, 10);
            g.setFill(javafx.scene.paint.Color.WHITE);
            g.setFont(javafx.scene.text.Font.font("Segoe UI", javafx.scene.text.FontWeight.BOLD, 16));
            g.fillText("?", 14, 25);
            avatarContainer.getChildren().add(canvas);
            return;
        }

        javafx.scene.canvas.Canvas headCanvas = createMiniHeadCanvas(username, premium, 38);

        // Status indicator dot in bottom-right corner
        javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(5.5);
        dot.setFill(javafx.scene.paint.Color.web(premium ? "#10B981" : "#F59E0B"));
        dot.setStroke(javafx.scene.paint.Color.web("#0F172A"));
        dot.setStrokeWidth(1.8);
        javafx.scene.layout.StackPane.setAlignment(dot, javafx.geometry.Pos.BOTTOM_RIGHT);
        javafx.scene.layout.StackPane.setMargin(dot, new javafx.geometry.Insets(0, -1, -1, 0));

        avatarContainer.getChildren().addAll(headCanvas, dot);
    }

    private javafx.stage.Popup activeAccountPopup;

    /**
     * Helper that draws a compact 2D Minecraft skin head Canvas of any size (e.g., 28x28 for list rows, 38x38 for sidebar).
     * For Microsoft accounts, renders the player's actual Minecraft skin player_head (and downloads/caches it asynchronously if missing).
     */
    private javafx.scene.canvas.Canvas createMiniHeadCanvas(String username, boolean premium, double size) {
        javafx.scene.canvas.Canvas canvas = new javafx.scene.canvas.Canvas(size, size);
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(size, size);
        double s = size / 38.0;
        clip.setArcWidth(8 * s);
        clip.setArcHeight(8 * s);
        canvas.setClip(clip);

        if (premium && username != null && !username.isBlank()) {
            if (drawRealSkinHeadIfCached(canvas, username, size)) {
                return canvas;
            }
            // Fetch and cache the Microsoft player's real skin in the background, then redraw the canvas live
            String uuidHint = (session != null && isOnlineSession && username.equalsIgnoreCase(session.username()))
                    ? session.uuid() : MicrosoftAuth.peekSavedSessionUuid(username);
            startDaemon(() -> {
                if (MicrosoftAuth.ensureSkinCached(username, uuidHint)) {
                    Platform.runLater(() -> drawRealSkinHeadIfCached(canvas, username, size));
                }
            }, "kpe-skin-fetch-" + username);
        }

        var g = canvas.getGraphicsContext2D();
        int h = (username == null ? "steve" : username.toLowerCase(java.util.Locale.ROOT)).hashCode() & 0x7fffffff; // never negative
        String[] hairColors = {"#3B2314", "#1E1B18", "#5A3825", "#2C3E50", "#7F1D1D", "#4A2C11"};
        String[] eyeColors = {"#2563EB", "#10B981", "#7C3AED", "#0284C7", "#4F46E5", "#059669"};
        String hair = hairColors[h % hairColors.length];
        String eyes = premium ? "#10B981" : eyeColors[(h / 7) % eyeColors.length];

        g.setFill(javafx.scene.paint.Color.web("#D9A074"));
        g.fillRoundRect(0, 0, size, size, 8 * s, 8 * s);
        g.setFill(javafx.scene.paint.Color.web(hair));
        g.fillRect(0, 0, size, 11 * s);
        g.fillRect(0, 11 * s, 5 * s, 8 * s);
        g.fillRect(33 * s, 11 * s, 5 * s, 8 * s);
        g.fillRect(9 * s, 11 * s, 6 * s, 3 * s);
        g.setFill(javafx.scene.paint.Color.WHITE);
        g.fillRect(5 * s, 19 * s, 9 * s, 5 * s);
        g.fillRect(24 * s, 19 * s, 9 * s, 5 * s);
        g.setFill(javafx.scene.paint.Color.web(eyes));
        g.fillRect(9 * s, 19 * s, 5 * s, 5 * s);
        g.fillRect(24 * s, 19 * s, 5 * s, 5 * s);
        g.setFill(javafx.scene.paint.Color.web("#B57C52"));
        g.fillRect(15 * s, 24 * s, 8 * s, 4 * s);
        g.setFill(javafx.scene.paint.Color.web("#6E4228"));
        g.fillRect(14 * s, 30 * s, 10 * s, 3 * s);
        return canvas;
    }

    /**
     * Opens a PojavLauncher / MojoLauncher-style dropdown popover anchored directly below the
     * top-left Profile button:
     *  - Unified list of saved accounts (Microsoft & Local/Cracked) with 1-click switch and '✕' delete button
     *  - Instant inline Local Account (Cracked) username input + '+ Microsoft Account' button
     */
    private void showAccountSwitcherDialog() {
        if (activeHeaderStylePopup != null && activeHeaderStylePopup.isShowing()) activeHeaderStylePopup.hide();
        if (activeAccountPopup != null && activeAccountPopup.isShowing()) {
            activeAccountPopup.hide();
            return;
        }
        if (accountBlock == null || accountBlock.getScene() == null || accountBlock.getScene().getWindow() == null) {
            return;
        }

        javafx.stage.Popup popup = new javafx.stage.Popup();
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
        activeAccountPopup = popup;

        LauncherSettings settings = LauncherConfig.loadSettings();
        java.util.List<MicrosoftAuth.SavedPremiumAccount> savedPremiumAccounts = new java.util.ArrayList<>(MicrosoftAuth.listSavedAccounts());
        if (isOnlineSession && session != null && session.username() != null
                && savedPremiumAccounts.stream().noneMatch(a -> a.username().equalsIgnoreCase(session.username()))) {
            savedPremiumAccounts.add(0, new MicrosoftAuth.SavedPremiumAccount(session.username(), session.uuid()));
        }

        javafx.scene.layout.VBox card = new javafx.scene.layout.VBox(10);
        card.setPrefWidth(320);
        card.setStyle(
                "-fx-background-color: #151922; "
                + "-fx-background-radius: 14; "
                + "-fx-border-color: #2B3548; "
                + "-fx-border-width: 1.2; "
                + "-fx-border-radius: 14; "
                + "-fx-padding: 12; "
                + "-fx-effect: dropshadow(one-pass-box, rgba(0,0,0,0.65), 22, 0.25, 0, 6);"
        );

        // --- Section 1: Saved Accounts List (Pojav / Mojo style: Multi-Premium + Multi-Local) ---
        Label listHeader = new Label("ACCOUNTS (" + savedPremiumAccounts.size() + " PREMIUM)");
        listHeader.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 0 2 2 2;");

        javafx.scene.layout.VBox accountsList = new javafx.scene.layout.VBox(5);

        // 1A. All Saved Microsoft (Premium) Account rows
        for (MicrosoftAuth.SavedPremiumAccount premAcc : savedPremiumAccounts) {
            String premName = premAcc.username();
            boolean isCurrentPrem = isOnlineSession && session != null && premName.equalsIgnoreCase(session.username());
            accountsList.getChildren().add(buildAccountPopupRow(
                    premName,
                    "Microsoft • Premium",
                    true,
                    isCurrentPrem,
                    () -> {
                        popup.hide();
                        switchToSavedPremiumAccount(premName);
                    },
                    () -> {
                        handleRemovePremiumAccount(premName);
                        popup.hide();
                        Platform.runLater(this::showAccountSwitcherDialog);
                    }
            ));
        }

        // 1B. Saved Local (Cracked) Account rows
        java.util.List<String> crackedList = new java.util.ArrayList<>(settings.getSavedCrackedUsernames());
        if (settings.getLastTestModeUsername() != null
                && !settings.getLastTestModeUsername().isBlank()
                && crackedList.stream().noneMatch(u -> u.equalsIgnoreCase(settings.getLastTestModeUsername()))) {
            crackedList.add(0, settings.getLastTestModeUsername());
        }

        for (String localName : crackedList) {
            boolean isCurrentLocal = !isOnlineSession && session != null && localName.equalsIgnoreCase(session.username());
            accountsList.getChildren().add(buildAccountPopupRow(
                    localName,
                    "Local • Cracked",
                    false,
                    isCurrentLocal,
                    () -> {
                        activateTestModeSession(localName, true);
                        popup.hide();
                    },
                    () -> {
                        LauncherSettings cur = LauncherConfig.loadSettings();
                        cur.removeSavedCrackedUsername(localName);
                        if (localName.equalsIgnoreCase(cur.getLastTestModeUsername())) {
                            java.util.List<String> rem = cur.getSavedCrackedUsernames();
                            cur.setLastTestModeUsername(rem.isEmpty() ? null : rem.get(0));
                        }
                        LauncherConfig.saveSettings(cur);
                        if (isCurrentLocal) {
                            java.util.List<String> rem = cur.getSavedCrackedUsernames();
                            if (!rem.isEmpty()) {
                                activateTestModeSession(rem.get(0), false);
                            } else if (MicrosoftAuth.peekSavedSessionUsername() != null) {
                                switchToSavedPremiumAccount(MicrosoftAuth.peekSavedSessionUsername());
                            } else {
                                session = null;
                                isOnlineSession = false;
                                updateProfileHeaderUi();
                            }
                        }
                        popup.hide();
                        Platform.runLater(this::showAccountSwitcherDialog);
                    }
            ));
        }

        if (accountsList.getChildren().isEmpty()) {
            Label emptyHint = new Label("No accounts saved yet — add one below.");
            emptyHint.setStyle("-fx-text-fill: #64748B; -fx-font-size: 11px; -fx-padding: 4 2 4 2;");
            accountsList.getChildren().add(emptyHint);
        }

        javafx.scene.Node accountsContainer = accountsList;
        if (accountsList.getChildren().size() > 5) {
            ScrollPane sp = new ScrollPane(accountsList);
            sp.setFitToWidth(true);
            sp.setPrefViewportHeight(220);
            sp.setMaxHeight(230);
            sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            sp.setStyle("-fx-background: transparent; -fx-background-color: transparent; -fx-padding: 0;");
            accountsContainer = sp;
        }

        Separator sep = new Separator();
        sep.setStyle("-fx-opacity: 0.25;");

        // --- Section 2: Pojav / Mojo Quick Add Account (Local Cracked & Multi-Microsoft) ---
        Label addHeader = new Label("ADD ACCOUNT");
        addHeader.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 2 0 2;");

        TextField localInput = new TextField();
        localInput.setPromptText("Local / Cracked username...");
        localInput.setPrefHeight(34);
        localInput.setStyle(
                "-fx-background-color: #1E2532; "
                + "-fx-text-fill: #F8FAFC; "
                + "-fx-prompt-text-fill: #64748B; "
                + "-fx-background-radius: 8; "
                + "-fx-border-color: #334155; "
                + "-fx-border-radius: 8; "
                + "-fx-padding: 6 10 6 10;"
        );
        javafx.scene.layout.HBox.setHgrow(localInput, javafx.scene.layout.Priority.ALWAYS);

        Button loginLocalBtn = new Button("+ Local");
        loginLocalBtn.getStyleClass().add("btn-play-small");
        loginLocalBtn.setPrefHeight(34);
        loginLocalBtn.setMinWidth(72);

        Label errLabel = new Label();
        errLabel.setStyle("-fx-text-fill: #EF4444; -fx-font-size: 11px;");
        errLabel.setVisible(false);
        errLabel.setManaged(false);

        Runnable submitLocal = () -> {
            String typed = localInput.getText() == null ? "" : localInput.getText().trim();
            if (!site.kpeclub.launcher.util.Safe.isValidUsername(typed)) {
                errLabel.setText("Use 3-16 letters, numbers, or _ (no spaces).");
                errLabel.setVisible(true);
                errLabel.setManaged(true);
                return;
            }
            activateTestModeSession(typed, true);
            popup.hide();
        };
        loginLocalBtn.setOnAction(ev -> submitLocal.run());
        localInput.setOnAction(ev -> submitLocal.run());

        javafx.scene.layout.HBox localRow = new javafx.scene.layout.HBox(6, localInput, loginLocalBtn);
        localRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Button addMsBtn = new Button(!savedPremiumAccounts.isEmpty()
                ? "+ Add Microsoft Account (Premium)"
                : "Login with Microsoft (Premium)");
        addMsBtn.setMnemonicParsing(false);
        addMsBtn.setGraphic(createNavIconCanvas("microsoft"));
        addMsBtn.setGraphicTextGap(8);
        addMsBtn.setMaxWidth(Double.MAX_VALUE);
        addMsBtn.setPrefHeight(34);
        addMsBtn.setStyle(
                "-fx-background-color: rgba(16,185,129,0.14); "
                + "-fx-border-color: #10B981; "
                + "-fx-border-radius: 8; "
                + "-fx-background-radius: 8; "
                + "-fx-text-fill: #34D399; "
                + "-fx-font-size: 12px; "
                + "-fx-font-weight: bold; "
                + "-fx-cursor: hand;"
        );
        addMsBtn.setOnAction(ev -> {
            popup.hide();
            handleLogin();
        });

        card.getChildren().addAll(listHeader, accountsContainer, sep, addHeader, localRow, errLabel, addMsBtn);
        popup.getContent().add(card);

        javafx.scene.Node anchorNode = (sidebarPane != null && !sidebarPane.isVisible() && floatingAccountButton != null && floatingAccountButton.isVisible())
                ? floatingAccountButton
                : accountBlock;
        javafx.geometry.Bounds b = anchorNode.localToScreen(anchorNode.getBoundsInLocal());
        double x = b != null ? b.getMinX() : 20;
        double y = b != null ? b.getMaxY() + 6 : 80;
        popup.show(accountBlock.getScene().getWindow(), x, y);
        Platform.runLater(localInput::requestFocus);
    }

    private javafx.scene.layout.HBox buildAccountPopupRow(
            String username,
            String subtitleText,
            boolean premium,
            boolean isActive,
            Runnable onSelect,
            Runnable onRemove) {
        javafx.scene.canvas.Canvas head = createMiniHeadCanvas(username, premium, 28);

        Label nameLbl = new Label(username);
        nameLbl.setMnemonicParsing(false);
        nameLbl.setStyle("-fx-text-fill: #F8FAFC; -fx-font-size: 13px; -fx-font-weight: bold;");

        Label subLbl = new Label(subtitleText);
        subLbl.setStyle("-fx-text-fill: " + (premium ? "#10B981" : "#F59E0B") + "; -fx-font-size: 10px; -fx-font-weight: bold;");

        javafx.scene.layout.VBox textBox = new javafx.scene.layout.VBox(1, nameLbl, subLbl);
        javafx.scene.layout.HBox.setHgrow(textBox, javafx.scene.layout.Priority.ALWAYS);

        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(10, head, textBox);
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        if (isActive) {
            Label activeBadge = new Label("ACTIVE");
            activeBadge.setStyle(
                    "-fx-background-color: rgba(20,184,166,0.2); "
                    + "-fx-text-fill: #2DD4BF; "
                    + "-fx-font-size: 9px; "
                    + "-fx-font-weight: bold; "
                    + "-fx-padding: 2 6 2 6; "
                    + "-fx-background-radius: 5;"
            );
            row.getChildren().add(activeBadge);
        }

        Button delBtn = new Button("✕");
        delBtn.setStyle(
                "-fx-background-color: transparent; "
                + "-fx-text-fill: #64748B; "
                + "-fx-font-size: 11px; "
                + "-fx-padding: 2 6 2 6; "
                + "-fx-background-radius: 6; "
                + "-fx-cursor: hand;"
        );
        delBtn.setOnMouseEntered(e -> delBtn.setStyle(
                "-fx-background-color: rgba(239,68,68,0.18); -fx-text-fill: #EF4444; -fx-font-size: 11px; -fx-padding: 2 6 2 6; -fx-background-radius: 6; -fx-cursor: hand;"));
        delBtn.setOnMouseExited(e -> delBtn.setStyle(
                "-fx-background-color: transparent; -fx-text-fill: #64748B; -fx-font-size: 11px; -fx-padding: 2 6 2 6; -fx-background-radius: 6; -fx-cursor: hand;"));
        delBtn.setOnAction(ev -> {
            ev.consume();
            onRemove.run();
        });
        row.getChildren().add(delBtn);

        String baseRowStyle = isActive
                ? "-fx-background-color: #1E293B; -fx-border-color: #14B8A6; -fx-border-width: 1; -fx-background-radius: 9; -fx-border-radius: 9; -fx-padding: 7 9 7 9; -fx-cursor: hand;"
                : "-fx-background-color: #1A202C; -fx-border-color: transparent; -fx-border-width: 1; -fx-background-radius: 9; -fx-border-radius: 9; -fx-padding: 7 9 7 9; -fx-cursor: hand;";
        String hoverRowStyle = "-fx-background-color: #242F42; -fx-border-color: #3B82F6; -fx-border-width: 1; -fx-background-radius: 9; -fx-border-radius: 9; -fx-padding: 7 9 7 9; -fx-cursor: hand;";

        row.setStyle(baseRowStyle);
        row.setOnMouseEntered(e -> row.setStyle(hoverRowStyle));
        row.setOnMouseExited(e -> row.setStyle(baseRowStyle));
        row.setOnMouseClicked(e -> {
            if (e.getTarget() != delBtn) {
                onSelect.run();
            }
        });
        return row;
    }

    private void switchToSavedPremiumAccount(String targetUsername) {
        statusLabel.setText("Switching to Microsoft account" + (targetUsername != null ? " " + targetUsername : "") + "...");
        startDaemon(() -> {
            MinecraftSession savedMs = new MicrosoftAuth().restoreSavedSession(targetUsername);
            Platform.runLater(() -> {
                if (savedMs != null) {
                    session = savedMs;
                    isOnlineSession = true;
                    LauncherSettings s = LauncherConfig.loadSettings();
                    s.setAccountMode("PREMIUM");
                    s.setLastPremiumUsername(savedMs.username());
                    LauncherConfig.saveSettings(s);
                    playButton.setDisable(false);
                    updateProfileHeaderUi();
                    statusLabel.setText("Switched to Premium account: " + savedMs.username());
                    consoleLabel.setText("Active account: " + savedMs.username() + " (Premium)");
                } else {
                    handleLogin();
                }
            });
        }, "kpe-ms-switch");
    }

    private void handleRemovePremiumAccount(String usernameToRemove) {
        boolean wasActive = isOnlineSession && session != null
                && usernameToRemove != null && usernameToRemove.equalsIgnoreCase(session.username());
        MicrosoftAuth.removeSavedSession(usernameToRemove);

        java.util.List<MicrosoftAuth.SavedPremiumAccount> remainingPrem = MicrosoftAuth.listSavedAccounts();
        LauncherSettings s = LauncherConfig.loadSettings();
        if (usernameToRemove != null && usernameToRemove.equalsIgnoreCase(s.getLastPremiumUsername())) {
            s.setLastPremiumUsername(remainingPrem.isEmpty() ? null : remainingPrem.get(0).username());
        }

        if (!wasActive) {
            LauncherConfig.saveSettings(s);
            statusLabel.setText("Removed Microsoft account: " + usernameToRemove);
            return;
        }

        if (!remainingPrem.isEmpty()) {
            String nextPrem = remainingPrem.get(0).username();
            s.setAccountMode("PREMIUM");
            s.setLastPremiumUsername(nextPrem);
            LauncherConfig.saveSettings(s);
            switchToSavedPremiumAccount(nextPrem);
            return;
        }

        session = null;
        isOnlineSession = false;
        s.setAccountMode("CRACKED");
        LauncherConfig.saveSettings(s);

        String savedOffline = s.getLastTestModeUsername();
        if (savedOffline != null && !savedOffline.isBlank()) {
            activateTestModeSession(savedOffline, false);
            statusLabel.setText("Removed " + usernameToRemove + ". Switched to Cracked account: " + savedOffline);
        } else {
            playButton.setDisable(false);
            updateProfileHeaderUi();
            statusLabel.setText("Removed " + usernameToRemove + ". Click Profile (top-left) to choose an account.");
            consoleLabel.setText("Removed saved Microsoft session for " + usernameToRemove + ".");
        }
    }

    private void handleLogin() {
        statusLabel.setText("Opening your browser to sign in with Microsoft...");
        consoleLabel.setText("Waiting for Microsoft sign-in in browser (choose any Microsoft account)...");

        Task<MinecraftSession> task = new Task<>() {
            @Override
            protected MinecraftSession call() throws Exception {
                return new MicrosoftAuth().login();
            }
        };
        task.setOnSucceeded(e -> {
            session = task.getValue();
            isOnlineSession = true;
            playButton.setDisable(false);
            updateProfileHeaderUi();
            statusLabel.setText("Signed in as " + session.username() + " (Premium)");
            consoleLabel.setText("Added & activated Microsoft account: " + session.username() + " (Premium)");

            LauncherSettings settings = LauncherConfig.loadSettings();
            settings.setAccountMode("PREMIUM");
            settings.setLastPremiumUsername(session.username());
            LauncherConfig.saveSettings(settings);
        });
        task.setOnFailed(e -> {
            String msg = task.getException() != null ? task.getException().getMessage() : "Unknown error";
            statusLabel.setText("Login failed: " + msg);
            updateProfileHeaderUi();
        });
        startDaemon(task, "kpe-ms-login");
    }

    // ---------------- Startup Account Restoration & Cracked Mode ----------------

    private void autoActivateTestModeIfSaved() {
        LauncherSettings settings = LauncherConfig.loadSettings();
        String mode = settings.getAccountMode();
        String lastUsername = settings.getLastTestModeUsername();
        String lastPrem = settings.getLastPremiumUsername();

        if (!"PREMIUM".equalsIgnoreCase(mode)) {
            if (lastUsername != null && site.kpeclub.launcher.util.Safe.isValidUsername(lastUsername.trim())) {
                activateTestModeSession(lastUsername.trim(), false);
            } else {
                updateProfileHeaderUi();
            }
            // Warm up saved Microsoft accounts vault in background so Account Switcher opens instantly
            startDaemon(MicrosoftAuth::listSavedAccounts, "kpe-ms-vault-warmup");
            return;
        }

        // Account mode is PREMIUM: never silently activate a Cracked session while restoring the Microsoft session.
        session = null;
        isOnlineSession = false;
        playButton.setDisable(true);
        updateProfileHeaderUi();
        statusLabel.setText("Restoring Microsoft (Premium) session...");

        startDaemon(() -> {
            MinecraftSession savedMs = new MicrosoftAuth().restoreSavedSession(lastPrem);
            Platform.runLater(() -> {
                if (!"PREMIUM".equalsIgnoreCase(LauncherConfig.loadSettings().getAccountMode())) {
                    return; // User manually switched to Cracked while background restore was running
                }
                if (savedMs != null) {
                    session = savedMs;
                    isOnlineSession = true;
                    playButton.setDisable(false);
                    updateProfileHeaderUi();
                    statusLabel.setText("Ready! Signed in as " + savedMs.username() + " (Premium).");
                    consoleLabel.setText("Restored Microsoft session for " + savedMs.username());
                } else {
                    playButton.setDisable(false);
                    updateProfileHeaderUi();
                    statusLabel.setText("Microsoft session expired — click Profile (top-left) to sign in.");
                    consoleLabel.setText("Microsoft session requires re-authentication.");
                }
            });
        }, "kpe-ms-session-restore");
    }

    /** Background work must never keep the program alive after the window is closed. */
    private static void startDaemon(Runnable work, String name) {
        Thread t = new Thread(work, name);
        t.setDaemon(true);
        t.start();
    }

    private void onUsernameTextChanged(String newText) {
        if (newText != null && site.kpeclub.launcher.util.Safe.isValidUsername(newText.trim())) {
            activateTestModeSession(newText.trim(), false);
        }
    }

    private void commitUsernameField() {
        String text = usernameField.getText();
        if (text != null && site.kpeclub.launcher.util.Safe.isValidUsername(text.trim())) {
            activateTestModeSession(text.trim(), true);
        }
    }

    private void activateTestModeSession(String username, boolean persist) {
        if (!site.kpeclub.launcher.util.Safe.isValidUsername(username)) {
            statusLabel.setText("Your name must be 3 to 16 letters, numbers or _ (no spaces).");
            return;
        }
        String offlineUuid = java.util.UUID.nameUUIDFromBytes(
                ("OfflinePlayer:" + username).getBytes(java.nio.charset.StandardCharsets.UTF_8)
        ).toString();

        session = new MinecraftSession(username, offlineUuid, "TEST_MODE_NO_TOKEN");
        isOnlineSession = false;
        usernameField.setText(username);
        playButton.setDisable(false);
        updateProfileHeaderUi();
        statusLabel.setText("Ready! Playing as " + username + " (Cracked). Press PLAY.");
        consoleLabel.setText("Active account: " + username + " (Cracked)");

        if (persist) {
            LauncherSettings settings = LauncherConfig.loadSettings();
            settings.setLastTestModeUsername(username);
            settings.setAccountMode("CRACKED");
            settings.addSavedCrackedUsername(username);
            LauncherConfig.saveSettings(settings);
        }
    }

    private void handlePlay() {
        if (session == null) {
            statusLabel.setText("Select a Premium or Cracked account first.");
            showAccountSwitcherDialog();
            return;
        }
        String baseVersionId = versionComboBox.getSelectionModel().getSelectedItem();
        if (baseVersionId == null) {
            statusLabel.setText("Choose a Minecraft version first.");
            return;
        }

        if (runningGameProcess != null && runningGameProcess.isAlive()) {
            if (!confirmLaunchWhileRunning()) {
                statusLabel.setText("Launch cancelled — another instance is already running.");
                return;
            }
        }

        final String modLoader = modLoaderComboBox.getSelectionModel().getSelectedItem() == null
                ? "Vanilla" : modLoaderComboBox.getSelectionModel().getSelectedItem();
        final boolean useKpeClient = "KPE Client".equals(modLoader);
        if (useKpeClient && !site.kpeclub.launcher.launch.FpsBoost.isKpeClientSupportedVersion(baseVersionId)) {
            String supported = String.join(", ", site.kpeclub.launcher.launch.FpsBoost.KPE_CLIENT_SUPPORTED_VERSIONS_ORDERED);
            statusLabel.setText("KPE Client only supports Minecraft " + supported + ".");
            consoleLabel.setText("Switch to a supported version (" + supported + ") or pick another mod loader.");
            return;
        }
        final boolean useFabric = "Fabric".equals(modLoader) || useKpeClient;
        final boolean useQuilt = "Quilt".equals(modLoader);
        final boolean useForge = "Forge".equals(modLoader);
        final boolean useNeoForge = "NeoForge".equals(modLoader);
        final boolean useOptiFine = "OptiFine".equals(modLoader);

        final java.nio.file.Path chosenOptiFineJar = null;

        String initialLabel = baseVersionId + (!"Vanilla".equals(modLoader) ? " (" + modLoader + ")" : "");
        openPojavTaskDrawer("PREPARING", "Preparing " + initialLabel + "...");
        statusLabel.setText("Preparing " + initialLabel + "...");

        final int[] resolution = getResolution();
        final String selectedFabricLoaderVersion = useKpeClient
                ? preferredFabricLoaderVersion
                : (!"Vanilla".equals(modLoader) ? selectedFabricLoaderVersion() : null);
        final java.nio.file.Path modpackGameDir = activeModpackInstanceDir;

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                // Resolve the ACTUAL version id we'll download/launch. For vanilla this is
                // just baseVersionId. For Fabric it's something like
                // "fabric-loader-0.16.9-1.21.1", decided by the specific loader version the
                // person picked in the Fabric loader-version dropdown (or the newest available /
                // locally cached build if none was explicitly chosen).
                final String[] resolvedVersionIdHolder = { baseVersionId };
                JsonObject resolvedVersionJson = null;

                if (useFabric) {
                    FabricInstaller fabric = new FabricInstaller();
                    String loaderVersion = selectedFabricLoaderVersion;
                    if (loaderVersion == null && useKpeClient) {
                        String cachedFabricId = findCachedFabricVersion(baseVersionId);
                        if (cachedFabricId != null) {
                            resolvedVersionIdHolder[0] = cachedFabricId;
                        }
                    }
                    if (loaderVersion == null && resolvedVersionIdHolder[0].equals(baseVersionId)) {
                        try {
                            var loaderVersions = fabric.fetchLoaderVersions(baseVersionId);
                            if (!loaderVersions.isEmpty()) {
                                loaderVersion = loaderVersions.get(0).version();
                            }
                        } catch (Exception offlineOrError) {
                            String cachedFabricId = findCachedFabricVersion(baseVersionId);
                            if (cachedFabricId != null) {
                                resolvedVersionIdHolder[0] = cachedFabricId;
                            } else {
                                throw offlineOrError;
                            }
                        }
                        if (loaderVersion == null && resolvedVersionIdHolder[0].equals(baseVersionId)) {
                            String cachedFabricId = findCachedFabricVersion(baseVersionId);
                            if (cachedFabricId != null) {
                                resolvedVersionIdHolder[0] = cachedFabricId;
                            } else {
                                throw new IllegalStateException("No Fabric loader available for " + baseVersionId);
                            }
                        }
                    }

                    if (loaderVersion != null) {
                        String expectedFabricId = "fabric-loader-" + loaderVersion + "-" + baseVersionId;
                        boolean thisExactBuildCached = isValidCachedVersionJson(
                                LauncherConfig.VERSIONS_DIR.resolve(expectedFabricId).resolve(expectedFabricId + ".json"));

                        if (thisExactBuildCached) {
                            resolvedVersionIdHolder[0] = expectedFabricId;
                        } else {
                            Platform.runLater(() -> consoleLabel.setText("Fetching Fabric loader info..."));

                            VersionManifest manifest = new VersionManifest();
                            VersionEntry vanillaEntry = manifest.fetchVersionList().stream()
                                    .filter(v -> v.id().equals(baseVersionId))
                                    .findFirst()
                                    .orElseThrow(() -> new IllegalStateException("Version not found: " + baseVersionId));
                            JsonObject vanillaJson = manifest.fetchVersionJson(vanillaEntry.url());
                            JsonObject fabricProfile = fabric.fetchFabricProfile(baseVersionId, loaderVersion);

                            resolvedVersionJson = fabric.buildMergedVersionJson(vanillaJson, fabricProfile);
                            resolvedVersionIdHolder[0] = resolvedVersionJson.get("id").getAsString();
                        }
                    }
                } else if (useQuilt) {
                    FabricInstaller installer = new FabricInstaller();
                    String loaderVersion = selectedFabricLoaderVersion;
                    if (loaderVersion == null) {
                        var loaderVersions = installer.fetchQuiltLoaderVersions(baseVersionId);
                        if (!loaderVersions.isEmpty()) {
                            loaderVersion = loaderVersions.get(0).version();
                        }
                    }
                    if (loaderVersion == null) {
                        throw new IllegalStateException("No Quilt loader available for " + baseVersionId);
                    }
                    String expectedQuiltId = "quilt-loader-" + loaderVersion + "-" + baseVersionId;
                    if (isValidCachedVersionJson(LauncherConfig.VERSIONS_DIR.resolve(expectedQuiltId).resolve(expectedQuiltId + ".json"))) {
                        resolvedVersionIdHolder[0] = expectedQuiltId;
                    } else {
                        Platform.runLater(() -> consoleLabel.setText("Fetching Quilt loader info..."));
                        VersionManifest manifest = new VersionManifest();
                        VersionEntry vanillaEntry = manifest.fetchVersionList().stream()
                                .filter(v -> v.id().equals(baseVersionId))
                                .findFirst()
                                .orElseThrow(() -> new IllegalStateException("Version not found: " + baseVersionId));
                        JsonObject vanillaJson = manifest.fetchVersionJson(vanillaEntry.url());
                        JsonObject quiltProfile = installer.fetchQuiltProfile(baseVersionId, loaderVersion);
                        resolvedVersionJson = installer.buildMergedVersionJson(vanillaJson, quiltProfile);
                        resolvedVersionIdHolder[0] = resolvedVersionJson.get("id").getAsString();
                    }
                } else if (useForge || useNeoForge) {
                    String kind = useNeoForge ? "NeoForge" : "Forge";
                    String existingId = FabricInstaller.findInstalledLoaderVersionId(kind, baseVersionId, selectedFabricLoaderVersion);
                    if (existingId != null) {
                        resolvedVersionIdHolder[0] = existingId;
                    } else {
                        String buildVer = selectedFabricLoaderVersion;
                        FabricInstaller installer = new FabricInstaller();
                        if (buildVer == null) {
                            var list = useNeoForge
                                    ? installer.fetchNeoForgeLoaderVersions(baseVersionId)
                                    : installer.fetchForgeLoaderVersions(baseVersionId);
                            if (list.isEmpty()) {
                                throw new IllegalStateException("No " + kind + " builds available for Minecraft " + baseVersionId);
                            }
                            buildVer = list.get(0).version();
                        }
                        // Ensure base vanilla version is downloaded first so Forge/NeoForge installer succeeds quickly
                        Platform.runLater(() -> statusLabel.setText("Preparing base Minecraft " + baseVersionId + " for " + kind + "..."));
                        VersionManifest manifest = new VersionManifest();
                        VersionEntry vanillaEntry = manifest.fetchVersionList().stream()
                                .filter(v -> v.id().equals(baseVersionId))
                                .findFirst()
                                .orElseThrow(() -> new IllegalStateException("Version not found: " + baseVersionId));
                        JsonObject vanillaJson = manifest.fetchVersionJson(vanillaEntry.url());
                        JavaChoice tmpChoice = JavaChoice.from(LauncherConfig.loadSettings());
                        new GameDownloader().downloadVersion(vanillaJson, tmpChoice.arch(),
                                progress -> Platform.runLater(() -> updatePojavTaskProgress("BASE GAME", baseVersionId, progress)),
                                this::isCancelled);
                        ensureJavaFor(baseVersionId, tmpChoice, vanillaJson, this::isCancelled);
                        java.nio.file.Path javaExe = new site.kpeclub.launcher.download.JreManager()
                                .findExistingJava(vanillaJson, tmpChoice.arch());
                        if (javaExe == null) javaExe = java.nio.file.Path.of("javaw.exe");

                        final String finalBuildVer = buildVer;
                        Platform.runLater(() -> {
                            statusLabel.setText("Installing " + kind + " " + finalBuildVer + " for " + baseVersionId + "...");
                            consoleLabel.setText("Running official " + kind + " installer (" + finalBuildVer + ")...");
                        });
                        resolvedVersionIdHolder[0] = installer.installForgeOrNeoForge(kind, baseVersionId, buildVer, javaExe);
                    }
                } else if (useOptiFine) {
                    String existingOf = FabricInstaller.findInstalledLoaderVersionId("OptiFine", baseVersionId, selectedFabricLoaderVersion);
                    if (existingOf != null) {
                        resolvedVersionIdHolder[0] = existingOf;
                    } else {
                        String ofVer = selectedFabricLoaderVersion;
                        FabricInstaller installer = new FabricInstaller();
                        if (ofVer == null) {
                            var list = installer.fetchOptiFineLoaderVersions(baseVersionId);
                            if (list.isEmpty()) {
                                throw new IllegalStateException("OptiFine has not released a build for Minecraft " + baseVersionId + " yet.");
                            }
                            ofVer = list.get(0).version();
                        }
                        Platform.runLater(() -> statusLabel.setText("Preparing base Minecraft " + baseVersionId + " for OptiFine..."));
                        VersionManifest manifest = new VersionManifest();
                        VersionEntry vanillaEntry = manifest.fetchVersionList().stream()
                                .filter(v -> v.id().equals(baseVersionId))
                                .findFirst()
                                .orElseThrow(() -> new IllegalStateException("Version not found: " + baseVersionId));
                        JsonObject vanillaJson = manifest.fetchVersionJson(vanillaEntry.url());
                        JavaChoice tmpChoice = JavaChoice.from(LauncherConfig.loadSettings());
                        new GameDownloader().downloadVersion(vanillaJson, tmpChoice.arch(),
                                progress -> Platform.runLater(() -> updatePojavTaskProgress("BASE GAME", baseVersionId, progress)),
                                this::isCancelled);
                        ensureJavaFor(baseVersionId, tmpChoice, vanillaJson, this::isCancelled);
                        java.nio.file.Path javaExe = new site.kpeclub.launcher.download.JreManager()
                                .findExistingJava(vanillaJson, tmpChoice.arch());
                        if (javaExe == null) javaExe = java.nio.file.Path.of("javaw.exe");

                        final String finalOfVer = ofVer;
                        Platform.runLater(() -> {
                            statusLabel.setText("Downloading & installing OptiFine " + finalOfVer + " for " + baseVersionId + "...");
                            consoleLabel.setText("Installing OptiFine " + finalOfVer + "...");
                        });
                        resolvedVersionIdHolder[0] = installer.installOptiFine(baseVersionId, ofVer, javaExe, chosenOptiFineJar);
                    }
                }
                String resolvedVersionId = resolvedVersionIdHolder[0];

                java.nio.file.Path cachedVersionJson = LauncherConfig.VERSIONS_DIR
                        .resolve(resolvedVersionId).resolve(resolvedVersionId + ".json");
                java.nio.file.Path cachedClientJar = LauncherConfig.VERSIONS_DIR
                        .resolve(resolvedVersionId).resolve(resolvedVersionId + ".jar");
                boolean hasValidJson = java.nio.file.Files.exists(cachedVersionJson)
                        && isValidCachedVersionJson(cachedVersionJson);
                boolean hasJarOrInheritedJar = java.nio.file.Files.exists(cachedClientJar);
                if (!hasJarOrInheritedJar && hasValidJson) {
                    try {
                        JsonObject onDisk = com.google.gson.JsonParser
                                .parseString(java.nio.file.Files.readString(cachedVersionJson)).getAsJsonObject();
                        if (onDisk.has("inheritsFrom")) {
                            JsonObject resolved = site.kpeclub.launcher.util.VersionInheritanceResolver
                                    .resolve(onDisk, LauncherConfig.VERSIONS_DIR);
                            if (resolved != null && resolved.has("inheritsFromResolvedParentId")) {
                                String parentId = resolved.get("inheritsFromResolvedParentId").getAsString();
                                hasJarOrInheritedJar = java.nio.file.Files.exists(
                                        LauncherConfig.VERSIONS_DIR.resolve(parentId).resolve(parentId + ".jar"));
                            }
                        }
                    } catch (Exception ignored) {}
                }
                boolean alreadyCached = hasValidJson && hasJarOrInheritedJar;

                final JavaChoice javaChoice = JavaChoice.from(LauncherConfig.loadSettings());
                final PlatformInfo.Arch arch = javaChoice.arch();
                boolean complete = alreadyCached && GameDownloader.isFullyDownloaded(resolvedVersionId, arch);

                if (complete) {
                    // Fully downloaded for this CPU — launch straight from disk, no network needed.
                    Platform.runLater(() -> {
                        statusLabel.setText(resolvedVersionId + " is ready.");
                        consoleLabel.setText("Launching " + resolvedVersionId + " from local files.");
                    });
                } else {
                    JsonObject versionJson = resolvedVersionJson;
                    boolean repairOnly = false;
                    if (versionJson == null && alreadyCached) {
                        // Installed before (or by another launcher) but never verified: check the files
                        // using the version file already on disk. Works offline if nothing is missing.
                        JsonObject onDisk = com.google.gson.JsonParser
                                .parseString(java.nio.file.Files.readString(cachedVersionJson)).getAsJsonObject();
                        if (onDisk.has("inheritsFrom")) {
                            JsonObject resolved = site.kpeclub.launcher.util.VersionInheritanceResolver
                                    .resolve(onDisk, LauncherConfig.VERSIONS_DIR);
                            if (resolved != null) {
                                versionJson = resolved;
                                repairOnly = true;
                            }
                        } else {
                            versionJson = onDisk;
                            repairOnly = true;
                        }
                    }
                    if (versionJson == null && !alreadyCached) {
                        VersionManifest manifest = new VersionManifest();
                        VersionEntry entry = manifest.fetchVersionList().stream()
                                .filter(v -> v.id().equals(baseVersionId))
                                .findFirst()
                                .orElseThrow(() -> new IllegalStateException(
                                        "Version not found and no internet connection to look it up: " + baseVersionId));
                        versionJson = manifest.fetchVersionJson(entry.url());
                    }

                    if (versionJson != null) {
                        final String displayDownloadName = baseVersionId + (!"Vanilla".equals(modLoader) ? " (" + modLoader + ")" : "");
                        Platform.runLater(() -> {
                            if (taskPhaseBadge != null) taskPhaseBadge.setText("DOWNLOADING");
                            progressDetailLabel.setText("Downloading " + displayDownloadName + "...");
                            statusLabel.setText("Downloading " + displayDownloadName + "...");
                            playButton.setText("⏳ DOWNLOADING...");
                        });
                        try {
                            new GameDownloader().downloadVersion(
                                    versionJson, arch,
                                    progress -> Platform.runLater(() -> updatePojavTaskProgress("DOWNLOADING", displayDownloadName, progress)),
                                    this::isCancelled);
                        } catch (java.io.IOException netError) {
                            if (!repairOnly) throw netError;
                            // Could not verify (no internet) — try launching with what is on disk.
                            Platform.runLater(() -> consoleLabel.setText(
                                    "Could not verify files (offline?) — trying to launch anyway."));
                        }
                    }
                }

                if (isCancelled()) return null;

                // Read the version json fresh from disk (whether just downloaded or already
                // cached) so we know which Java runtime component this version needs.
                java.nio.file.Path finalVersionJsonPath = LauncherConfig.VERSIONS_DIR
                        .resolve(resolvedVersionId).resolve(resolvedVersionId + ".json");
                JsonObject finalVersionJson = com.google.gson.JsonParser
                        .parseString(java.nio.file.Files.readString(finalVersionJsonPath)).getAsJsonObject();

                // Resolve inheritsFrom (Fabric-via-installer, OptiFine, Forge) so javaVersion
                // is read from the right place — modern MC's javaVersion.component can live
                // on either the child or parent depending on the loader.
                JsonObject javaVersionSource = finalVersionJson;
                if (finalVersionJson.has("inheritsFrom")) {
                    JsonObject resolvedForJava = site.kpeclub.launcher.util.VersionInheritanceResolver
                            .resolve(finalVersionJson, LauncherConfig.VERSIONS_DIR);
                    if (resolvedForJava != null) javaVersionSource = resolvedForJava;
                }

                ensureJavaFor(resolvedVersionId, javaChoice, javaVersionSource, this::isCancelled);

                if (isCancelled()) return null;

                if (!GameLauncher.isLegacy1165OrOlder(resolvedVersionId, javaVersionSource)) {
                    ensureMesaIfBypassEnabled(arch, this::isCancelled);
                }

                if (isCancelled()) return null;

                Platform.runLater(() -> setPojavLaunchingState(resolvedVersionId));

                String host = null;
                Integer port = null;

                java.nio.file.Path activeGameDir = modpackGameDir != null ? modpackGameDir : LauncherConfig.GAME_DIR;
                java.nio.file.Path activeCustomModsDir = modpackGameDir == null
                        ? LauncherConfig.loadSettings().resolveCustomModsFolder(resolvedVersionId, useKpeClient)
                        : null;
                if (modpackGameDir == null && activeCustomModsDir == null && !"Vanilla".equals(modLoader) && !"OptiFine".equals(modLoader)) {
                    String modSyncLoader = useKpeClient ? "fabric" : modLoader.toLowerCase(java.util.Locale.ROOT);
                    try {
                        site.kpeclub.launcher.download.ModInstaller.syncModsForVersion(baseVersionId, modSyncLoader);
                    } catch (Exception ignored) {
                    }
                }
                if (isCancelled()) return null;
                if (useKpeClient) {
                    boolean bundledInstalled = false;
                    boolean hasBundled = site.kpeclub.launcher.launch.FpsBoost.hasBundledKpeClientMod(baseVersionId);
                    if (hasBundled) {
                        Platform.runLater(() -> consoleLabel.setText("KPE Client: installing bundled " + baseVersionId + " client mod..."));
                    }
                    try {
                        if (activeCustomModsDir != null) {
                            // Custom mods folder is active: GameLauncher injects KPE Client via -Dfabric.addMods
                            site.kpeclub.launcher.launch.FpsBoost.extractBundledKpeClientModToCache(baseVersionId);
                            bundledInstalled = true;
                        } else {
                            bundledInstalled = site.kpeclub.launcher.launch.FpsBoost
                                    .installBundledKpeClientMod(baseVersionId, activeGameDir);
                        }
                    } catch (Exception modEx) {
                        Platform.runLater(() -> consoleLabel.setText("KPE Client: bundled mod warning — " + modEx.getMessage()));
                    }
                    if (activeCustomModsDir != null) {
                        String folderName = activeCustomModsDir.getFileName() != null
                                ? activeCustomModsDir.getFileName().toString()
                                : activeCustomModsDir.toString();
                        String extra = hasBundled ? " + bundled KPE Client mod" : "";
                        Platform.runLater(() -> consoleLabel.setText(
                                "KPE Client: using custom mods folder (" + folderName + ")" + extra + "."));
                    } else {
                        if (hasBundled) {
                            try {
                                if (!site.kpeclub.launcher.download.ModInstaller.isInstalledFor("fabric-api", baseVersionId, "fabric")) {
                                    new site.kpeclub.launcher.download.ModInstaller().install("fabric-api", baseVersionId, "fabric");
                                }
                            } catch (Exception apiEx) {
                                // Continue; FpsBoost.installFpsMods or existing Fabric API in mods/ may already satisfy it.
                            }
                        }
                        if (isCancelled()) return null;
                        Platform.runLater(() -> consoleLabel.setText("KPE Client: checking FPS boost mods..."));
                        final boolean kpeModUpdated = bundledInstalled;
                        try {
                            var installedFps = site.kpeclub.launcher.launch.FpsBoost.installFpsMods(baseVersionId);
                            if (!installedFps.isEmpty()) {
                                String extra = hasBundled
                                        ? (kpeModUpdated ? " + KPE Client mod installed" : " + KPE Client mod ready")
                                        : "";
                                Platform.runLater(() -> consoleLabel.setText("KPE Client: ready with " + installedFps.size() + " FPS boost mods" + extra + "."));
                            }
                        } catch (Exception fpsEx) {
                            Platform.runLater(() -> consoleLabel.setText("KPE Client: launching with built-in FPS boosts."));
                        }
                    }
                } else {
                    try {
                        int removed = site.kpeclub.launcher.launch.FpsBoost.removeBundledKpeClientMods(activeGameDir);
                        if (removed > 0) {
                            Platform.runLater(() -> consoleLabel.setText("Removed KPE Client mod for " + modLoader + " launch."));
                        }
                    } catch (Exception ignored) {
                    }
                }

                // Mod downloads above swallow interrupts, so check the task before spawning Java.
                if (isCancelled()) return null;

                MinecraftSession launchSession = freshSession(session);
                if (isCancelled()) return null;
                Process launchedProcess = new GameLauncher().launch(
                        resolvedVersionId, launchSession, host, port, resolution[0], resolution[1], javaChoice, modpackGameDir, useKpeClient);
                if (isCancelled()) { // cancelled while Java was starting
                    launchedProcess.destroy();
                    return null;
                }
                runningGameProcess = launchedProcess;
                watchForCrash(launchedProcess);
                cleanUpClientModOnExit(launchedProcess);
                return null;
            }
        };

        currentDownloadTask = task;

        task.setOnSucceeded(e -> {
            statusLabel.setText("Minecraft is starting... this can take a minute.");
            consoleLabel.setText("Minecraft launched (" + GameLauncher.lastJavaUsed() + ").");
            resetDownloadUi();
            hideLauncherWhileGameRunningIfConfigured();
            // The KPE Client JAR is installed into mods/ only for the KPE Client launch and is
            // deleted once the game exits (cleanUpClientModOnExit), so refresh the Installations
            // list now to stop showing a KPE Client row that is no longer on disk.
            refreshMyGamesAsync();
        });
        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            String msg = ex != null ? ex.getMessage() : "Unknown error";
            statusLabel.setText("Could not start Minecraft: " + msg);
            consoleLabel.setText("Launch failed: " + msg);
            resetDownloadUi();
            refreshMyGamesAsync();
        });
        task.setOnCancelled(e -> {
            statusLabel.setText("Download cancelled.");
            consoleLabel.setText("Download cancelled.");
            resetDownloadUi();
            refreshMyGamesAsync();
        });

        startDaemon(task, "kpe-play");
    }

    private boolean confirmLaunchWhileRunning() {
        return ModernDialog.showConfirm(
                resolveStage(),
                ModernDialog.Tone.WARNING,
                "INSTANCE RUNNING",
                "Minecraft is already running",
                "A Minecraft instance launched from this launcher is still running.",
                "Starting another one at the same time can cause lag, world save conflicts, or other issues.",
                "Launch Anyway",
                "Cancel"
        );
    }

    private void hideLauncherWhileGameRunningIfConfigured() {
        if (!keepOpenCheckBox.isSelected() && runningGameProcess != null) {
            javafx.stage.Stage stage = (javafx.stage.Stage) playButton.getScene().getWindow();
            Platform.setImplicitExit(false);
            stage.hide();

            Process watchedProcess = runningGameProcess;
            Thread watcher = new Thread(() -> {
                int exitCode = 0;
                try {
                    exitCode = watchedProcess.waitFor(); // blocks until the game process exits
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    return;
                }
                final int code = exitCode;
                Platform.runLater(() -> {
                    if (watchedProcess == runningGameProcess || runningGameProcess == null || !runningGameProcess.isAlive()) { // restore launcher whenever no game is running
                        stage.show();
                        Platform.setImplicitExit(true);
                        if (code == 0) { // on a crash, the crash dialog sets its own message
                            statusLabel.setText("Minecraft closed.");
                            consoleLabel.setText("Minecraft closed.");
                        }
                    }
                });
            }, "kpe-hide-watch");
            watcher.setDaemon(true);
            watcher.start();
        }
    }

    /** Checks a cached version json actually has what GameLauncher needs, so a stale or
     *  partially-written file from a previous failed run isn't mistaken for a good cache.
     *  Also accepts "inheritsFrom"-style files (Fabric Installer, Forge, etc via the official
     *  launcher) as long as their parent version is present and itself resolvable. */
    private boolean isValidCachedVersionJson(java.nio.file.Path path) {
        try {
            String content = java.nio.file.Files.readString(path);
            JsonObject json = com.google.gson.JsonParser.parseString(content).getAsJsonObject();

            if (json.has("downloads") && json.getAsJsonObject("downloads").has("client")
                    && json.has("mainClass") && json.has("assetIndex")) {
                return true; // self-contained version json (our own downloads, or Fabric via meta API)
            }

            if (json.has("inheritsFrom")) {
                JsonObject resolved = site.kpeclub.launcher.util.VersionInheritanceResolver
                        .resolve(json, LauncherConfig.VERSIONS_DIR);
                return resolved != null
                        && resolved.has("downloads") && resolved.getAsJsonObject("downloads").has("client")
                        && resolved.has("mainClass") && resolved.has("assetIndex");
            }

            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private void handleCancelDownload() {
        if (currentDownloadTask != null && currentDownloadTask.isRunning()) {
            cancelButton.setDisable(true); // avoid double-clicks while it winds down
            statusLabel.setText("Cancelling...");
            currentDownloadTask.cancel();
        }
    }

    /**
     * Looks for an already-downloaded Fabric version folder for the given base Minecraft
     * version (e.g. "1.21.1" -> "fabric-loader-0.16.9-1.21.1"), so a repeat launch while
     * offline doesn't need to hit Fabric's meta API at all.
     */
    private String findCachedFabricVersion(String baseVersionId) {
        try {
            if (!java.nio.file.Files.exists(LauncherConfig.VERSIONS_DIR)) return null;
            try (var stream = java.nio.file.Files.list(LauncherConfig.VERSIONS_DIR)) {
                return stream.filter(java.nio.file.Files::isDirectory)
                        .map(p -> p.getFileName().toString())
                        .filter(id -> id.startsWith("fabric-loader-") && id.endsWith("-" + baseVersionId))
                        .filter(id -> isValidCachedVersionJson(
                                LauncherConfig.VERSIONS_DIR.resolve(id).resolve(id + ".json")))
                        .findFirst()
                        .orElse(null);
            }
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /** Makes sure Mojang's Java for this version (matching 32/64-bit) is downloaded.
     *  Does nothing if the player picked their own Java in Settings. */
    private void ensureJavaFor(String versionId, JavaChoice choice, JsonObject versionJsonOrNull,
                               java.util.function.BooleanSupplier cancelled) throws Exception {
        JsonObject src = versionJsonOrNull;
        if (src == null) {
            src = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(
                    LauncherConfig.VERSIONS_DIR.resolve(versionId).resolve(versionId + ".json"))).getAsJsonObject();
            if (src.has("inheritsFrom")) {
                JsonObject r = site.kpeclub.launcher.util.VersionInheritanceResolver
                        .resolve(src, LauncherConfig.VERSIONS_DIR);
                if (r != null) src = r;
            }
        }
        boolean legacy1165 = GameLauncher.isLegacy1165OrOlder(versionId, src);
        if (choice.customJava() != null) {
            String customStr = choice.customJava().toString().toLowerCase(java.util.Locale.ROOT);
            if (!customStr.contains("jre-shim-")) {
                if (!legacy1165) return;
                site.kpeclub.launcher.util.JavaProbe.Info info =
                        site.kpeclub.launcher.util.JavaProbe.probe(choice.customJava());
                if (info != null && info.majorVersion() <= 8) return;
            }
        }
        var jre = new site.kpeclub.launcher.download.JreManager();
        String component = jre.requiredComponent(src);
        // Java already on this PC (ours, the official launcher's, or a system Java)? Then nothing to download.
        if (jre.findExistingJava(src, choice.arch()) != null) return;
        Platform.runLater(() -> {
            if (taskPhaseBadge != null) taskPhaseBadge.setText("JAVA RUNTIME");
            statusLabel.setText("Downloading Java (" + component + ", " + choice.arch().bits + "-bit)...");
            consoleLabel.setText("Downloading Java runtime: " + component);
        });
        jre.downloadComponentIfMissing(component, choice.arch(), progress -> Platform.runLater(() ->
                updatePojavTaskProgress("JAVA RUNTIME", "Java (" + component + ")", progress)
        ), cancelled);
    }

    /** Watches the game; if it exits with an error, shows the last lines so the player (and you)
     *  can see why instead of the game silently vanishing. */
    private void watchForCrash(Process process) {
        Thread t = new Thread(() -> {
            try {
                int code = process.waitFor();
                if (code == 0) return;
                GameLauncher.awaitOutputDrained(process, 2000); // let the reader finish the last lines first
                java.util.List<String> lines = GameLauncher.lastOutput(process);
                java.nio.file.Path log = GameLauncher.logFile(process);
                Platform.runLater(() -> {
                    if (!playButton.getScene().getWindow().isShowing()) {
                        ((javafx.stage.Stage) playButton.getScene().getWindow()).show();
                        Platform.setImplicitExit(true);
                    }
                    showCrashDialog(code, lines, log);
                });
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
                return;
            }
        }, "kpe-crash-watch");
        t.setDaemon(true);
        t.start();
    }

    /** Renews an expired Microsoft session; keeps the old one if that is not possible. */
    private MinecraftSession freshSession(MinecraftSession current) {
        if (current == null || "TEST_MODE_NO_TOKEN".equals(current.accessToken())) return current;
        MinecraftSession renewed = new MicrosoftAuth().restoreSavedSession(current.username());
        if (renewed == null || !renewed.uuid().equals(current.uuid())) return current;
        Platform.runLater(() -> {
            if (session == current) session = renewed;
        });
        return renewed;
    }

    /** The KPE Client jar crashes other launchers, so remove it once no game is using it. */
    private void cleanUpClientModOnExit(Process process) {
        process.onExit().thenRun(() -> {
            if (runningGameProcess != null && runningGameProcess.isAlive()) return;
            removeLeftoverClientMod();
            Platform.runLater(this::refreshMyGamesAsync);
        });
    }

    private void removeLeftoverClientMod() {
        try {
            site.kpeclub.launcher.launch.FpsBoost.removeBundledKpeClientMods(LauncherConfig.GAME_DIR);
        } catch (Exception ignored) {
            // still in use, or already gone
        }
    }

    private void ensureMesaIfBypassEnabled(PlatformInfo.Arch arch,
                                           java.util.function.BooleanSupplier cancelled) throws Exception {
        if (!LauncherConfig.loadSettings().isBypassDriverCheck()) return;
        if (site.kpeclub.launcher.launch.FpsBoost.isMesaInstalled(arch)) {
            Platform.runLater(this::updateMesaButtonLabel);
            return;
        }
        Platform.runLater(() -> {
            statusLabel.setText("Downloading Mesa3D OpenGL bypass for your GPU...");
            consoleLabel.setText("Downloading Mesa3D OpenGL software driver...");
        });
        site.kpeclub.launcher.launch.FpsBoost.ensureMesaInstalled(arch, progress -> Platform.runLater(() -> {
            downloadProgress.setProgress(progress.fraction());
            String detail = String.format(java.util.Locale.ROOT,
                    "Mesa3D OpenGL: %.0f%%  -  %.1f / %.1f MB",
                    progress.percent(), progress.downloadedMB(), progress.totalMB());
            progressDetailLabel.setText(detail);
            consoleLabel.setText(detail);
        }), cancelled);
        Platform.runLater(this::updateMesaButtonLabel);
    }

    private void autoDownloadMesaFromSettings() {
        PlatformInfo.Arch arch = PlatformInfo.minecraftArch();
        if (importMesaButton != null) importMesaButton.setDisable(true);
        fpsHintLabel.setText("Downloading Mesa3D OpenGL software driver for " + arch.bits + "-bit Java...");
        Task<Void> mesaTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                site.kpeclub.launcher.launch.FpsBoost.ensureMesaInstalled(arch, p -> Platform.runLater(() ->
                        fpsHintLabel.setText(String.format(java.util.Locale.ROOT,
                                "Downloading Mesa3D OpenGL driver: %.0f%% (%.1f / %.1f MB)...",
                                p.percent(), p.downloadedMB(), p.totalMB()))
                ), this::isCancelled);
                return null;
            }
        };
        mesaTask.setOnSucceeded(ev -> {
            if (importMesaButton != null) importMesaButton.setDisable(false);
            updateMesaButtonLabel();
            fpsHintLabel.setText("Mesa3D OpenGL driver installed ✓ — ready to launch Minecraft on old GPUs!");
        });
        mesaTask.setOnFailed(ev -> {
            if (importMesaButton != null) importMesaButton.setDisable(false);
            updateMesaButtonLabel();
            Throwable ex = mesaTask.getException();
            fpsHintLabel.setText("Could not auto-download Mesa3D ("
                    + (ex != null ? ex.getMessage() : "check internet")
                    + "). Click 'Download / Load Mesa3D' to retry or select a local opengl32.dll.");
        });
        startDaemon(mesaTask, "kpe-mesa-download");
    }

    private void updateMesaButtonLabel() {
        if (importMesaButton == null) return;
        boolean hasMesa = site.kpeclub.launcher.launch.FpsBoost.isMesaInstalled(PlatformInfo.minecraftArch());
        importMesaButton.setText(hasMesa ? "Mesa3D Installed ✓" : "Download / Load Mesa3D");
    }

    private void showCrashDialog(int code, java.util.List<String> lines, java.nio.file.Path log) {
        String joined = String.join("\n", lines);
        boolean glDriverCrash = joined.contains("65542") || joined.contains("65543")
                || joined.contains("The driver does not appear to support OpenGL")
                || joined.contains("Pixel format not accelerated")
                || joined.contains("WGL_ARB_create_context");

        if (glDriverCrash) {
            LauncherSettings cur = LauncherConfig.loadSettings();
            if (!cur.isBypassDriverCheck()) {
                cur.setBypassDriverCheck(true);
                LauncherConfig.saveSettings(cur);
            }
            if (driverBypassCheckBox != null) {
                driverBypassCheckBox.setVisible(true);
                driverBypassCheckBox.setManaged(true);
                driverBypassCheckBox.setSelected(true);
            }
            if (importMesaButton != null) {
                importMesaButton.setVisible(true);
                importMesaButton.setManaged(true);
            }
        }

        statusLabel.setText("Minecraft closed with an error (code " + code + ").");
        consoleLabel.setText("Minecraft closed with an error (code " + code + ").");
        ModernDialog.showErrorWithLog(
                resolveStage(),
                "GAME CRASHED",
                "Minecraft stopped",
                glDriverCrash
                        ? "GPU / OpenGL Driver Unsupported (Code " + code + ")"
                        : "Minecraft closed with an error (code " + code + ")",
                glDriverCrash
                        ? "Your graphics driver does not natively support the OpenGL version requested by Minecraft.\n"
                          + "• 'Bypass unsupported GPU driver' is now enabled in Settings > Performance.\n"
                          + "• Click PLAY again and the launcher will automatically download and attach the Mesa3D OpenGL software driver for your PC.\n\n"
                          + "Full log: " + log
                        : "Full log: " + log,
                String.join("\n", lines)
        );
    }

    private void resetDownloadUi() {
        applyBottomProgressFill(0.0, false);
        if (pojavTaskDrawer != null) {
            pojavTaskDrawer.setVisible(false);
            pojavTaskDrawer.setManaged(false);
        }
        if (consoleBarRow != null) {
            consoleBarRow.setVisible(true);
            consoleBarRow.setManaged(true);
        }
        downloadProgress.setVisible(false);
        downloadProgress.setManaged(false);
        progressDetailLabel.setVisible(false);
        progressDetailLabel.setManaged(false);
        cancelButton.setVisible(false);
        cancelButton.setManaged(false);
        playButton.getStyleClass().removeAll("btn-play-active");
        playButton.setDisable(false);
        refreshComboBoxInstalledStyles();
        refreshInstalledIndexAsync();
    }

    private java.nio.file.Path browseCustomModsFolder() {
        return LauncherConfig.loadSettings().resolveBrowseModsFolder(currentBrowseModsProfileKey());
    }

    private boolean inBrowseModsFolder(java.util.function.BooleanSupplier check) {
        try {
            return site.kpeclub.launcher.download.ModInstaller.inFolder(browseCustomModsFolder(), check::getAsBoolean);
        } catch (Exception e) {
            return false;
        }
    }

    private String currentBrowseModsProfileKey() {
        String mcVersion = versionComboBox != null ? versionComboBox.getSelectionModel().getSelectedItem() : null;
        String uiLoader = modLoaderComboBox != null ? modLoaderComboBox.getSelectionModel().getSelectedItem() : null;
        if (mcVersion == null || mcVersion.isBlank() || uiLoader == null || uiLoader.isBlank()) return null;
        if ("Vanilla".equalsIgnoreCase(uiLoader)) return null;
        if ("KPE Client".equalsIgnoreCase(uiLoader)) return "kpe-client:" + mcVersion.trim();
        return uiLoader.trim().toLowerCase(java.util.Locale.ROOT) + ":" + mcVersion.trim();
    }

    private String currentBrowseModsProfileLabel() {
        String mcVersion = versionComboBox != null ? versionComboBox.getSelectionModel().getSelectedItem() : "";
        String uiLoader = modLoaderComboBox != null ? modLoaderComboBox.getSelectionModel().getSelectedItem() : "";
        return uiLoader + " " + mcVersion;
    }

    private java.nio.file.Path resolveCurrentBrowseModsDir() {
        java.nio.file.Path custom = browseCustomModsFolder();
        if (custom != null) return custom;
        return LauncherConfig.GAME_DIR.resolve("mods");
    }

    private void refreshCustomModsFolderBar() {
        if (customModsFolderBar == null || customModsFolderLabel == null) return;
        String key = currentBrowseModsProfileKey();
        if (key == null) {
            customModsFolderBar.setVisible(false);
            customModsFolderBar.setManaged(false);
            return;
        }
        customModsFolderBar.setVisible(true);
        customModsFolderBar.setManaged(true);
        java.nio.file.Path custom = browseCustomModsFolder();
        boolean isCustom = custom != null;
        String shown = isCustom ? custom.toString() : LauncherConfig.GAME_DIR.resolve("mods").toString();
        customModsFolderLabel.setText("Mods folder (" + currentBrowseModsProfileLabel() + "): "
                + shown + (isCustom ? "  [Custom]" : "  [Default]"));
        if (resetModsFolderButton != null) {
            resetModsFolderButton.setVisible(isCustom);
            resetModsFolderButton.setManaged(isCustom);
        }
    }

    private void showCustomModsFolderDialog(String profileKey, String displayTitle) {
        LauncherSettings currentSettings = LauncherConfig.loadSettings();
        String existing = null;
        java.nio.file.Path existingPath = effectiveModsFolder(currentSettings, profileKey);
        if (existingPath != null) existing = existingPath.toString();
        javafx.stage.Stage ownerStage = (playButton != null && playButton.getScene() != null
                && playButton.getScene().getWindow() instanceof javafx.stage.Stage st) ? st : null;

        ModernDialog.showFolderPicker(
                ownerStage,
                "Custom Mods Folder",
                "Mods folder for " + displayTitle,
                "Example: D:\\MyMods\\1.16.5 (leave blank for default)",
                "Works with KPE Client, Fabric, Quilt, Forge & NeoForge. Your worlds, configs, and settings stay shared.",
                existing,
                LauncherConfig.GAME_DIR.toFile()
        ).ifPresent(chosen -> {
            LauncherSettings s = LauncherConfig.loadSettings();
            if (chosen.isBlank()) {
                s.setCustomModsFolder(profileKey, null);
                statusLabel.setText("Reset mods folder for " + displayTitle + " to default.");
                if (modSearchStatusLabel != null) {
                    modSearchStatusLabel.setText("Mods folder reset to default — showing mods in the default mods folder.");
                }
            } else {
                try {
                    java.nio.file.Path p = java.nio.file.Path.of(chosen).toAbsolutePath().normalize();
                    java.nio.file.Files.createDirectories(p);
                    s.setCustomModsFolder(profileKey, p.toString());
                    statusLabel.setText("Set custom mods folder for " + displayTitle + ": " + p);
                } catch (Exception ex) {
                    statusLabel.setText("Invalid mods folder path: " + ex.getMessage());
                    return;
                }
            }
            LauncherConfig.saveSettings(s);
            refreshCustomModsFolderBar();
            refreshModCardStates();
            refreshMyGamesAsync();
        });
    }

    /**
     * The custom mods folder a profile currently uses: the folder shown in the Mods tab for a
     * "loader:mc" key, or the exact-build / KPE / loader-level folder for a version id.
     */
    private static java.nio.file.Path effectiveModsFolder(LauncherSettings s, String profileKey) {
        if (s == null || profileKey == null || profileKey.isBlank()) return null;
        boolean kpe = profileKey.startsWith("kpe-client:");
        java.nio.file.Path p = s.resolveBrowseModsFolder(profileKey);
        if (p == null) p = s.resolveCustomModsFolder(profileKey, kpe);
        return p;
    }
}
