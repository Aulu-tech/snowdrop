package com.snowdrop;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import javax.swing.SwingUtilities;
public final class SnowdropLauncher
{
    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(SnowdropPlugin.class);
        RuneLite.main(args);
        PluginManager plugins=RuneLite.getInjector().getInstance(PluginManager.class);
        Plugin snowdrop=plugins.getPlugins().stream().filter(p -> p instanceof SnowdropPlugin).findFirst()
            .orElseThrow(() -> new IllegalStateException("Snowdrop failed to load; check the startup log."));
        SwingUtilities.invokeAndWait(() -> {
            try {
                plugins.setPluginEnabled(snowdrop,true);
                plugins.startPlugin(snowdrop);
                System.out.println("SNOWDROP_READY: Snowdrop loaded and enabled; open the flower sidebar.");
            } catch (Exception ex) { throw new IllegalStateException("Snowdrop failed to start",ex); }
        });
    }
}
