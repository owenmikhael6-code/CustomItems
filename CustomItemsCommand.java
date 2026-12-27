package com.example.customitems;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.List;

public final class CustomItemsCommand implements CommandExecutor, TabCompleter {

    private final CustomItemsPlugin plugin;

    public CustomItemsCommand(CustomItemsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("Pakai: /customitems <list|give|reload>");
            return true;
        }

        ItemManager items = plugin.getItemManager();

        switch (args[0].toLowerCase()) {
            case "list" -> sender.sendMessage(
                    "Item tersedia (" + items.getItemCount() + "): " + String.join(", ", items.getIds()));

            case "reload" -> {
                plugin.reloadItems();
                sender.sendMessage("Config dimuat ulang. Total item: " + items.getItemCount());
            }

            case "give" -> {
                if (args.length < 3) {
                    sender.sendMessage("Pakai: /customitems give <player> <id> [jumlah]");
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage("Player '" + args[1] + "' tidak online.");
                    return true;
                }

                ItemManager.ItemDefinition def = items.getDefinition(args[2]);
                if (def == null) {
                    sender.sendMessage("Item '" + args[2] + "' tidak ada. Cek dengan /customitems list");
                    return true;
                }

                int amount = 1;
                if (args.length >= 4) {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
                    } catch (NumberFormatException e) {
                        sender.sendMessage("Jumlah harus berupa angka.");
                        return true;
                    }
                }

                ItemStack template = items.create(def);
                for (int i = 0; i < amount; i++) {
                    target.getInventory().addItem(template.clone()).values()
                            .forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));
                }

                sender.sendMessage("Memberi " + amount + "x " + def.id() + " ke " + target.getName() + ".");
            }

            default -> sender.sendMessage("Subcommand tidak dikenal. Pakai: list, give, reload.");
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();

        if (args.length == 1) {
            StringUtil.copyPartialMatches(args[0], List.of("list", "give", "reload"), result);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            List<String> names = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                names.add(online.getName());
            }
            StringUtil.copyPartialMatches(args[1], names, result);
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            StringUtil.copyPartialMatches(args[2], plugin.getItemManager().getIds(), result);
        }

        return result;
    }
}
