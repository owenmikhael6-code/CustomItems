package com.example.customitems;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class CustomItemsPlugin extends JavaPlugin {

    private ItemManager itemManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        itemManager = new ItemManager(this);
        itemManager.load();

        getServer().getPluginManager().registerEvents(new ItemListener(this), this);

        CustomItemsCommand commandHandler = new CustomItemsCommand(this);
        getCommand("customitems").setExecutor(commandHandler);
        getCommand("customitems").setTabCompleter(commandHandler);

        startPassiveEffectTask();
    }

    public ItemManager getItemManager() {
        return itemManager;
    }

    public void reloadItems() {
        reloadConfig();
        itemManager.load();
    }

    private void startPassiveEffectTask() {
        long interval = getConfig().getLong("passive-check-interval", 40L);

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                applyWornEffects(player);
            }
        }, 20L, interval);
    }

    private void applyWornEffects(Player player) {
        EntityEquipment equipment = player.getEquipment();
        if (equipment == null) return;

        ItemStack[] armor = {
                equipment.getHelmet(),
                equipment.getChestplate(),
                equipment.getLeggings(),
                equipment.getBoots()
        };

        for (ItemStack piece : armor) {
            ItemManager.ItemDefinition def = itemManager.getDefinition(piece);
            if (def == null) continue;

            for (ItemManager.PotionSpec spec : def.wornEffects()) {
                player.addPotionEffect(spec.toEffect());
            }
        }
    }
}
