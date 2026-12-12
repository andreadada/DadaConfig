package me.mrbast.dadaconfig.logic;

import me.mrbast.dadaconfig.version.Version;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;

public abstract class VersionableConfig extends Config {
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
