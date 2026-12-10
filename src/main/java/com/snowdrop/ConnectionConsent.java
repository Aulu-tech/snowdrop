package com.snowdrop;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import net.runelite.client.config.ConfigManager;

final class ConnectionConsent
{
    private ConnectionConsent() {}

    static String fingerprint(String code, String webhook)
    {
        try
        {
            byte[] bytes=(code+"\n"+webhook).getBytes(StandardCharsets.UTF_8);
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes));
        }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    static boolean approved(SnowdropConfig config)
    {
        return !config.approvedConnection().isEmpty()
            && config.approvedConnection().equals(fingerprint(config.code(),config.webhook()));
    }

    // Called only after the member confirms the setup dialog.
    static void save(ConfigManager manager, String code, String webhook)
    {
        manager.setConfiguration(SnowdropConfig.GROUP,"approvedConnection","");
        manager.setConfiguration(SnowdropConfig.GROUP,"code",code);
        manager.setConfiguration(SnowdropConfig.GROUP,"webhook",webhook);
        manager.setConfiguration(SnowdropConfig.GROUP,"approvedConnection",fingerprint(code,webhook));
    }
}
