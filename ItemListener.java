package com.example.customitems;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

public final class ItemListener implements Listener {

    private final CustomItemsPlugin plugin;

    public ItemListener(CustomItemsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;

        ItemStack hand = player.getInventory().getItemInMainHand();
        ItemManager.ItemDefinition def = plugin.getItemManager().getDefinition(hand);
        if (def == null) return;

        // Efek on-hit ke target
        for (ItemManager.PotionSpec spec : def.onHitEffects()) {
            target.addPotionEffect(spec.toEffect());
        }

        // Lifesteal ke pemain
        if (def.lifesteal() > 0) {
            AttributeInstance maxHealthAttr = player.getAttribute(Attribute.MAX_HEALTH);
            double maxHealth = maxHealthAttr != null ? maxHealthAttr.getValue() : player.getHealth();
            double healed = Math.min(maxHealth, player.getHealth() + event.getFinalDamage() * def.lifesteal());
            player.setHealth(healed);
        }
    }
}
