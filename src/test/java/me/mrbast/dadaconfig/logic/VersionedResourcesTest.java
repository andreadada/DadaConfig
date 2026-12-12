package me.mrbast.dadaconfig.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class VersionedResourcesTest {
    @TempDir Path temp;

    private Path archive(Map<String, String> entries) throws IOException {
        Path jar = temp.resolve("defaults.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                out.putNextEntry(new JarEntry(entry.getKey()));
                out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return jar;
    }

    private Path archive() throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        // Deliberately omit directory entries and put model before its metadata.
        entries.put("blockdisplay/newer/generator.json", "modern");
        entries.put("blockdisplay/older/generator.json", "legacy");
        entries.put("blockdisplay/newer/config.properties", "pattern=26[.](1|2|3)([.].*)?");
        entries.put("blockdisplay/older/config.properties", "pattern=1[.]18[.].*");
        entries.put("blockdisplay/common.json", "common");
        return archive(entries);
    }

    private Collection<File> extract(Path jar, String version) throws IOException {
        return VersionedResources.extract("blockdisplay", jar.toFile(), temp.resolve("data").toFile(), version);
    }

    private Path model() { return temp.resolve("data/blockdisplay/generator.json"); }
    private String read(Path p) throws IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    @Test void selectsModernGroupWithoutDirectoryEntries() throws IOException {
        Collection<File> files = extract(archive(), "26.3.build.258-stable");
        assertEquals("modern", read(model()));
        assertEquals(2, files.size());
        assertFalse(Files.exists(model().getParent().resolve("config.properties")));
    }

    @Test void selectsLegacyGroup() throws IOException {
        extract(archive(), "1.18.2-R0.1-SNAPSHOT");
        assertEquals("legacy", read(model()));
    }

    @Test void reloadNeverOverwritesCustomizedFlattenedFile() throws IOException {
        Path jar = archive();
        extract(jar, "26.3");
        Files.write(model(), "custom".getBytes(StandardCharsets.UTF_8));
        Collection<File> files = extract(jar, "26.3");
        assertEquals("custom", read(model()));
        assertTrue(files.contains(model().toFile()));
        assertEquals(2, files.size());
    }

    @Test void existingWrongVersionDirectoryDoesNotBypassPattern() throws IOException {
        Path jar = archive();
        Path old = model().getParent().resolve("older/generator.json");
        Files.createDirectories(old.getParent());
        Files.write(old, "old user config".getBytes(StandardCharsets.UTF_8));
        Collection<File> files = extract(jar, "26.3");
        assertEquals("modern", read(model()));
        assertFalse(files.contains(old.toFile()));
        assertEquals("old user config", read(old));
    }

    @Test void existingMatchingNestedFileIsPreserved() throws IOException {
        Path jar = archive();
        Path nested = model().getParent().resolve("newer/generator.json");
        Files.createDirectories(nested.getParent());
        Files.write(nested, "nested custom".getBytes(StandardCharsets.UTF_8));
        Collection<File> files = extract(jar, "26.3");
        assertTrue(files.contains(nested.toFile()));
        assertFalse(Files.exists(model()));
        assertEquals("nested custom", read(nested));
    }

    @Test void unknownVersionExtractsOnlyUngroupedDefaults() throws IOException {
        assertEquals(1, extract(archive(), "26.4").size());
        assertFalse(Files.exists(model()));
    }

    @Test void nestedGroupsMustAlsoMatchAndDuplicateDestinationsAreUnique() throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put("blockdisplay/group/config.properties", "pattern=26[.]3");
        entries.put("blockdisplay/group/nested/config.properties", "pattern=26[.]2");
        entries.put("blockdisplay/group/nested/invalid.json", "invalid");
        entries.put("blockdisplay/group/generator.json", "grouped");
        entries.put("blockdisplay/generator.json", "direct");
        assertEquals(1, extract(archive(entries), "26.3").size());
        assertEquals("direct", read(model()));
        assertFalse(Files.exists(model().getParent().resolve("invalid.json")));
    }

    @Test void listingExcludesIncompatibleGroupsButKeepsCustomFiles() throws IOException {
        Path jar = archive();
        Path root = model().getParent();
        Path old = root.resolve("older/generator.json");
        Path active = root.resolve("newer/custom.json");
        Path custom = root.resolve("my_models/extra.json");
        for (Path file : new Path[]{old, active, custom, model()}) {
            Files.createDirectories(file.getParent());
            Files.write(file, "user".getBytes(StandardCharsets.UTF_8));
        }
        Collection<File> selected = VersionedResources.listApplicable(
                "blockdisplay", jar.toFile(), temp.resolve("data").toFile(), "26.3");
        assertTrue(selected.contains(active.toFile()));
        assertTrue(selected.contains(custom.toFile()));
        assertTrue(selected.contains(model().toFile()));
        assertFalse(selected.contains(old.toFile()));
        assertTrue(Files.exists(old));
        assertEquals(model().toFile(), selected.iterator().next());
    }

    @Test void listingFiltersNestedGroupsEvenWhenAlreadyExtracted() throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put("blockdisplay/group/config.properties", "pattern=26[.]3");
        entries.put("blockdisplay/group/nested/config.properties", "pattern=26[.]2");
        Path jar = archive(entries);
        Path nested = model().getParent().resolve("group/nested/custom.json");
        Files.createDirectories(nested.getParent());
        Files.write(nested, "custom".getBytes(StandardCharsets.UTF_8));
        assertTrue(VersionedResources.listApplicable("blockdisplay", jar.toFile(),
                temp.resolve("data").toFile(), "26.3").isEmpty());
        assertTrue(Files.exists(nested));
    }
}
