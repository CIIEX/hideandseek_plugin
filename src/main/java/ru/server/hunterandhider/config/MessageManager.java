package ru.server.hunterandhider.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.server.hunterandhider.HunterAndHider;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads localized messages from messages.yml.
 * The section selected by settings.language is used; the "en" section acts
 * as a fallback for missing keys.
 */
public final class MessageManager {

    private final HunterAndHider plugin;
    private final Map<String, String> messages = new HashMap<>();
    private String prefix = "";
    private String language = "ru";

    public MessageManager(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        language = plugin.getConfigManager() != null ? plugin.getConfigManager().getLanguage() : "ru";
        messages.clear();

        ConfigurationSection fallback = yaml.getConfigurationSection("en");
        if (fallback != null) {
            flatten(fallback, "");
        }
        ConfigurationSection selected = yaml.getConfigurationSection(language);
        if (selected == null) {
            plugin.getLogger().warning("messages.yml: missing language section '" + language
                    + "'. Falling back to 'en'.");
            language = "en";
        } else {
            flatten(selected, "");
        }

        String rawPrefix = messages.getOrDefault("prefix", "");
        prefix = ChatColor.translateAlternateColorCodes('&', rawPrefix);
        plugin.getLogger().info("Messages loaded (language: " + language + ", keys: " + messages.size() + ").");
    }

    private void flatten(ConfigurationSection section, String prefix) {
        for (String key : section.getKeys(false)) {
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            if (section.isConfigurationSection(key)) {
                ConfigurationSection child = section.getConfigurationSection(key);
                if (child != null) {
                    flatten(child, path);
                }
            } else {
                String value = section.getString(key);
                if (value != null) {
                    messages.put(path, value);
                }
            }
        }
    }

    public String raw(String key) {
        return messages.getOrDefault(key, key);
    }

    /**
     * Returns a colored message without the plugin prefix.
     * Placeholders are passed as key/value pairs.
     */
    public String plain(String key, String... replacements) {
        String message = ChatColor.translateAlternateColorCodes('&', raw(key));
        return applyReplacements(message, replacements);
    }

    /**
     * Returns a colored message with the plugin prefix.
     */
    public String msg(String key, String... replacements) {
        return prefix + plain(key, replacements);
    }

    public void send(CommandSender sender, String key, String... replacements) {
        sender.sendMessage(msg(key, replacements));
    }

    public Component fromLegacy(String legacyText) {
        return LegacyComponentSerializer.legacySection().deserialize(legacyText);
    }

    public Component component(String key, String... replacements) {
        return fromLegacy(plain(key, replacements));
    }

    public String getLanguage() {
        return language;
    }

    private String applyReplacements(String message, String... replacements) {
        if (replacements == null || replacements.length < 2) {
            return message;
        }
        String result = message;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            String placeholder = replacements[i];
            String value = replacements[i + 1];
            if (placeholder != null && value != null) {
                result = result.replace(placeholder, value);
            }
        }
        return result;
    }
}
