package com.georgev22.voterewards.utilities;

import com.georgev22.library.minecraft.BukkitMinecraftUtils;
import com.georgev22.library.yaml.file.FileConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public final class BukkitCompatibility {

    private static final Map<String, String[]> SOUND_ALIASES = new HashMap<>();

    static {
        registerSoundAlias("NOTE_PIANO", "BLOCK_NOTE_BLOCK_HARP");
        registerSoundAlias("CHEST_OPEN", "BLOCK_CHEST_OPEN");
        registerSoundAlias("ENDERDRAGON_DEATH", "ENTITY_ENDER_DRAGON_DEATH");
        registerSoundAlias("LEVEL_UP", "ENTITY_PLAYER_LEVELUP");
        registerSoundAlias("ORB_PICKUP", "ENTITY_EXPERIENCE_ORB_PICKUP");
        registerSoundAlias("CLICK", "UI_BUTTON_CLICK");
        registerSoundAlias("ANVIL_LAND", "BLOCK_ANVIL_LAND");
        registerSoundAlias("FIREWORK_LAUNCH", "ENTITY_FIREWORK_ROCKET_LAUNCH");
    }

    private BukkitCompatibility() {
        throw new UnsupportedOperationException("This class cannot be instantiated");
    }

    public static @NotNull Optional<Material> matchMaterial(@Nullable String materialName) {
        for (String candidate : materialCandidates(materialName)) {
            Material material = getEnumValue(Material.class, candidate);
            if (material != null) {
                return Optional.of(material);
            }

            material = Material.matchMaterial(candidate);
            if (material != null) {
                return Optional.of(material);
            }

            material = Material.matchMaterial(candidate, true);
            if (material != null) {
                return Optional.of(material);
            }
        }

        return Optional.empty();
    }

    public static @NotNull Material matchMaterialOrDefault(@Nullable String materialName, @NotNull Material fallback) {
        return matchMaterial(materialName).orElse(fallback);
    }

    public static @NotNull ItemStack buildItemFromConfig(@NotNull FileConfiguration configuration, @NotNull String path) {
        return buildItemFromConfig(configuration, path, new HashMap<>(), new HashMap<>(), null);
    }

    public static @NotNull ItemStack buildItemFromConfig(@NotNull FileConfiguration configuration, @NotNull String path,
                                                         @NotNull Map<String, String> lorePlaceholders,
                                                         @NotNull Map<String, String> titlePlaceholders) {
        return buildItemFromConfig(configuration, path, lorePlaceholders, titlePlaceholders, null);
    }

    public static @NotNull ItemStack buildItemFromConfig(@NotNull FileConfiguration configuration, @NotNull String path,
                                                         @NotNull Map<String, String> lorePlaceholders,
                                                         @NotNull Map<String, String> titlePlaceholders,
                                                         @Nullable String skullOwner) {
        final Material material = matchMaterialOrDefault(configuration.getString(path + ".item", "STONE"), Material.STONE);
        final ItemStack itemStack = new ItemStack(material, Math.max(1, configuration.getInt(path + ".amount", 1)));
        final ItemMeta itemMeta = itemStack.getItemMeta();
        if (itemMeta == null) {
            return itemStack;
        }

        final String title = applyPlaceholders(configuration.getString(path + ".title"), titlePlaceholders);
        if (title != null) {
            //noinspection deprecation
            itemMeta.setDisplayName(BukkitMinecraftUtils.colorize(title));
        }

        final List<String> lore = configuration.getStringList(path + ".lores").stream()
                .map(line -> applyPlaceholders(line, lorePlaceholders))
                .collect(Collectors.toList());
        //noinspection deprecation
        itemMeta.setLore(BukkitMinecraftUtils.colorize(lore));

        if (!configuration.getBoolean(path + ".show all attributes", configuration.getBoolean(path + ".show attributes", true))) {
            itemMeta.addItemFlags(ItemFlag.values());
        }

        if (configuration.getBoolean(path + ".glow", false)) {
            itemMeta.addEnchant(Enchantment.DURABILITY, 1, true);
            itemMeta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        if (skullOwner != null && itemMeta instanceof SkullMeta) {
            ((SkullMeta) itemMeta).setOwningPlayer(Bukkit.getOfflinePlayer(skullOwner));
        }

        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }

    public static @NotNull Optional<Sound> matchSound(@Nullable String soundName) {
        final String normalized = normalizeEnumName(soundName);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }

        final Sound exactSound = getEnumValue(Sound.class, normalized);
        if (exactSound != null) {
            return Optional.of(exactSound);
        }

        for (String alias : SOUND_ALIASES.getOrDefault(normalized, new String[0])) {
            final Sound aliasedSound = getEnumValue(Sound.class, alias);
            if (aliasedSound != null) {
                return Optional.of(aliasedSound);
            }
        }

        return Optional.empty();
    }

    public static void playSound(@NotNull Player player, @Nullable String soundName, @Nullable String categoryName,
                                 float volume, float pitch) {
        final Optional<Sound> sound = matchSound(soundName);
        if (!sound.isPresent()) {
            return;
        }

        try {
            final Optional<SoundCategory> category = matchSoundCategory(categoryName);
            if (category.isPresent()) {
                player.playSound(player.getLocation(), sound.get(), category.get(), volume, pitch);
            } else {
                player.playSound(player.getLocation(), sound.get(), volume, pitch);
            }
        } catch (NoClassDefFoundError | NoSuchMethodError ignored) {
            player.playSound(player.getLocation(), sound.get(), volume, pitch);
        }
    }

    public static void sendTitle(@NotNull Player player, @Nullable String title, @Nullable String subtitle) {
        try {
            player.sendTitle(title, subtitle, 10, 70, 20);
        } catch (NoSuchMethodError ignored) {
            //noinspection deprecation
            player.sendTitle(title, subtitle);
        }
    }

    private static @NotNull Optional<SoundCategory> matchSoundCategory(@Nullable String categoryName) {
        final String normalized = normalizeEnumName(categoryName);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }

        return Optional.ofNullable(getEnumValue(SoundCategory.class, normalized));
    }

    private static void registerSoundAlias(@NotNull String oldName, @NotNull String... newNames) {
        SOUND_ALIASES.put(normalizeEnumName(oldName), Arrays.stream(newNames)
                .map(BukkitCompatibility::normalizeEnumName)
                .toArray(String[]::new));
    }

    private static @NotNull String[] materialCandidates(@Nullable String materialName) {
        final String normalized = normalizeEnumName(materialName);
        if (normalized.isEmpty()) {
            return new String[0];
        }

        if (normalized.contains(":")) {
            return new String[]{normalized.substring(normalized.indexOf(':') + 1), normalized};
        }

        return new String[]{normalized};
    }

    private static @NotNull String normalizeEnumName(@Nullable String value) {
        if (value == null) {
            return "";
        }

        return value.trim()
                .replace('-', '_')
                .replace(' ', '_')
                .toUpperCase(Locale.ROOT);
    }

    private static <T extends Enum<T>> @Nullable T getEnumValue(@NotNull Class<T> enumClass, @NotNull String value) {
        try {
            return Enum.valueOf(enumClass, value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static @Nullable String applyPlaceholders(@Nullable String value, @NotNull Map<String, String> placeholders) {
        if (value == null) {
            return null;
        }

        String replaced = value;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            replaced = replaced.replace(entry.getKey(), entry.getValue());
        }
        return replaced;
    }
}
