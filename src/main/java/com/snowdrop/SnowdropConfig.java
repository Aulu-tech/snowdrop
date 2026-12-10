package com.snowdrop;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(SnowdropConfig.GROUP)
public interface SnowdropConfig extends Config
{
    String GROUP = "snowdrop-cc";
    @ConfigItem(keyName="showSidebar", name="Show sidebar tab", description="Show the Snowdrop setup tab. Hiding it does not stop sharing. Disable the plugin to stop sharing.", position=0)
    default boolean showSidebar() { return true; }
    @ConfigItem(keyName="code", name="Snowdrop CC code", description="Private connection code", secret=true, hidden=true)
    default String code() { return ""; }
    @ConfigItem(keyName="webhook", name="Snowdrop CC webhook", description="Private Discord webhook", secret=true, hidden=true)
    default String webhook() { return ""; }
    @ConfigItem(keyName="approvedConnection", name="Confirmed connection", description="Connection confirmed in the setup dialog", hidden=true)
    default String approvedConnection() { return ""; }
}
