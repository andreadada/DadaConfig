package me.mrbast.dadaconfig.logic;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class LegacyConfigApiTest {
    @Test void missingOptionalEnumDoesNotPreventConfigInitialization() {
        Map<Class<?>, ConfigurationReader<?>> registry = new HashMap<>();
        assertFalse(ConfigSection.registerOptionalEnum(registry, "org.bukkit.NoSuchParticleType", getClass().getClassLoader()));
        assertTrue(registry.isEmpty());
        ConfigSection section = new ConfigSection();
        section.set("number", 7);
        assertEquals(7, section.readInt("number").get());
    }

    @Test void realParticleEnumRemainsReadableWhenPresent() {
        ConfigSection section = new ConfigSection();
        org.bukkit.Particle particle = org.bukkit.Particle.values()[0];
        section.set("particle", particle.name());
        assertEquals(particle, section.read(org.bukkit.Particle.class, "particle").get());
        section.set("particle", "NOT_A_REAL_PARTICLE");
        assertFalse(section.read(org.bukkit.Particle.class, "particle").isPresent());
    }

    @Test void nestedTypedReadsUseUnderlyingSectionAndDefaults() {
        YamlConfiguration yaml = new YamlConfiguration();
        IncConfigSection section = new IncConfigSection(yaml.createSection("nested"));
        Location location = new Location(null, 1, 2, 3);
        section.set("location", location);
        section.set("text", "value");
        assertSame(location, section.getLocation("location"));
        assertEquals("value", section.getObject("text", String.class));
        assertEquals(Integer.valueOf(9), section.getObject("text", Integer.class, 9));
        assertSame(location, section.getSerializable("location", Location.class));
        assertSame(location, section.getLocation("absent", location));
    }
}
