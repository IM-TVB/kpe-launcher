package site.kpeclub.launcher.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Fixes the Minecraft 1.16.4 / 1.16.5 offline-account multiplayer bug by upgrading the
 * bundled official authlib from 2.1.28 to 2.3.31.
 *
 * <p>Minecraft 1.16.5 ships with {@code com.mojang:authlib:2.1.28}, whose legacy session
 * check treats offline/cracked logins as multiplayer-disabled (the Multiplayer button is
 * greyed out and chat cannot be used). Mojang's own {@code authlib-2.3.31.jar} from
 * {@code libraries.minecraft.net} removes that faulty check while remaining fully compatible
 * with 1.16.5's authentication flow. Only the library version is upgraded — no authentication
 * or server-side check is bypassed.
 */
public final class AuthlibCompat {

    private static final String OLD_NAME = "com.mojang:authlib:2.1.28";
    private static final String NEW_NAME = "com.mojang:authlib:2.3.31";
    private static final String NEW_PATH = "com/mojang/authlib/2.3.31/authlib-2.3.31.jar";
    private static final String NEW_SHA1 = "bbd00ca33b052f73a6312254780fc580d2da3535";
    private static final long NEW_SIZE = 87662L;
    private static final String NEW_URL = "https://libraries.minecraft.net/" + NEW_PATH;

    private AuthlibCompat() {}

    /** Path of the upgraded authlib jar inside the launcher's libraries directory. */
    public static Path patchedJarPath() {
        return Safe.resolveInside(LauncherConfig.LIBRARIES_DIR, NEW_PATH);
    }

    /**
     * Patches {@code com.mojang:authlib:2.1.28} to {@code 2.3.31} in the version's library
     * list (in place, in memory). Safe to call on both vanilla and inherited loader JSONs.
     *
     * @return true if a library entry was upgraded.
     */
    public static boolean patchVersionLibraries(JsonObject versionJson) {
        if (versionJson == null || !versionJson.has("libraries")) return false;
        JsonElement libsEl = versionJson.get("libraries");
        if (libsEl == null || !libsEl.isJsonArray()) return false;
        JsonArray libs = libsEl.getAsJsonArray();
        boolean changed = false;
        for (JsonElement el : libs) {
            if (el == null || !el.isJsonObject()) continue;
            JsonObject lib = el.getAsJsonObject();
            String name = lib.has("name") && lib.get("name").isJsonPrimitive()
                    ? lib.get("name").getAsString() : null;
            if (!OLD_NAME.equals(name)) continue;
            lib.addProperty("name", NEW_NAME);
            JsonObject downloads = (lib.has("downloads") && lib.get("downloads").isJsonObject())
                    ? lib.getAsJsonObject("downloads") : new JsonObject();
            if (!lib.has("downloads")) lib.add("downloads", downloads);
            JsonObject artifact = (downloads.has("artifact") && downloads.get("artifact").isJsonObject())
                    ? downloads.getAsJsonObject("artifact") : new JsonObject();
            if (!downloads.has("artifact")) downloads.add("artifact", artifact);
            artifact.addProperty("path", NEW_PATH);
            artifact.addProperty("url", NEW_URL);
            artifact.addProperty("sha1", NEW_SHA1);
            artifact.addProperty("size", NEW_SIZE);
            changed = true;
        }
        return changed;
    }

    /** Ensures the pinned, SHA-1-verified authlib 2.3.31 jar is present before launch. */
    public static void ensurePatchedAuthlibDownloaded() throws IOException, InterruptedException {
        FileDownloader.fetch(NEW_URL, patchedJarPath(), NEW_SHA1, NEW_SIZE, Safe::requireTrustedGameUrl);
    }
}
