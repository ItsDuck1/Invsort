package com.itsduck.invsort.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.zenith.Proxy;
import com.zenith.cache.data.inventory.Container;
import com.zenith.command.api.Command;
import com.zenith.command.api.CommandCategory;
import com.zenith.command.api.CommandContext;
import com.zenith.command.api.CommandUsage;
import com.zenith.discord.Embed;
import com.zenith.mc.item.ItemRegistry;
import com.zenith.util.math.MathHelper;
import com.itsduck.invsort.module.InvSortModule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.zenith.Globals.*;
import static com.zenith.command.brigadier.CustomStringArgumentType.wordWithChars;
import static com.zenith.command.brigadier.ItemArgument.getItem;
import static com.zenith.command.brigadier.ItemArgument.item;
import static com.zenith.command.brigadier.RotationArgument.getRotation;
import static com.zenith.command.brigadier.RotationArgument.rotation;
import static com.zenith.command.brigadier.TimeArgument.time;
import static com.zenith.command.brigadier.ToggleArgumentType.getToggle;
import static com.zenith.command.brigadier.ToggleArgumentType.toggle;
import static com.itsduck.invsort.InvSortPlugin.PLUGIN_CONFIG;

public class InvSortCommand extends Command {
    // slots 9-45: main inventory (9-35), hotbar (36-44), offhand (45)
    private static final int FIRST_MANAGED_SLOT = 9;
    private static final int LAST_MANAGED_SLOT = 45;

    @Override
    public CommandUsage commandUsage() {
        return CommandUsage.builder()
            .name("invsort")
            .category(CommandCategory.MODULE)
            .description("""
                Keeps the player inventory sorted into a saved layout.

                Items not part of the saved layout, or items on the blacklist,
                are thrown away (with an optional rotation beforehand so they
                land away from the bot).
                """)
            .usageLines(
                "on/off",
                "save",
                "clear",
                "show",
                "blacklist add/del <item>",
                "blacklist addAll <item1>,<item2>,...",
                "blacklist list",
                "blacklist clear",
                "delay <ticks>",
                "dropStack on/off",
                "rotation on/off",
                "rotation sync",
                "rotation <yaw> <pitch>"
            )
            .build();
    }

    @Override
    public LiteralArgumentBuilder<CommandContext> register() {
        return command("invsort")
            .then(argument("toggle", toggle()).executes(c -> {
                PLUGIN_CONFIG.invSort.enabled = getToggle(c, "toggle");
                MODULE.get(InvSortModule.class).syncEnabledFromConfig();
                c.getSource().getEmbed()
                    .title("InvSort " + toggleStrCaps(PLUGIN_CONFIG.invSort.enabled));
            }))
            .then(literal("save").executes(c -> {
                if (!verifyLoggedIn(c.getSource().getEmbed())) return;
                var cfg = PLUGIN_CONFIG.invSort;
                var inventory = CACHE.getPlayerCache().getPlayerInventory();
                cfg.layout.clear();
                for (int i = 0; i < 46; i++) cfg.layout.add(null);
                int savedCount = 0;
                for (int i = FIRST_MANAGED_SLOT; i <= LAST_MANAGED_SLOT; i++) {
                    var stack = inventory.get(i);
                    if (stack == Container.EMPTY_STACK) continue;
                    var data = ItemRegistry.REGISTRY.get(stack.getId());
                    if (data == null) continue;
                    cfg.layout.set(i, data.name());
                    savedCount++;
                }
                cfg.hasLayout = true;
                c.getSource().getEmbed()
                    .title("Layout Saved")
                    .addField("Slots Saved", savedCount)
                    .primaryColor();
            }))
            .then(literal("clear").executes(c -> {
                var cfg = PLUGIN_CONFIG.invSort;
                cfg.layout.clear();
                cfg.hasLayout = false;
                c.getSource().getEmbed()
                    .title("Layout Cleared")
                    .primaryColor();
            }))
            .then(literal("show").executes(c -> {
                c.getSource().getEmbed()
                    .title("Saved Layout")
                    .description(layoutToString())
                    .primaryColor();
            }))
            .then(literal("blacklist")
                .then(literal("add").then(argument("item", item()).executes(c -> {
                    var item = getItem(c, "item");
                    var itemName = item.name();
                    if (!PLUGIN_CONFIG.invSort.blacklist.contains(itemName)) {
                        PLUGIN_CONFIG.invSort.blacklist.add(itemName);
                    }
                    Collections.sort(PLUGIN_CONFIG.invSort.blacklist);
                    c.getSource().getEmbed()
                        .title("Item Added")
                        .description(blacklistToString());
                })))
                .then(literal("del").then(argument("item", item()).executes(c -> {
                    var item = getItem(c, "item");
                    var itemName = item.name();
                    PLUGIN_CONFIG.invSort.blacklist.removeIf(i -> i.equals(itemName));
                    c.getSource().getEmbed()
                        .title("Item Removed")
                        .description(blacklistToString());
                })))
                .then(literal("addAll").then(argument("items", wordWithChars()).executes(c -> {
                    var itemsList = getString(c, "items").split(",");
                    List<String> invalidItems = new ArrayList<>();
                    for (var item : itemsList) {
                        var itemData = ItemRegistry.REGISTRY.get(item);
                        if (itemData == null) {
                            invalidItems.add(item);
                            continue;
                        }
                        if (PLUGIN_CONFIG.invSort.blacklist.contains(itemData.name())) continue;
                        PLUGIN_CONFIG.invSort.blacklist.add(itemData.name());
                    }
                    Collections.sort(PLUGIN_CONFIG.invSort.blacklist);
                    c.getSource().getEmbed()
                        .title("Items Added")
                        .addField("Added Items Count", itemsList.length - invalidItems.size())
                        .description(blacklistToString());
                    if (!invalidItems.isEmpty()) {
                        c.getSource().getEmbed()
                            .addField("Invalid Items", String.join(", ", invalidItems));
                    }
                })))
                .then(literal("list").executes(c -> {
                    c.getSource().getEmbed()
                        .title("Blacklist")
                        .description(blacklistToString());
                }))
                .then(literal("clear").executes(c -> {
                    PLUGIN_CONFIG.invSort.blacklist.clear();
                    c.getSource().getEmbed()
                        .title("Blacklist Cleared")
                        .description(blacklistToString());
                })))
            .then(literal("delay").then(argument("ticks", time(0)).executes(c -> {
                PLUGIN_CONFIG.invSort.delayTicks = getInteger(c, "ticks");
                c.getSource().getEmbed()
                    .title("Delay Set");
            })))
            .then(literal("dropStack").then(argument("toggle", toggle()).executes(c -> {
                PLUGIN_CONFIG.invSort.dropStack = getToggle(c, "toggle");
                c.getSource().getEmbed()
                    .title("Drop Stack " + toggleStrCaps(PLUGIN_CONFIG.invSort.dropStack));
            })))
            .then(literal("rotation")
                .then(argument("toggle", toggle()).executes(c -> {
                    PLUGIN_CONFIG.invSort.requiresRotation = getToggle(c, "toggle");
                    c.getSource().getEmbed()
                        .title("Rotation " + toggleStrCaps(PLUGIN_CONFIG.invSort.requiresRotation));
                }))
                .then(literal("sync").executes(c -> {
                    PLUGIN_CONFIG.invSort.yaw = MathHelper.wrapYaw(CACHE.getPlayerCache().getYaw());
                    PLUGIN_CONFIG.invSort.pitch = MathHelper.wrapPitch(CACHE.getPlayerCache().getPitch());
                    c.getSource().getEmbed()
                        .title("Rotation Set");
                }))
                .then(argument("rotation", rotation()).executes(c -> {
                    var rot = getRotation(c, "rotation");
                    PLUGIN_CONFIG.invSort.yaw = (float) rot.getX();
                    PLUGIN_CONFIG.invSort.pitch = (float) rot.getY();
                    c.getSource().getEmbed()
                        .title("Rotation Set");
                })));
    }

    @Override
    public void defaultEmbed(Embed embed) {
        var cfg = PLUGIN_CONFIG.invSort;
        embed
            .addField("InvSort", toggleStr(cfg.enabled))
            .addField("Has Layout", toggleStr(cfg.hasLayout))
            .addField("Blacklist Size", cfg.blacklist.size())
            .addField("Delay", cfg.delayTicks + " ticks")
            .addField("Drop Stack", toggleStr(cfg.dropStack))
            .addField("Rotation", toggleStr(cfg.requiresRotation))
            .addField("Yaw", cfg.yaw)
            .addField("Pitch", cfg.pitch)
            .primaryColor();
    }

    private boolean verifyLoggedIn(final Embed embed) {
        var client = Proxy.getInstance().getClient();
        if (client == null || !Proxy.getInstance().isConnected()) {
            embed
                .title("Error")
                .description("Not logged in!")
                .errorColor();
            return false;
        }
        return true;
    }

    private String blacklistToString() {
        var items = PLUGIN_CONFIG.invSort.blacklist;
        if (items.isEmpty()) return "None!";
        var sb = new StringBuilder();
        for (var itemName : items) {
            sb.append("`").append(itemName).append("`\n");
        }
        return sb.toString();
    }

    private String layoutToString() {
        var cfg = PLUGIN_CONFIG.invSort;
        if (!cfg.hasLayout) return "No layout saved. Use `invsort save`.";
        var sb = new StringBuilder();
        for (int i = FIRST_MANAGED_SLOT; i <= LAST_MANAGED_SLOT; i++) {
            if (i >= cfg.layout.size()) continue;
            var name = cfg.layout.get(i);
            if (name == null) continue;
            sb.append("Slot `").append(i).append("`: `").append(name).append("`\n");
        }
        if (sb.isEmpty()) return "Layout saved but empty.";
        return sb.toString();
    }
}
