package com.itsduck.invsort;

import java.util.ArrayList;

/**
 * Plugin configuration POJO.
 *
 * Configurations are saved and loaded to JSON files.
 *
 * Save and load is handled automatically, happens on every command execution, proxy start/stop, etc.
 *
 * All fields should be public and mutable.
 *
 * Fields to static inner classes generate nested JSON objects.
 */
public class PluginConfig {
    public final InvSortConfig invSort = new InvSortConfig();
    public static final class InvSortConfig {
        public boolean enabled = false;
        public int delayTicks = 10;
        public boolean dropStack = true;
        public boolean requiresRotation = true;
        public float yaw = 0.0f;
        public float pitch = 0.0f;
        // item names that are always thrown away, regardless of layout
        public ArrayList<String> blacklist = new ArrayList<>();
        public boolean hasLayout = false;
        // saved target layout: index = slot (0..45), value = item name or null (empty/unmanaged slot)
        // only populated for slots 9-45 (main inventory, hotbar, offhand)
        public ArrayList<String> layout = new ArrayList<>();
    }
}
