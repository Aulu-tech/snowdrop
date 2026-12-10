package com.snowdrop;
import org.junit.Test;
import static org.junit.Assert.*;
public class SnowdropTest
{
    @Test public void webhookIsHttpsDiscordOnly()
    {
        String path="/api/webhooks/123456789012345678/"+"a".repeat(60);
        assertEquals("discord.com",WebhookSender.validateUrl("https://discord.com"+path).host());
        for (String url:new String[]{"http://discord.com"+path,"https://discord.com.evil.example"+path,"https://localhost"+path,"https://discord.com"+path+"?forward=yes","https://discord.com:8443"+path,"https://token@discord.com"+path})
        { try { WebhookSender.validateUrl(url);fail(url); } catch (IllegalArgumentException expected) {} }
    }
    @Test public void gameMessagesAreExactAndPreserveTaskNames()
    {
        assertEquals("Abyssal whip",GameMessages.parse("New item added to your collection log: Abyssal whip").get("title"));
        assertEquals("Perfect kill",GameMessages.parse("Congratulations, you've completed an elite combat task: Perfect kill (4 points).").get("title"));
        assertNull(GameMessages.parse("Someone said New item added to your collection log: Twisted bow"));
        assertTrue(GameMessages.pet("You have a funny feeling like you're being followed."));
        assertFalse(GameMessages.pet("You have a funny feeling like you would have been followed."));
    }
    @Test public void onlyConfirmedCredentialsCanShare()
    {
        assertFalse(ConnectionConsent.approved(new SnowdropConfig(){}));
        SnowdropConfig confirmed=new SnowdropConfig(){
            public String code(){return "code";}
            public String webhook(){return "webhook";}
            public String approvedConnection(){return ConnectionConsent.fingerprint("code","webhook");}
            public boolean showSidebar(){return false;}
        };
        assertTrue(ConnectionConsent.approved(confirmed));
        assertFalse(ConnectionConsent.approved(new SnowdropConfig(){
            public String code(){return "changed";}
            public String webhook(){return "webhook";}
            public String approvedConnection(){return confirmed.approvedConnection();}
        }));
        assertFalse(ConnectionConsent.approved(new SnowdropConfig(){
            public String code(){return "code";}
            public String webhook(){return "different destination";}
            public String approvedConnection(){return confirmed.approvedConnection();}
        }));
    }
    @Test public void savingClearsOldApprovalBeforeReplacingCredentials()
    {
        net.runelite.client.config.ConfigManager manager=org.mockito.Mockito.mock(net.runelite.client.config.ConfigManager.class);
        ConnectionConsent.save(manager,"new code","new webhook");
        org.mockito.InOrder order=org.mockito.Mockito.inOrder(manager);
        order.verify(manager).setConfiguration(SnowdropConfig.GROUP,"approvedConnection","");
        order.verify(manager).setConfiguration(SnowdropConfig.GROUP,"code","new code");
        order.verify(manager).setConfiguration(SnowdropConfig.GROUP,"webhook","new webhook");
        order.verify(manager).setConfiguration(SnowdropConfig.GROUP,"approvedConnection",ConnectionConsent.fingerprint("new code","new webhook"));
    }
}
