package me.mrbast.dadaconfig.logic;

import me.mrbast.dadaconfig.version.Version;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;

public abstract class VersionableConfig extends Config {
    /**
     * List existing files in the active version groups, including custom ungrouped files.
     * Flat files precede nested files; incompatible groups are never removed from disk.
     */
    public Collection<File> getApplicableFiles(String filePath) {
        try {
            File archive = new File(getClass().getProtectionDomain().getCodeSource().getLocation().toURI());
            return VersionedResources.listApplicable(filePath, archive,
                    Version.getPlugin().getDataFolder(), Bukkit.getServer().getBukkitVersion());
        } catch (IOException | java.net.URISyntaxException e) {
            Bukkit.getLogger().warning("Could not list versioned files for " + filePath + ": " + e);
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<File> getDefaultFiles(String filePath, File jarFile) {
        try {
            return VersionedResources.extract(filePath, jarFile,
                    Version.getPlugin().getDataFolder(), Bukkit.getServer().getBukkitVersion());
        } catch (IOException e) {
            Bukkit.getLogger().warning("Could not extract versioned defaults for " + filePath + ": " + e);
            return Collections.emptyList();
        }
    }
}
