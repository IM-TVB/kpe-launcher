package site.kpeclub.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Temporary overrides of the player's video settings. An option is written only when the value we
 * want changes, the original is saved to disk first, and a value the player changes is left alone.
 */
final class KpeOptionLedger {
    private static final class Entry {
        String original;
        String requested;
        String applied;
        final Set<String> written = new LinkedHashSet<>();
    }

    private final Path file;
    private final Map<String, Entry> entries = new HashMap<>();
    /** Entries loaded from the last session and not yet compared with what options.txt really holds. */
    private final Set<String> unverified = new HashSet<>();

    KpeOptionLedger(Path file) {
        this.file = file;
        load();
    }

    /**
     * @param target value to hold, or null to give the option back to the player
     * @return true if the option was written
     */
    <T> boolean apply(String key, T target, Supplier<T> get, Consumer<T> set, Function<String, T> parse) {
        String current = text(get.get());
        Entry e = entries.get(key);
        if (e != null && unverified.remove(key)) {
            if (current.equals(e.original) && !current.equals(e.applied)) {
                entries.remove(key); // our value never reached options.txt
                save();
                e = null;
            } else if (e.written.contains(current)) {
                e.applied = current; // options.txt holds an earlier value of ours
            }
        }

        if (target == null) {
            if (e == null) return false;
            boolean wrote = false;
            if (current.equals(e.applied) && !current.equals(e.original)) {
                try {
                    set.accept(parse.apply(e.original));
                    wrote = true;
                } catch (IllegalArgumentException ignored) {
                    // unreadable backup: keep the current value
                }
            }
            entries.remove(key);
            save();
            return wrote;
        }

        String wanted = text(target);
        boolean ours;
        if (e == null) {
            e = new Entry();
            e.original = current;
            entries.put(key, e);
            ours = true;
        } else if (wanted.equals(e.requested)) {
            return false;
        } else {
            ours = current.equals(e.applied);
        }
        e.requested = wanted;
        if (!ours) {
            save();
            return false;
        }
        e.applied = wanted;
        e.written.add(wanted);
        save(); // before touching the option, so a crash cannot lose the original
        boolean wrote = !current.equals(wanted);
        if (wrote) set.accept(target);
        e.applied = text(get.get()); // the game may clamp or reject a value
        e.written.add(e.applied);
        save();
        return wrote;
    }

    /** The player's own value: the saved original if we are overriding, otherwise the current one. */
    <T> T original(String key, T current, Function<String, T> parse) {
        Entry e = entries.get(key);
        return e == null ? current : parse.apply(e.original);
    }

    boolean changedByPlayer(String key, Object current) {
        Entry e = entries.get(key);
        return e != null && !unverified.contains(key) && !Objects.equals(e.applied, text(current));
    }

    private static String text(Object value) {
        return value instanceof Enum ? ((Enum<?>) value).name() : String.valueOf(value);
    }

    private void load() {
        if (!Files.isRegularFile(file)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        } catch (IOException | IllegalArgumentException ex) {
            return;
        }
        for (String name : p.stringPropertyNames()) {
            if (!name.endsWith(".original")) continue;
            String key = name.substring(0, name.length() - ".original".length());
            Entry e = new Entry();
            e.original = p.getProperty(name);
            e.requested = p.getProperty(key + ".requested", "");
            e.applied = p.getProperty(key + ".applied", "");
            e.written.addAll(Arrays.asList(p.getProperty(key + ".written", "").split(",")));
            entries.put(key, e);
            unverified.add(key);
        }
    }

    private void save() {
        Properties p = new Properties();
        for (Map.Entry<String, Entry> en : entries.entrySet()) {
            Entry e = en.getValue();
            p.setProperty(en.getKey() + ".original", e.original);
            p.setProperty(en.getKey() + ".requested", e.requested);
            p.setProperty(en.getKey() + ".applied", e.applied);
            p.setProperty(en.getKey() + ".written", String.join(",", e.written));
        }
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                p.store(out, "KPE Client: your video settings from before FPS Boost / Fullbright");
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            System.err.println("[KPE Client] Could not save video setting backup: " + ex.getMessage());
        }
    }
}
