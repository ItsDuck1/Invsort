package com.itsduck.invsort.module;

import com.github.rfresh2.EventConsumer;
import com.zenith.cache.data.inventory.Container;
import com.zenith.event.client.ClientBotTick;
import com.zenith.feature.inventory.InventoryActionRequest;
import com.zenith.feature.inventory.actions.DropItem;
import com.zenith.feature.inventory.util.InventoryActionMacros;
import com.zenith.feature.player.InputRequest;
import com.zenith.mc.item.ItemRegistry;
import com.zenith.module.api.Module;
import com.zenith.util.math.MathHelper;
import com.zenith.util.timer.Timer;
import com.zenith.util.timer.Timers;
import com.itsduck.invsort.PluginConfig;
import org.geysermc.mcprotocollib.protocol.data.game.inventory.DropItemAction;
import org.geysermc.mcprotocollib.protocol.data.game.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.github.rfresh2.EventConsumer.of;
import static com.zenith.Globals.*;
import static com.itsduck.invsort.InvSortPlugin.PLUGIN_CONFIG;

/**
 * Enforces a saved player inventory layout (slots 9-45: main inventory, hotbar, offhand).
 *
 * Each tick, at most one inventory action is performed:
 *  1. throw any blacklisted or surplus (extra copies beyond the saved layout) items
 *  2. otherwise, swap a misplaced item into its saved slot
 */
public class InvSortModule extends Module {
    // slots 9-45: main inventory (9-35), hotbar (36-44), offhand (45)
    private static final int FIRST_MANAGED_SLOT = 9;
    private static final int LAST_MANAGED_SLOT = 45;

    private final Timer timer = Timers.tickTimer();

    // tracks the rotation the bot was facing before it turned to throw an item, so it can look back afterward
    private boolean throwing = false;
    private boolean restoringYaw = false;
    private float preThrowYaw;
    private float preThrowPitch;

    @Override
    public boolean enabledSetting() {
        return PLUGIN_CONFIG.invSort.enabled;
    }

    public int getPriority() {
        return 3000;
    }

    @Override
    public List<EventConsumer<?>> registerEvents() {
        return List.of(
            of(ClientBotTick.class, this::onTick)
        );
    }

    @Override
    public void onDisable() {
        throwing = false;
        restoringYaw = false;
    }

    private void onTick(ClientBotTick event) {
        var cfg = PLUGIN_CONFIG.invSort;
        if (CACHE.getPlayerCache().getInventoryCache().getOpenContainerId() != 0) return;
        if (INVENTORY.hasActiveRequest()) return;
        if (!timer.tick(cfg.delayTicks)) return;

        if (restoringYaw) {
            restorePreThrowRotation();
            return;
        }

        if (!cfg.hasLayout) return;

        List<ItemStack> inventory = CACHE.getPlayerCache().getPlayerInventory();

        // count how many slots in the saved layout want each item
        Map<String, Integer> wantCount = new HashMap<>();
        for (int i = FIRST_MANAGED_SLOT; i <= LAST_MANAGED_SLOT; i++) {
            String wanted = layoutAt(cfg, i);
            if (wanted != null) wantCount.merge(wanted, 1, Integer::sum);
        }

        // count how many of each item we currently have
        Map<String, Integer> haveCount = new HashMap<>();
        for (int i = FIRST_MANAGED_SLOT; i <= LAST_MANAGED_SLOT; i++) {
            String name = itemName(inventory.get(i));
            if (name != null) haveCount.merge(name, 1, Integer::sum);
        }

        // throw pass: blacklisted items, or surplus items sitting in slots that don't want them
        for (int i = FIRST_MANAGED_SLOT; i <= LAST_MANAGED_SLOT; i++) {
            String name = itemName(inventory.get(i));
            if (name == null) continue;
            boolean blacklisted = cfg.blacklist.contains(name);
            boolean correctlyPlaced = name.equals(layoutAt(cfg, i));
            if (blacklisted) {
                throwItem(i);
                return;
            }
            if (!correctlyPlaced) {
                int want = wantCount.getOrDefault(name, 0);
                int have = haveCount.getOrDefault(name, 0);
                if (have > want) {
                    throwItem(i);
                    return;
                }
            }
        }

        // sort pass: find a misplaced target slot and a movable source slot holding the wanted item
        for (int target = FIRST_MANAGED_SLOT; target <= LAST_MANAGED_SLOT; target++) {
            String wanted = layoutAt(cfg, target);
            if (wanted == null) continue;
            String current = itemName(inventory.get(target));
            if (wanted.equals(current)) continue; // already correct

            for (int source = FIRST_MANAGED_SLOT; source <= LAST_MANAGED_SLOT; source++) {
                if (source == target) continue;
                String sourceItem = itemName(inventory.get(source));
                if (!wanted.equals(sourceItem)) continue;
                // don't disturb a source slot that is already correctly placed
                if (sourceItem.equals(layoutAt(cfg, source))) continue;
                swapSlots(source, target);
                return;
            }
        }
    }

    private void throwItem(int slot) {
        var cfg = PLUGIN_CONFIG.invSort;
        if (cfg.requiresRotation) {
            if (!throwing) {
                // remember where we were looking before turning to throw, so we can look back afterward
                preThrowYaw = CACHE.getPlayerCache().getYaw();
                preThrowPitch = CACHE.getPlayerCache().getPitch();
                throwing = true;
            }
            var inputRequest = InputRequest.builder()
                .owner(this)
                .yaw(cfg.yaw)
                .pitch(cfg.pitch)
                .priority(getPriority())
                .build();
            INPUTS.submit(inputRequest);
            if (!MathHelper.isYawInRange(cfg.yaw, CACHE.getPlayerCache().getYaw(), 0.1f)
                || !MathHelper.isPitchInRange(cfg.pitch, CACHE.getPlayerCache().getPitch(), 0.1f)) {
                timer.skip();
                // await rotation next tick
                return;
            }
        }
        INVENTORY.submit(InventoryActionRequest.builder()
            .owner(this)
            .actions(new DropItem(slot, cfg.dropStack ? DropItemAction.DROP_SELECTED_STACK : DropItemAction.DROP_FROM_SELECTED))
            .priority(getPriority())
            .build());
        if (cfg.requiresRotation) {
            throwing = false;
            restoringYaw = true;
            timer.skip();
        }
    }

    private void restorePreThrowRotation() {
        var inputRequest = InputRequest.builder()
            .owner(this)
            .yaw(preThrowYaw)
            .pitch(preThrowPitch)
            .priority(getPriority())
            .build();
        INPUTS.submit(inputRequest);
        if (!MathHelper.isYawInRange(preThrowYaw, CACHE.getPlayerCache().getYaw(), 0.1f)
            || !MathHelper.isPitchInRange(preThrowPitch, CACHE.getPlayerCache().getPitch(), 0.1f)) {
            timer.skip();
            return;
        }
        restoringYaw = false;
    }

    private void swapSlots(int from, int to) {
        INVENTORY.submit(InventoryActionRequest.builder()
            .owner(this)
            .actions(InventoryActionMacros.swapSlots(0, from, to))
            .priority(getPriority())
            .build());
    }

    private static @Nullable String itemName(@Nullable ItemStack stack) {
        if (stack == Container.EMPTY_STACK) return null;
        var data = ItemRegistry.REGISTRY.get(stack.getId());
        return data == null ? null : data.name();
    }

    private static @Nullable String layoutAt(PluginConfig.InvSortConfig cfg, int slot) {
        if (slot < 0 || slot >= cfg.layout.size()) return null;
        return cfg.layout.get(slot);
    }
}
