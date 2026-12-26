package site.kpeclub.launcher.util;

import java.io.InputStream;
import java.net.URI;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

/**
 * Build-time configuration. Values come from kpe-config.properties, which installer/load-config.ps1
 * generates from your .env file before Maven runs. They are baked into the launcher and can NOT be
 * changed by a player at runtime (so nobody can redirect updates by editing a file).
 * Missing or invalid values fall back to the safe defaults below.
 */
public final class AppConfig {

    private static final String DEFAULT_WEBSITE = "https://kpeclub.site";
    private static final String DEFAULT_EXTRA_UPDATE_HOSTS = "kpeclub.com";

    private static final Properties P = load();

    /** Your website (shown in messages). KPE_WEBSITE_URL */
    public static final String WEBSITE_URL = httpsUrl("KPE_WEBSITE_URL", DEFAULT_WEBSITE);

    /** Where the launcher checks for updates. KPE_UPDATE_MANIFEST_URL */
    public static final String UPDATE_MANIFEST_URL =
            httpsUrl("KPE_UPDATE_MANIFEST_URL", WEBSITE_URL + "/launcher/version.json");

    /** Optional publisher certificate thumbprint (40 hex chars). KPE_SIGNING_THUMBPRINT. Empty = not set. */
    public static final String SIGNING_THUMBPRINT = thumbprint(P.getProperty("KPE_SIGNING_THUMBPRINT"));

    private static final Set<String> TRUSTED_UPDATE_DOMAINS = buildTrustedUpdateDomains();

    private AppConfig() {}

    /** True if the host is one of the trusted update domains (or a subdomain of one). */
    public static boolean isTrustedUpdateHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        for (String d : TRUSTED_UPDATE_DOMAINS) {
            if (h.equals(d) || h.endsWith("." + d)) return true;
        }
        return false;
    }

    private static Properties load() {
        Properties p = new Properties();
        try (InputStream in = AppConfig.class.getResourceAsStream("/kpe-config.properties")) {
            if (in != null) p.load(in);
        } catch (Exception ignored) {
            // use defaults
        }
        return p;
    }

    private static String httpsUrl(String key, String fallback) {
        String v = P.getProperty(key);
        if (v == null || v.isBlank()) return fallback;
        try {
            URI u = URI.create(v.trim());
            if ("https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null) {
                String s = v.trim();
                while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
                return s;
            }
        } catch (Exception ignored) {
            // fall through
        }
        return fallback;
    }

    private static String thumbprint(String v) {
        if (v == null) return "";
        String t = v.replace(" ", "").toUpperCase(Locale.ROOT);
        return t.matches("[0-9A-F]{40}") ? t : "";
    }

    private static Set<String> buildTrustedUpdateDomains() {
        Set<String> out = new LinkedHashSet<>();
        addHostOf(out, WEBSITE_URL);
        addHostOf(out, UPDATE_MANIFEST_URL);
        String extra = P.getProperty("KPE_UPDATE_HOSTS");
        if (extra == null) extra = DEFAULT_EXTRA_UPDATE_HOSTS;
        for (String part : extra.split(",")) {
            String d = part.trim().toLowerCase(Locale.ROOT);
            if (d.matches("[a-z0-9]([a-z0-9.-]*[a-z0-9])?") && d.contains(".")) out.add(d);
        }
        return Set.copyOf(out);
    }

    private static void addHostOf(Set<String> out, String url) {
        try {
            String h = URI.create(url).getHost();
            if (h != null) out.add(h.toLowerCase(Locale.ROOT));
        } catch (Exception ignored) {
            // ignore
        }
    }
}
