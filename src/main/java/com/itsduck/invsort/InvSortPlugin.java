package com.itsduck.invsort;

import com.itsduck.invsort.command.InvSortCommand;
import com.itsduck.invsort.module.InvSortModule;
import com.zenith.plugin.api.Plugin;
import com.zenith.plugin.api.PluginAPI;
import com.zenith.plugin.api.ZenithProxyPlugin;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;

@Plugin(
    id = BuildConstants.PLUGIN_ID,
    version = BuildConstants.VERSION,
    description = "Keeps the proxy's inventory sorted into a saved layout and throws away anything else",
    url = "https://github.com/rfresh2/ZenithProxyExamplePlugin",
    authors = {"ItsDuck1"},
    mcVersions = {BuildConstants.MC_VERSION} // to indicate any MC version: @Plugin(mcVersions = "*")
)
public class InvSortPlugin implements ZenithProxyPlugin {
    // public static for simple access from modules and commands
    // or alternatively, you could pass these around in constructors
    public static PluginConfig PLUGIN_CONFIG;
    public static ComponentLogger LOG;

    @Override
    public void onLoad(PluginAPI pluginAPI) {
        LOG = pluginAPI.getLogger();
        LOG.info("InvSort Plugin loading...");
        // initialize any configurations before modules or commands might need to read them
        PLUGIN_CONFIG = pluginAPI.registerConfig(BuildConstants.PLUGIN_ID, PluginConfig.class);
        pluginAPI.registerModule(new InvSortModule());
        pluginAPI.registerCommand(new InvSortCommand());
        LOG.info("InvSort Plugin loaded!");
    }
}
