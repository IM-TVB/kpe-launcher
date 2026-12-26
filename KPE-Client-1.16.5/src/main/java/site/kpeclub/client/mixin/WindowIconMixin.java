package site.kpeclub.client.mixin;

import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Mixin(Window.class)
public class WindowIconMixin {
    @Unique
    private static final String[] KPE_ICON_PATHS = {
        "/assets/kpeclient/icon_16.png",
        "/assets/kpeclient/icon_32.png",
        "/assets/kpeclient/icon_64.png",
        "/assets/kpeclient/icon.png"
    };

    @Inject(method = "setIcon", at = @At("TAIL"))
    private void kpe$setWindowIcon(CallbackInfo ci) {
        kpe$applyKpeIcon(((Window) (Object) this).getWindow());
    }

    @Unique
    private static void kpe$applyKpeIcon(long windowHandle) {
        if (windowHandle == 0L) {
            return;
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("mac")) {
            return;
        }

        List<ByteBuffer> pixelBuffers = new ArrayList<>();
        List<Integer> widths = new ArrayList<>();
        List<Integer> heights = new ArrayList<>();
        GLFWImage.Buffer iconBuffer = null;

        try {
            for (String path : KPE_ICON_PATHS) {
                byte[] bytes = kpe$readResource(path);
                if (bytes == null || bytes.length == 0) {
                    continue;
                }
                ByteBuffer encoded = MemoryUtil.memAlloc(bytes.length);
                try {
                    encoded.put(bytes);
                    encoded.flip();
                    try (MemoryStack stack = MemoryStack.stackPush()) {
                        IntBuffer w = stack.mallocInt(1);
                        IntBuffer h = stack.mallocInt(1);
                        IntBuffer comp = stack.mallocInt(1);
                        ByteBuffer pixels = STBImage.stbi_load_from_memory(encoded, w, h, comp, 4);
                        if (pixels != null) {
                            pixelBuffers.add(pixels);
                            widths.add(w.get(0));
                            heights.add(h.get(0));
                        }
                    }
                } finally {
                    MemoryUtil.memFree(encoded);
                }
            }

            if (pixelBuffers.isEmpty()) {
                return;
            }

            iconBuffer = GLFWImage.malloc(pixelBuffers.size());
            for (int i = 0; i < pixelBuffers.size(); i++) {
                iconBuffer.position(i);
                iconBuffer.width(widths.get(i));
                iconBuffer.height(heights.get(i));
                iconBuffer.pixels(pixelBuffers.get(i));
            }
            iconBuffer.position(0);
            GLFW.glfwSetWindowIcon(windowHandle, iconBuffer);
        } catch (Throwable ignored) {
            // Never fail startup on unsupported platforms/windowing backends.
        } finally {
            if (iconBuffer != null) {
                iconBuffer.free();
            }
            for (ByteBuffer pixels : pixelBuffers) {
                STBImage.stbi_image_free(pixels);
            }
        }
    }

    @Unique
    private static byte[] kpe$readResource(String path) {
        try (InputStream in = WindowIconMixin.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
