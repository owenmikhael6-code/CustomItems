package com.example.customitems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Membaca definisi item dari config.yml dan membuat ItemStack-nya.
 * Jumlah item bebas: tambah blok baru di bagian "items" lalu /customitems reload.
 */
public final class ItemManager {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final CustomItemsPlugin plugin;
    private final NamespacedKey idKey;
    private final Map<String, ItemDefinition> definitions = new LinkedHashMap<>();

    public ItemManager(CustomItemsPlugin plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "item_id");
    }

    // ------------------------------------------------------------------
    // Loading
    // ------------------------------------------------------------------

    public void load() {
        definitions.clear();

        ConfigurationSection root = plugin.getConfig().getConfigurationSection("items");
        if (root == null) {
            plugin.getLogger().warning("Section 'items' tidak ada di config.yml");
            return;
        }

        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) continue;

            try {
                definitions.put(id, parse(id, section));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Item '" + id + "' dilewati: " + e.getMessage());
            }
        }

        plugin.getLogger().info("Berhasil memuat " + definitions.size() + " item.");
    }

    private ItemDefinition parse(String id, ConfigurationSection sec) {
        if (!id.matches("[a-z0-9_\\-]+")) {
            throw new IllegalArgumentException("id harus huruf kecil, angka, '_' atau '-'");
        }

        String materialName = sec.getString("material", "");
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            throw new IllegalArgumentException("material '" + materialName + "' tidak dikenal di versi server ini");
        }

        Map<Attribute, Double> attributes = new LinkedHashMap<>();
        ConfigurationSection attrSec = sec.getConfigurationSection("attributes");
        if (attrSec != null) {
            for (String key : attrSec.getKeys(false)) {
                attributes.put(findAttribute(key), attrSec.getDouble(key));
            }
        }

        return new ItemDefinition(
                id,
                material,
                sec.getString("name", id),
                sec.getStringList("lore"),
                sec.getInt("custom-model-data", 0),
                sec.getBoolean("unbreakable", false),
                parseSlot(sec.getString("slot", "MAINHAND")),
                attributes,
                parseEffects(sec.getStringList("effects-worn")),
                parseEffects(sec.getStringList("effects-on-hit")),
                sec.getDouble("lifesteal", 0.0)
        );
    }

    // ------------------------------------------------------------------
    // Creating items
    // ------------------------------------------------------------------

    public ItemStack create(ItemDefinition def) {
        ItemStack stack = new ItemStack(def.material());
        ItemMeta meta = stack.getItemMeta();

        meta.displayName(text(def.name()));

        if (!def.lore().isEmpty()) {
            List<Component> lore = new ArrayList<>();
            for (String line : def.lore()) {
                lore.add(text(line));
            }
            meta.lore(lore);
        }

        if (def.customModelData() > 0) {
            meta.setCustomModelData(def.customModelData());
        }

        meta.setUnbreakable(def.unbreakable());

        for (Map.Entry<Attribute, Double> entry : def.attributes().entrySet()) {
            Attribute attribute = entry.getKey();
            NamespacedKey modifierKey = new NamespacedKey(plugin, def.id() + "_" + attribute.getKey().getKey());
            double amount = toModifierAmount(attribute, entry.getValue());

            meta.addAttributeModifier(attribute,
                    new AttributeModifier(modifierKey, amount, AttributeModifier.Operation.ADD_NUMBER, def.slot()));
        }

        // Tanda pengenal supaya plugin tahu ini item custom yang mana
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, def.id());

        stack.setItemMeta(meta);
        return stack;
    }

    // ------------------------------------------------------------------
    // Lookup
    // ------------------------------------------------------------------

    public ItemDefinition getDefinition(String id) {
        return definitions.get(id);
    }

    public ItemDefinition getDefinition(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;

        String id = stack.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        return id == null ? null : definitions.get(id);
    }

    public List<String> getIds() {
        return new ArrayList<>(definitions.keySet());
    }

    public int getItemCount() {
        return definitions.size();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static Component text(String raw) {
        return LEGACY.deserialize(raw).decoration(TextDecoration.ITALIC, false);
    }

    private static Attribute findAttribute(String key) {
        String normalized = key.toLowerCase(Locale.ROOT).replace('-', '_');
        Attribute attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(normalized));
        if (attribute == null) {
            throw new IllegalArgumentException("attribute '" + key + "' tidak dikenal");
        }
        return attribute;
    }

    /**
     * Config menulis attack-damage dan attack-speed sebagai nilai total (seperti tooltip),
     * sedangkan modifier Minecraft ditambahkan ke nilai dasar pemain (damage 1, speed 4).
     */
    private static double toModifierAmount(Attribute attribute, double value) {
        String name = attribute.getKey().getKey();
        if (name.equals("attack_damage")) return value - 1.0;
        if (name.equals("attack_speed")) return value - 4.0;
        return value;
    }

    private static EquipmentSlotGroup parseSlot(String raw) {
        return switch (raw.toUpperCase(Locale.ROOT)) {
            case "HEAD" -> EquipmentSlotGroup.HEAD;
            case "CHEST" -> EquipmentSlotGroup.CHEST;
            case "LEGS" -> EquipmentSlotGroup.LEGS;
            case "FEET" -> EquipmentSlotGroup.FEET;
            case "MAINHAND" -> EquipmentSlotGroup.MAINHAND;
            case "OFFHAND" -> EquipmentSlotGroup.OFFHAND;
            default -> throw new IllegalArgumentException("slot '" + raw + "' tidak valid");
        };
    }

    private static List<PotionSpec> parseEffects(List<String> raw) {
        List<PotionSpec> result = new ArrayList<>();

        for (String line : raw) {
            String[] parts = line.split(":");
            if (parts.length != 3) {
                throw new IllegalArgumentException("format efek salah '" + line + "' (pakai NAMA:DETIK:LEVEL)");
            }

            PotionEffectType type = PotionEffectType.getByKey(
                    NamespacedKey.minecraft(parts[0].trim().toLowerCase(Locale.ROOT)));
            if (type == null) {
                throw new IllegalArgumentException("efek '" + parts[0] + "' tidak dikenal");
            }

            int seconds = Integer.parseInt(parts[1].trim());
            int level = Integer.parseInt(parts[2].trim());
            result.add(new PotionSpec(type, seconds * 20, level));
        }

        return result;
    }

    // ------------------------------------------------------------------
    // Data holders
    // ------------------------------------------------------------------

    public record PotionSpec(PotionEffectType type, int durationTicks, int amplifier) {
        public PotionEffect toEffect() {
            return new PotionEffect(type, durationTicks, amplifier, true, false, true);
        }
    }

    public record ItemDefinition(
            String id,
            Material material,
            String name,
            List<String> lore,
            int customModelData,
            boolean unbreakable,
            EquipmentSlotGroup slot,
            Map<Attribute, Double> attributes,
            List<PotionSpec> wornEffects,
            List<PotionSpec> onHitEffects,
            double lifesteal
    ) {
    }
}
