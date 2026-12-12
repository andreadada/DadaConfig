package me.mrbast.dadaconfig.logic;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.PatternSyntaxException;

/** Version selection uses the archive's config.properties, never extracted directory state. */
final class VersionedResources {
    private VersionedResources() {}

    static Collection<File> extract(String filePath, File archive, File dataFolder, String version)
            throws IOException {
        Set<File> selected = new LinkedHashSet<>();
        if (!archive.isFile()) return selected;
        Path data = dataFolder.toPath().toAbsolutePath().normalize();
        Path root = data.resolve(filePath).normalize();
        if (!root.startsWith(data) || root.equals(data)) {
            throw new IOException("Invalid resource directory: " + filePath);
        }
        String prefix = filePath + "/";
        try (JarFile jar = new JarFile(archive)) {
            List<JarEntry> entries = new ArrayList<>(Collections.list(jar.entries()));
            // Stable ordering, with ungrouped defaults before grouped defaults.
            entries.sort(Comparator.comparingInt((JarEntry e) -> e.getName().split("/").length)
                    .thenComparing(JarEntry::getName));
            Map<String, Boolean> groupMatches = new HashMap<>();
            Set<Path> destinations = new LinkedHashSet<>();
            for (JarEntry entry : entries) {
                String name = entry.getName();
                if (entry.isDirectory() || !name.startsWith(prefix)
                        || name.endsWith("/config.properties")) continue;
                String relative = name.substring(prefix.length());
                if (relative.isEmpty() || relative.contains("\\")
                        || relative.startsWith("/") || relative.contains(":")) continue;
                Path original = root.resolve(relative).normalize();
                if (!original.startsWith(root) || original.equals(root)) continue;
                // All ancestor groups must match, even if a directory already exists on disk
                // or the archive does not contain explicit directory entries.
                boolean valid = true;
                String parent = name.substring(0, name.lastIndexOf('/') + 1);
                while (parent.startsWith(prefix)) {
                    Boolean matches = groupMatches.get(parent);
                    if (matches == null) {
                        matches = matches(jar, parent, version);
                        groupMatches.put(parent, matches);
                    }
                    if (!matches) { valid = false; break; }
                    if (parent.equals(prefix)) break;
                    parent = parent.substring(0, parent.lastIndexOf('/', parent.length() - 2) + 1);
                }
                if (!valid) continue;
                Path destination = root.resolve(original.getFileName());
                if (!destinations.add(destination)) continue;
                // Existing flattened files are authoritative; retain legacy nested files too.
                if (Files.exists(destination)) {
                    if (Files.isRegularFile(destination)) selected.add(destination.toFile());
                    continue;
                }
                if (Files.isRegularFile(original)) {
                    selected.add(original.toFile());
                    continue;
                }
                Files.createDirectories(root);
                Path temporary = Files.createTempFile(root, ".dadaconfig-", ".tmp");
                try {
                    try (InputStream input = jar.getInputStream(entry)) {
                        Files.copy(input, temporary, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                    try {
                        // No REPLACE_EXISTING: a file created concurrently must be preserved.
                        Files.move(temporary, destination);
                    } catch (FileAlreadyExistsException ignored) {
                        // The existing file wins.
                    }
                } finally {
                    Files.deleteIfExists(temporary);
                }
                if (Files.isRegularFile(destination)) selected.add(destination.toFile());
            }
        }
        return selected;
    }

    private static boolean matches(JarFile jar, String directory, String version) throws IOException {
        JarEntry config = jar.getJarEntry(directory + "config.properties");
        if (config == null) return true;
        Properties properties = new Properties();
        try (InputStream input = jar.getInputStream(config)) {
            properties.load(input);
        }
        String pattern = properties.getProperty("pattern");
        if (pattern == null) return true;
        try {
            return version != null && version.matches(pattern);
        } catch (PatternSyntaxException invalidPattern) {
            return false;
        }
    }
}
