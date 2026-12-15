package me.mrbast.dadaconfig.version;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.logging.Logger;

public abstract class Version {

    private static Plugin plugin;
    private static Logger LOGGER;
    private static Version instance;

    public static Version getInstance() {
        return instance;
    }

    static boolean supportsComments(Class<?> section) {
        try {
            section.getMethod("getComments", String.class);
            section.getMethod("getInlineComments", String.class);
            section.getMethod("setComments", String.class, List.class);
            section.getMethod("setInlineComments", String.class, List.class);
            return true;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return false;
        }
    }

    public static Plugin getPlugin(){
        return plugin;
    }
    public static void prepare(Plugin plugin) throws RuntimeException{

        Version.plugin = plugin;
        LOGGER = plugin.getLogger();
        instance = supportsComments(ConfigurationSection.class) ? new VersionLatest() : new VersionDefault();
    }

    public abstract List<String> getComments(ConfigurationSection configSection, @NotNull String path);
    public abstract List<String> getInlineComments(ConfigurationSection configSection, @NotNull String path);
    public abstract void setComments(ConfigurationSection configSection, @NotNull String path, List<String> list);
    public abstract void setInlineComments(ConfigurationSection configSection, @NotNull String path, @Nullable List<String> comments);



}