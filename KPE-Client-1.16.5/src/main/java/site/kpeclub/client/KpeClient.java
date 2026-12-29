package site.kpeclub.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.AmbientOcclusionStatus;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import site.kpeclub.client.mixin.GameRendererAccessor;
import site.kpeclub.client.mixin.PostChainAccessor;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import net.minecraft.core.Registry;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Set;

public class KpeClient implements ClientModInitializer {
    public static final String MOD_ID = "kpeclient";
    public static final String CLIENT_NAME = "KPE Client";
    public static KpeConfig config;
    public static int renderFrameId = 0;
    public static int clientTickId = 0;
    /** Adaptive performance tier: 0 = Normal (>=60 FPS), 1 = Moderate (40-59 FPS), 2 = Heavy Lag (<40 FPS). */
    public static volatile int perfTier = 0;
    public static volatile int smoothedFps = 120;
    private static int perfLastFrameId = 0;
    private static long perfLastSampleNanos = 0L;
    private static int perfCalmWindows = 0;

    private static KeyMapping openMenuKey;
    private static KeyMapping zoomKey;
    private static KeyMapping recordKey;
    private static boolean prevSmoothCamera = false;
    private static boolean zoomActive = false;
    private static double smoothZoom = 1.0;
    private static double dynamicZoomFactor = 0.25;

    // Zero-allocation primitive ring buffers for CPS tracking (no Long boxing on clicks)
    private static final int CPS_BUF_MASK = 63;
    private static final long[] LEFT_CLICK_TIMES = new long[64];
    private static int leftHead = 0, leftTail = 0;
    private static final long[] RIGHT_CLICK_TIMES = new long[64];
    private static int rightHead = 0, rightTail = 0;
    private static boolean prevAttackDown = false;
    private static boolean prevUseDown = false;

    // Saved vanilla brightness value restored when Fullbright is turned OFF
    private static boolean fpsBoostApplied = false;
    private static final KpeOptionLedger videoLedger = new KpeOptionLedger(
            net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("kpeclient-video-backup.properties"));
    private static int rdReduction = 0;
    private static int rdLowWindows = 0;
    private static int rdCalmWindows = 0;
    private static long rdLastAdjustNanos = 0L;
    public static int realFramebufferW = 0;
    public static int realFramebufferH = 0;
    public static boolean bypassRenderScale = false;
    private static float lastAppliedRenderScale = 1.0f;
    private static int autoQualityLevel = 0; // 0=100%, 1=75%, 2=50%, 3=35%
    private static int autoQLowWindows = 0;
    private static int autoQCalmWindows = 0;
    private static long autoQLastAdjustNanos = 0L;
    private static int comboCount = 0;
    private static long lastHitTime = 0L;
    private static double lastReachBlocks = 0.0;
    private static long lastReachTime = 0L;
    private static net.minecraft.world.entity.LivingEntity lastCombatTarget = null;
    private static long lastTargetHitTime = 0L;
    private static boolean motionBlurApplied = false;
    private static boolean motionBlurFailed = false;
    private static float lastBlurAmount = -1.0f;
    private static final ResourceLocation MOTION_BLUR_SHADER =
            new ResourceLocation("kpeclient", "shaders/post/motion_blur.json");
    private static final ResourceLocation VANILLA_PHOSPHOR_SHADER =
            new ResourceLocation("minecraft", "shaders/post/phosphor.json");

    @Override
    public void onInitializeClient() {
        KpeLauncherGuard.verifyOrThrow();
        KpeModernCompat.registerModernAttributes();
        KpeModernCompat.loadClientScaleConfig();
        KpeRecorder.loadConfig(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().getParent());
        KpeRecorder.setRectProvider(() -> {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc == null || mc.getWindow() == null) return null;
            com.mojang.blaze3d.platform.Window w = mc.getWindow();
            return new int[] { w.getX(), w.getY(), w.getWidth(), w.getHeight() };
        });
        KpeRecorder.setFpsProvider(() -> smoothedFps);
        Runtime.getRuntime().addShutdownHook(new Thread(KpeRecorder::shutdownHook, "kpe-recorder-shutdown"));
        config = KpeConfig.load();
        // Always start sprint active whenever ToggleSprint is enabled in settings
        if (config.toggleSprint) {
            config.sprintActive = true;
        }

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.kpeclient.menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.kpeclient"
        ));

        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.kpeclient.zoom",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                "category.kpeclient"
        ));

        recordKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.kpeclient.record",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F9,
                "category.kpeclient"
        ));

        HudRenderCallback.EVENT.register(KpeHudRenderer::render);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            clientTickId++;
            updateAdaptivePerfTier(client);
            if (config != null && client.options != null && client.options.forceUnicodeFont != config.unicodeFont) {
                client.options.forceUnicodeFont = config.unicodeFont;
                client.options.save();
            }
            KpeCapeManager.tick(client);
            if (openMenuKey.consumeClick()) {
                client.setScreen(new KpeSettingsScreen(client.screen));
            }
            if (recordKey.consumeClick()) {
                String msg = KpeRecorder.toggle();
                if (client.player != null) {
                    client.player.displayClientMessage(new net.minecraft.network.chat.TextComponent(msg), false);
                } else {
                    System.out.println("[KPE Client] " + msg);
                }
            }
            KpeRecorder.tick();
            if (KpeRecorder.isRecording() && client.level == null) {
                String msg = KpeRecorder.stop();
                System.out.println("[KPE Client] " + msg);
            }

            boolean wantZoom = config.zoomEnabled && zoomKey != null && zoomKey.isDown() && client.screen == null;
            if (wantZoom && !zoomActive) {
                prevSmoothCamera = client.options.smoothCamera;
                client.options.smoothCamera = true;
                dynamicZoomFactor = Math.max(0.06, Math.min(0.8, config.zoomFactor));
                zoomActive = true;
            } else if (!wantZoom && zoomActive) {
                client.options.smoothCamera = prevSmoothCamera;
                zoomActive = false;
            }
            double targetZoom = wantZoom ? dynamicZoomFactor : 1.0;
            smoothZoom += (targetZoom - smoothZoom) * 0.45;
            if (!wantZoom && Math.abs(1.0 - smoothZoom) < 0.01) {
                smoothZoom = 1.0;
            }

            // Motion Blur via phosphor post-process shader (checks currentEffect() because vanilla loadEffect swallows IO errors)
            if (config.motionBlur && client.player != null && client.level != null) {
                if (!motionBlurFailed && (!motionBlurApplied || client.gameRenderer.currentEffect() == null)) {
                    try {
                        ((GameRendererAccessor) client.gameRenderer).kpeclient$loadEffect(MOTION_BLUR_SHADER);
                    } catch (Exception ignored) {
                    }
                    if (client.gameRenderer.currentEffect() == null) {
                        try {
                            ((GameRendererAccessor) client.gameRenderer).kpeclient$loadEffect(VANILLA_PHOSPHOR_SHADER);
                        } catch (Exception ignored) {
                        }
                    }
                    if (client.gameRenderer.currentEffect() != null) {
                        motionBlurApplied = true;
                        lastBlurAmount = -1.0f;
                    } else {
                        motionBlurApplied = false;
                        motionBlurFailed = true;
                    }
                }
                if (motionBlurApplied) {
                    // Pause phosphor strength to 0 while a menu/inventory is open to prevent UI ghosting without reallocating FBOs
                    float amt = client.screen != null ? 0.0f : Math.max(0.15f, Math.min(0.90f, config.motionBlurAmount));
                    if (Math.abs(amt - lastBlurAmount) > 0.001f) {
                        PostChain chain = client.gameRenderer.currentEffect();
                        if (chain != null) {
                            try {
                                for (PostPass pass : ((PostChainAccessor) chain).kpeclient$getPasses()) {
                                    if (pass.getEffect() != null) {
                                        pass.getEffect().safeGetUniform("Phosphor").set(amt, amt, amt);
                                    }
                                }
                                lastBlurAmount = amt;
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
            } else {
                if (motionBlurApplied) {
                    try {
                        client.gameRenderer.shutdownEffect();
                    } catch (Exception ignored) {
                    }
                    motionBlurApplied = false;
                }
                motionBlurFailed = false;
                lastBlurAmount = -1.0f;
            }

            // FPS Boost: apply lightweight video optimizations & restore originals when disabled
            lastAppliedRenderScale = 1.0f;

            applyVideoSettings(client);


            if (client.player != null && client.player.hurtTime > 0 && comboCount > 0) {
                comboCount = 0;
            }
            if (client.player != null && client.screen == null) {
                long now = System.currentTimeMillis();
                boolean attackDown = client.options.keyAttack.isDown();
                boolean useDown = client.options.keyUse.isDown();
                if (attackDown && !prevAttackDown) recordLeftClick(now);
                if (useDown && !prevUseDown) recordRightClick(now);
                prevAttackDown = attackDown;
                prevUseDown = useDown;
                trimLeftClicks(now);
                trimRightClicks(now);

                // ToggleSprint: always ON when enabled in Settings, respecting vanilla Sprint keybind
                if (config.toggleSprint) {
                    boolean vanillaForward = client.options.keyUp.isDown();
                    boolean canSprint = vanillaForward
                            && !client.player.isShiftKeyDown()
                            && !client.player.isUsingItem()
                            && !client.player.horizontalCollision
                            && !client.player.isPassenger()
                            && !client.player.hasEffect(MobEffects.BLINDNESS)
                            && (client.player.getFoodData().getFoodLevel() > 6 || client.player.isCreative());
                    if (canSprint) {
                        client.player.setSprinting(true);
                    }
                }
            } else {
                prevAttackDown = false;
                prevUseDown = false;
            }
        });
    }


        public static boolean isSmartZoomActive() {
        return config != null && config.zoomEnabled && config.smartZoom && zoomActive;
    }

    public static float getRenderScale() {
        return 1.0f;
    }

    public static String getRenderQualityLabel(int q) {
        switch (q) {
            case 1: return "720p (75%)";
            case 2: return "480p (50%)";
            case 3: return "360p (35%)";
            case 4: return "240p (25%)";
            case 5: return "Auto (Smart)";
            default: return "Native (100%)";
        }
    }

    public static int getRealBlitWidth(int fallback) {
        return (getRenderScale() < 0.99f && realFramebufferW > 0) ? realFramebufferW : fallback;
    }

    public static int getRealBlitHeight(int fallback) {
        return (getRenderScale() < 0.99f && realFramebufferH > 0) ? realFramebufferH : fallback;
    }

    /**
     * Clamps the frame limiter while the Minecraft window is not focused so the game stops
     * starving the CPU/GPU of other apps (browser, Discord, ...). Returns {@code limit} unchanged
     * while focused or when the idle cap is disabled.
     */
    public static int clampFpsLimit(int limit) {
        KpeConfig cfg = config;
        if (cfg == null || !cfg.fpsBoost || !cfg.fpsBoostIdleCap || limit <= 0) return limit;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc == null || mc.isWindowActive()) return limit;
        int cap = cfg.idleFpsCap;
        if (cap < 1) cap = 15;
        if (cap > 60) cap = 60;
        return Math.min(limit, cap);
    }

    private static void applyVideoSettings(net.minecraft.client.Minecraft client) {
        // The option ledger re-checks ~10 video options every client tick; 10 Hz still enforces
        // player overrides within 100 ms while halving main-thread option reads at 20 TPS.
        if ((clientTickId & 1) != 0) return;
        net.minecraft.client.Options o = client.options;
        boolean boost = config.fpsBoost;
        fpsBoostApplied = boost;

        boolean reload = videoLedger.apply("graphics", boost && config.fpsBoostFastGraphics ? GraphicsStatus.FAST : null,
                () -> o.graphicsMode, v -> o.graphicsMode = v, GraphicsStatus::valueOf);
        reload |= videoLedger.apply("ambientOcclusion", boost && config.fpsBoostFastLight ? AmbientOcclusionStatus.OFF : null,
                () -> o.ambientOcclusion, v -> o.ambientOcclusion = v, AmbientOcclusionStatus::valueOf);
        reload |= videoLedger.apply("biomeBlend", boost && config.fpsBoostBiomeBlend ? Integer.valueOf(0) : null,
                () -> o.biomeBlendRadius, v -> o.biomeBlendRadius = v, Integer::valueOf);

        Float off = boost && config.fpsBoostNoEffects ? Float.valueOf(0.0f) : null;
        videoLedger.apply("screenEffects", off, () -> o.screenEffectScale, v -> o.screenEffectScale = v, Float::valueOf);
        videoLedger.apply("fovEffects", off, () -> o.fovEffectScale, v -> o.fovEffectScale = v, Float::valueOf);
        videoLedger.apply("clouds", boost && config.fpsBoostNoClouds ? CloudStatus.OFF : null,
                () -> o.renderClouds, v -> o.renderClouds = v, CloudStatus::valueOf);
        videoLedger.apply("particles", boost && config.fpsBoostMinimalParticles && !config.particleMultiplier ? ParticleStatus.MINIMAL : null,
                () -> o.particles, v -> o.particles = v, ParticleStatus::valueOf);
        videoLedger.apply("entityShadows", boost && config.fpsBoostNoEntityShadows ? Boolean.FALSE : null,
                () -> o.entityShadows, v -> o.entityShadows = v, Boolean::valueOf);

        float ownEntity = videoLedger.original("entityDistance", o.entityDistanceScaling, Float::valueOf);
        float wantedEntity = Math.min(perfTier >= 2 ? 0.50f : 0.75f, ownEntity);
        videoLedger.apply("entityDistance", boost ? Float.valueOf(wantedEntity) : null,
                () -> o.entityDistanceScaling, v -> o.entityDistanceScaling = v, Float::valueOf);

        // Idle FPS cap: never rewrite the player's maxFps option. IdleFpsMixin clamps the real frame
        // limiter (Minecraft.getFramerateLimit) while the window is unfocused. Here we only restore
        // a framerateLimit an older build left overridden in the backup ledger.
        if (videoLedger.apply("framerateLimit", null,
                () -> o.framerateLimit, v -> o.framerateLimit = v, Integer::valueOf)
                && client.getWindow() != null) {
            client.getWindow().setFramerateLimit(o.framerateLimit);
        }

        if (videoLedger.changedByPlayer("renderDistance", o.renderDistance)) rdReduction = 0;
        int ownRd = videoLedger.original("renderDistance", o.renderDistance, Integer::valueOf);
        videoLedger.apply("renderDistance", rdReduction > 0 ? Integer.valueOf(Math.max(6, ownRd - rdReduction)) : null,
                () -> o.renderDistance, v -> o.renderDistance = v, Integer::valueOf);

        // Fullbright. A gamma of 16 with no backup was left behind by an older version.
        if (config.fullbright && o.gamma >= 16.0 && videoLedger.original("gamma", (Double) null, Double::valueOf) == null) {
            o.gamma = 1.0;
        }
        videoLedger.apply("gamma", config.fullbright ? Double.valueOf(16.0) : null,
                () -> o.gamma, v -> o.gamma = v, Double::valueOf);

        if (reload && client.levelRenderer != null) client.levelRenderer.allChanged();
    }

    private static void updateAdaptivePerfTier(net.minecraft.client.Minecraft client) {
        if (config == null || !config.fpsBoost || client.level == null || client.screen != null || !client.isWindowActive()) {
            perfTier = 0;
            perfCalmWindows = 0;
            perfLastFrameId = renderFrameId;
            perfLastSampleNanos = System.nanoTime();
            return;
        }
        if (clientTickId % 10 != 0) return;
        long now = System.nanoTime();
        if (perfLastSampleNanos == 0L) {
            perfLastSampleNanos = now;
            perfLastFrameId = renderFrameId;
            return;
        }
        long elapsed = now - perfLastSampleNanos;
        if (elapsed < 350_000_000L) return;
        int frames = renderFrameId - perfLastFrameId;
        perfLastSampleNanos = now;
        perfLastFrameId = renderFrameId;
        if (frames < 0) return;

        int instantFps = (int) Math.min(1000L, (frames * 1_000_000_000L) / elapsed);
        int prevSmoothed = smoothedFps;
        smoothedFps = (smoothedFps * 3 + instantFps) / 4;

        // Instant Frame-Spike Guard: react immediately to sudden >45% FPS drops or <22 FPS stutters
        boolean suddenSpike = instantFps < 22 || (prevSmoothed > 30 && instantFps * 100 < prevSmoothed * 55);
        if (suddenSpike && perfTier < 3) {
            perfTier++;
            perfCalmWindows = 0;
        } else if (smoothedFps < 20) {
            perfTier = 3;
            perfCalmWindows = 0;
        } else if (smoothedFps < 38) {
            if (perfTier == 3 && smoothedFps >= 26) {
                if (++perfCalmWindows >= 4) {
                    perfTier = 2;
                    perfCalmWindows = 0;
                }
            } else if (perfTier < 2) {
                perfTier = 2;
                perfCalmWindows = 0;
            } else {
                perfCalmWindows = 0;
            }
        } else if (smoothedFps < 58) {
            if (perfTier < 1) {
                perfTier = 1;
                perfCalmWindows = 0;
            } else if (perfTier >= 2 && smoothedFps >= 46) {
                if (++perfCalmWindows >= 4) {
                    perfTier--;
                    perfCalmWindows = 0;
                }
            } else {
                perfCalmWindows = 0;
            }
        } else {
            if (perfTier > 0 && smoothedFps >= 66) {
                if (++perfCalmWindows >= 4) {
                    perfTier--;
                    perfCalmWindows = 0;
                }
            } else {
                perfCalmWindows = 0;
            }
        }

        // Auto Far View: smooth hysteresis-based render distance scaling (6s cooldown prevents chunk thrashing)
        int ownRd = videoLedger.original("renderDistance", client.options.renderDistance, Integer::parseInt);
        if (config.fpsBoost && config.fpsBoostDynamicRd && ownRd > 6) {
            boolean cooldownReady = (now - rdLastAdjustNanos) >= 6_000_000_000L;
            if (smoothedFps < 18) {
                rdCalmWindows = 0;
                if (++rdLowWindows >= 4 && cooldownReady && ownRd - rdReduction > 6) {
                    rdReduction = Math.min(ownRd - 6, rdReduction + 2);
                    rdLowWindows = 0;
                    rdLastAdjustNanos = now;
                }
            } else if (smoothedFps >= 48 && rdReduction > 0) {
                rdLowWindows = 0;
                if (++rdCalmWindows >= 8 && cooldownReady) {
                    rdReduction--;
                    rdCalmWindows = 0;
                    rdLastAdjustNanos = now;
                }
            } else {
                rdLowWindows = 0;
                rdCalmWindows = 0;
            }
        } else {
            rdReduction = 0;
            rdLowWindows = 0;
            rdCalmWindows = 0;
        }

        // Auto (Smart) Render Quality: smoothly scales resolution under FPS pressure (5s cooldown prevents flicker)
        if (config.renderQuality == 5 && fpsBoostApplied) {
            boolean qCooldownReady = (now - autoQLastAdjustNanos) >= 5_000_000_000L;
            if (smoothedFps < 28) {
                autoQCalmWindows = 0;
                if (++autoQLowWindows >= 4 && qCooldownReady && autoQualityLevel < 3) {
                    autoQualityLevel++;
                    autoQLowWindows = 0;
                    autoQLastAdjustNanos = now;
                }
            } else if (smoothedFps >= 55 && autoQualityLevel > 0) {
                autoQLowWindows = 0;
                if (++autoQCalmWindows >= 8 && qCooldownReady) {
                    autoQualityLevel--;
                    autoQCalmWindows = 0;
                    autoQLastAdjustNanos = now;
                }
            } else {
                autoQLowWindows = 0;
                autoQCalmWindows = 0;
            }
        } else {
            autoQualityLevel = 0;
            autoQLowWindows = 0;
            autoQCalmWindows = 0;
        }
    }

    private static void recordLeftClick(long now) {
        LEFT_CLICK_TIMES[leftTail & CPS_BUF_MASK] = now;
        leftTail++;
        if (leftTail - leftHead > 64) leftHead = leftTail - 64;
    }

    private static void recordRightClick(long now) {
        RIGHT_CLICK_TIMES[rightTail & CPS_BUF_MASK] = now;
        rightTail++;
        if (rightTail - rightHead > 64) rightHead = rightTail - 64;
    }

    private static void trimLeftClicks(long now) {
        while (leftHead < leftTail && now - LEFT_CLICK_TIMES[leftHead & CPS_BUF_MASK] > 1000L) {
            leftHead++;
        }
    }

    private static void trimRightClicks(long now) {
        while (rightHead < rightTail && now - RIGHT_CLICK_TIMES[rightHead & CPS_BUF_MASK] > 1000L) {
            rightHead++;
        }
    }

    public static int getLeftCps() {
        trimLeftClicks(System.currentTimeMillis());
        return leftTail - leftHead;
    }

    public static void registerHit(net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.LivingEntity target) {
        long now = System.currentTimeMillis();
        if (now - lastHitTime > 4000L) {
            comboCount = 1;
        } else {
            comboCount++;
        }
        lastHitTime = now;
        if (player != null && target != null) {
            net.minecraft.world.phys.Vec3 eye = player.getEyePosition(1.0F);
            net.minecraft.world.phys.AABB box = target.getBoundingBox();
            double cx = Math.max(box.minX, Math.min(eye.x, box.maxX));
            double cy = Math.max(box.minY, Math.min(eye.y, box.maxY));
            double cz = Math.max(box.minZ, Math.min(eye.z, box.maxZ));
            double dx = eye.x - cx;
            double dy = eye.y - cy;
            double dz = eye.z - cz;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist >= 0.0 && dist <= 6.5) {
                lastReachBlocks = dist;
                lastReachTime = now;
            }
            lastCombatTarget = target;
            lastTargetHitTime = now;
        }
    }

    public static double getLastReach() {
        if (lastReachTime == 0L || System.currentTimeMillis() - lastReachTime > 3500L) {
            return -1.0;
        }
        return lastReachBlocks;
    }

    public static net.minecraft.world.entity.LivingEntity getCombatTarget() {
        net.minecraft.world.entity.LivingEntity t = lastCombatTarget;
        if (t == null || !t.isAlive() || System.currentTimeMillis() - lastTargetHitTime > 4000L) {
            lastCombatTarget = null;
            return null;
        }
        return t;
    }

    public static int getCombo() {
        if (comboCount > 0 && System.currentTimeMillis() - lastHitTime > 4000L) {
            comboCount = 0;
        }
        return comboCount;
    }

    public static boolean onZoomScroll(double verticalDelta) {
        if (!zoomActive || config == null || !config.zoomEnabled || verticalDelta == 0.0) {
            return false;
        }
        // Scroll up zooms closer (smaller FOV multiplier), scroll down zooms back out
        double factor = verticalDelta > 0 ? 0.85 : 1.18;
        dynamicZoomFactor = Math.max(0.06, Math.min(0.8, dynamicZoomFactor * factor));
        return true;
    }

    public static double getZoomMultiplier() {
        return config != null && config.zoomEnabled ? smoothZoom : 1.0;
    }

    public static int getRightCps() {
        trimRightClicks(System.currentTimeMillis());
        return rightTail - rightHead;
    }

    private static String uhcCustomCacheKey = null;
    private static Set<String> uhcCustomCache = new HashSet<String>();
    private static final IdentityHashMap<Item, Boolean> uhcItemResultCache = new IdentityHashMap<Item, Boolean>();

    public static String getItemRegistryId(Item item) {
        if (item == null) return "";
        ResourceLocation id = Registry.ITEM.getKey(item);
        if (id == null) return "";
        return "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
    }

    private static boolean matchesCustomUhcItem(Item item) {
        String raw = config != null && config.uhcCustomItems != null ? config.uhcCustomItems : "";
        if (!raw.equals(uhcCustomCacheKey)) {
            Set<String> parsed = new HashSet<String>();
            if (!raw.trim().isEmpty()) {
                for (String token : raw.split("[,;\\s]+")) {
                    String t = token.trim().toLowerCase(Locale.ROOT);
                    if (t.isEmpty()) continue;
                    parsed.add(t);
                    if (t.startsWith("minecraft:")) parsed.add(t.substring("minecraft:".length()));
                }
            }
            uhcCustomCache = parsed;
            uhcItemResultCache.clear();
            uhcCustomCacheKey = raw;
        }
        if (uhcCustomCache.isEmpty()) return false;
        Boolean cached = uhcItemResultCache.get(item);
        if (cached != null) return cached.booleanValue();
        ResourceLocation id = Registry.ITEM.getKey(item);
        boolean res = false;
        if (id != null) {
            String path = id.getPath().toLowerCase(Locale.ROOT);
            String full = id.toString().toLowerCase(Locale.ROOT);
            res = uhcCustomCache.contains(path) || uhcCustomCache.contains(full);
        }
        uhcItemResultCache.put(item, Boolean.valueOf(res));
        return res;
    }

    public static float getUhcItemScale(ItemStack stack) {
        if (config == null || !config.uhcOverlay || stack == null || stack.isEmpty()) return 1.0F;
        if (config.uhcAllItems) return Math.max(1.0F, Math.min(4.0F, config.uhcScale));
        Item item = stack.getItem();
        boolean match = false;
        if (config.uhcApplesHeads && (item == Items.GOLDEN_APPLE || item == Items.ENCHANTED_GOLDEN_APPLE
                || item == Items.APPLE || item == Items.PLAYER_HEAD)) {
            match = true;
        }
        if (!match && config.uhcGoldDiamonds && (item == Items.GOLD_INGOT || item == Items.GOLD_NUGGET
                || item == Items.GOLD_ORE || item == Items.NETHER_GOLD_ORE
                || item == Items.DIAMOND || item == Items.DIAMOND_ORE)) {
            match = true;
        }
        if (!match && config.uhcOresExtra && (item == Items.IRON_INGOT || item == Items.IRON_NUGGET
                || item == Items.IRON_ORE || item == Items.EMERALD || item == Items.EMERALD_ORE
                || item == Items.LAPIS_LAZULI || item == Items.LAPIS_ORE || item == Items.COAL
                || item == Items.COAL_ORE || item == Items.QUARTZ || item == Items.NETHER_QUARTZ_ORE
                || item == Items.ANCIENT_DEBRIS || item == Items.NETHERITE_SCRAP || item == Items.NETHERITE_INGOT)) {
            match = true;
        }
        if (!match && config.uhcPvpGear && (item == Items.ENDER_PEARL || item == Items.TOTEM_OF_UNDYING
                || item == Items.ENCHANTED_BOOK || item == Items.EXPERIENCE_BOTTLE
                || item == Items.POTION || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION
                || item == Items.COBWEB || item == Items.LAVA_BUCKET || item == Items.WATER_BUCKET
                || item == Items.BOW || item == Items.CROSSBOW || item == Items.ARROW || item == Items.SPECTRAL_ARROW
                || item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD
                || item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE || item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS
                || item == Items.NETHERITE_HELMET || item == Items.NETHERITE_CHESTPLATE || item == Items.NETHERITE_LEGGINGS || item == Items.NETHERITE_BOOTS)) {
            match = true;
        }
        if (!match && matchesCustomUhcItem(item)) {
            match = true;
        }
        if (!match) return 1.0F;
        return Math.max(1.0F, Math.min(4.0F, config.uhcScale));
    }

    public static int getKeystrokesColorRgb(int offsetX) {
        if (config == null) return 0xFF3B82F6;
        if (config.keystrokesRainbow) {
            float hue = (float) (((System.currentTimeMillis() * 0.00028 + offsetX * 0.0025) % 1.0 + 1.0) % 1.0);
            return hsvToRgb(hue, 0.85f, 1.0f);
        }
        return config.keystrokesColor | 0xFF000000;
    }

    public static int getBlockOutlineRgb() {
        if (config == null) return 0xFF3B82F6;
        if (config.blockOutlineRainbow) {
            float speed = Math.max(0.25f, Math.min(3.0f, config.blockOutlineRainbowSpeed));
            float hue = (float) (((System.currentTimeMillis() * 0.00025 * speed) % 1.0 + 1.0) % 1.0);
            return hsvToRgb(hue, 0.85f, 1.0f);
        }
        return config.blockOutlineColor | 0xFF000000;
    }

    public static int getBlockOutlineArgb() {
        int rgb = getBlockOutlineRgb() & 0x00FFFFFF;
        float a = config != null ? Math.max(0.20f, Math.min(1.0f, config.blockOutlineAlpha)) : 0.90f;
        int alpha = Math.max(0, Math.min(255, Math.round(a * 255.0f)));
        return (alpha << 24) | rgb;
    }

    private static int hsvToRgb(float h, float s, float v) {
        float hh = (h - (float) Math.floor(h)) * 6.0f;
        int i = (int) hh;
        float f = hh - i;
        float p = v * (1.0f - s);
        float q = v * (1.0f - f * s);
        float t = v * (1.0f - (1.0f - f) * s);
        float r, g, b;
        switch (i % 6) {
            case 0: r = v; g = t; b = p; break;
            case 1: r = q; g = v; b = p; break;
            case 2: r = p; g = v; b = t; break;
            case 3: r = p; g = q; b = v; break;
            case 4: r = t; g = p; b = v; break;
            default: r = v; g = p; b = q; break;
        }
        int ri = Math.max(0, Math.min(255, Math.round(r * 255.0f)));
        int gi = Math.max(0, Math.min(255, Math.round(g * 255.0f)));
        int bi = Math.max(0, Math.min(255, Math.round(b * 255.0f)));
        return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
    }
}
