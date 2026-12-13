package com.snowdrop;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.ScriptID;
import net.runelite.api.Skill;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.VarClientID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;
import okhttp3.OkHttpClient;

@PluginDescriptor(name="Snowdrop",description="Share your own adventures with Snowdrop clan chat (CC)",tags={"snowdrop","clan","cc","discord","drops"})
public class SnowdropPlugin extends Plugin
{
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private ItemManager items;
    @Inject private SnowdropConfig config;
    @Inject private ConfigManager manager;
    @Inject private ClientToolbar toolbar;
    @Inject private OkHttpClient http;
    @Inject private Gson gson;
    @Inject private ScheduledExecutorService executor;
    private volatile WebhookSender sender;
    private volatile SnowdropPanel panel;
    private NavigationButton navigation;
    private final UniqueIndex uniques=new UniqueIndex();
    private final Map<String,Long> recent=new HashMap<>();
    private final Map<Quest,QuestState> quests=new EnumMap<>(Quest.class);
    private final Map<Skill,Integer> levels=new EnumMap<>(Skill.class);
    private String levelAccount="";
    private boolean questDirty=true;
    private volatile boolean active;
    private int ticks,petTicks;
    private String petName="A new pet";
    @Provides SnowdropConfig provideConfig(ConfigManager configManager) { return configManager.getConfig(SnowdropConfig.class); }
    @Override protected void startUp()
    {
        active=true;reset();
        sender=new WebhookSender(http,gson,executor,this::status);
        updateSidebar(false);
    }
    private void updateSidebar(boolean rebuild)
    {
        SwingUtilities.invokeLater(() -> {
            if (!active) return;
            if (navigation!=null && (rebuild || !config.showSidebar()))
            {
                toolbar.removeNavigation(navigation);navigation=null;panel=null;
            }
            if (config.showSidebar() && navigation==null)
            {
                panel=new SnowdropPanel(manager,config);
                BufferedImage icon=ImageUtil.resizeImage(ImageUtil.loadImageResource(getClass(),"/snowdrop.png"),32,32);
                navigation=NavigationButton.builder().tooltip("Snowdrop CC setup").icon(icon).panel(panel).build();
                toolbar.addNavigation(navigation);
            }
        });
    }
    @Override protected void shutDown()
    {
        active=false;
        if (sender!=null) sender.close();sender=null;
        SwingUtilities.invokeLater(() -> { if (navigation!=null) toolbar.removeNavigation(navigation);navigation=null;panel=null; });
        reset();
    }
    private void reset() { recent.clear();quests.clear();levels.clear();levelAccount="";questDirty=true;petTicks=0;petName="A new pet"; }
    private void status(String text) { SnowdropPanel current=panel;if (current!=null) current.status(text); }
    private String rsn() { return client.getLocalPlayer()==null?"":Text.removeTags(client.getLocalPlayer().getName()); }
    private boolean sharing() { return active && ConnectionConsent.approved(config) && client.getGameState()==GameState.LOGGED_IN && !rsn().isEmpty(); }
    private Map<String,Object> event(String kind)
    {
        Map<String,Object> result=new HashMap<>();result.put("v",1);result.put("kind",kind);result.put("id",UUID.randomUUID().toString());
        result.put("at",Instant.now().getEpochSecond());result.put("rsn",rsn());return result;
    }
    private void send(Map<String,Object> event)
    {
        WebhookSender current=sender;
        if (current!=null) current.send(config.webhook().trim(),config.code().trim(),event);
    }
    private void achievement(String kind,String title,String tier)
    {
        if (!sharing() || title==null || title.isBlank()) return;
        String key=kind+":"+title;long now=System.currentTimeMillis();
        recent.entrySet().removeIf(entry -> entry.getValue()<now-30000);
        if (recent.containsKey(key)) return;
        recent.put(key,now);
        Map<String,Object> event=event(kind);event.put("title",title);event.put("tier",tier);
        if (kind.equals("collection") || kind.equals("pet"))
        {
            Integer itemId=uniques.itemId(title);
            if (itemId!=null) event.put("item_id",itemId);
        }
        send(event);
    }
    @Subscribe public void onConfigChanged(ConfigChanged change)
    {
        if (!change.getGroup().equals(SnowdropConfig.GROUP)) return;
        if (change.getKey().equals("showSidebar")) updateSidebar(false);
        else if (sender!=null) sender.clear();
    }
    @Subscribe public void onProfileChanged(ProfileChanged change)
    {
        if (sender!=null) sender.clear();
        reset();
        updateSidebar(true);
    }
    @Subscribe public void onGameStateChanged(GameStateChanged change)
    {
        if (change.getGameState()==GameState.LOGIN_SCREEN || change.getGameState()==GameState.LOGGING_IN
            || change.getGameState()==GameState.HOPPING) reset();
        if (change.getGameState()==GameState.LOGGED_IN) questDirty=true;
    }
    @Subscribe public void onLootReceived(LootReceived loot)
    {
        if (!sharing() || loot.getType().name().equals("PLAYER")) return;
        List<Map<String,Object>> batch=new ArrayList<>();
        for (ItemStack stack:loot.getItems())
        {
            if (stack.getQuantity()<=0) continue;
            int id=items.canonicalize(stack.getId());String name=items.getItemComposition(id).getName();
            Map<String,Object> item=new HashMap<>();item.put("id",id);item.put("name",name);item.put("quantity",stack.getQuantity());
            item.put("price",Math.max(0,items.getItemPrice(id)));item.put("unique",uniques.isUnique(id));batch.add(item);
            if (uniques.isPet(name)) petName=name;
            if (batch.size()==4) { lootBatch(loot.getName(),batch);batch=new ArrayList<>(); }
        }
        if (!batch.isEmpty()) lootBatch(loot.getName(),batch);
    }
    private void lootBatch(String source,List<Map<String,Object>> batch)
    {
        Map<String,Object> event=event("loot");event.put("source",source);event.put("items",batch);send(event);
    }
    @Subscribe public void onChatMessage(ChatMessage chat)
    {
        if (!sharing()) return;
        if (chat.getType()!=ChatMessageType.GAMEMESSAGE && chat.getType()!=ChatMessageType.SPAM) return;
        String text=Text.removeTags(chat.getMessage());Map<String,String> parsed=GameMessages.parse(text);
        if (parsed!=null)
        {
            if (parsed.get("kind").equals("collection") && uniques.isPet(parsed.get("title"))) petName=parsed.get("title");
            achievement(parsed.get("kind"),parsed.get("title"),parsed.get("tier"));
        }
        if (text.startsWith("Untradeable drop: "))
        {
            String name=text.substring("Untradeable drop: ".length());if (uniques.isPet(name)) petName=name;
        }
        if (GameMessages.pet(text)) petTicks=5;
    }
    @Subscribe public void onScriptPostFired(ScriptPostFired script)
    {
        if (!sharing() || script.getScriptId()!=ScriptID.NOTIFICATION_DELAY) return;
        String title=client.getVarcStrValue(VarClientID.NOTIFICATION_TITLE);
        String message=client.getVarcStrValue(VarClientID.NOTIFICATION_MAIN);
        if ("Collection log".equalsIgnoreCase(title) && message!=null)
        {
            String name=Text.removeTags(message).replaceFirst("^New item:\\s*","");
            if (uniques.isPet(name)) petName=name;
            achievement("collection",name,"");
        }
    }
    @Subscribe public void onVarbitChanged(VarbitChanged change) { questDirty=true; }
    private void baselineLevels()
    {
        if (rsn().isEmpty()) return;
        Map<Skill,Integer> snapshot=new EnumMap<>(Skill.class);
        for (Skill skill:Skill.values())
        {
            int level=client.getRealSkillLevel(skill);
            if (level<1) return; // Login packets are not complete yet.
            snapshot.put(skill,Math.min(99,level));
        }
        levels.clear();levels.putAll(snapshot);levelAccount=rsn();
    }
    private void levelEvent(String skill,int previous,int level,int maximum)
    {
        if (!sharing()) return;
        Map<String,Object> event=event("level");
        event.put("skill",skill);event.put("previous_level",previous);
        event.put("level",level);event.put("maximum",maximum);
        event.put("title",(skill.equals("Overall")?"Total level":skill)+" "+level);
        send(event);
    }
    @Subscribe public void onStatChanged(StatChanged change)
    {
        // All real increases go to the bridge. Public milestones belong to the bot.
        if (!active || client.getGameState()!=GameState.LOGGED_IN || levels.isEmpty()
            || !levelAccount.equals(rsn()) || change.getSkill()==null) return;
        Skill skill=change.getSkill();Integer previous=levels.get(skill);
        int level=Math.min(99,change.getLevel());
        if (previous==null || level<=previous) return; // XP-only updates, boosts and drains.
        int total=levels.values().stream().mapToInt(Integer::intValue).sum();
        levels.put(skill,level);
        for (int gained=previous+1;gained<=level;gained++)
        {
            levelEvent(skill.getName(),gained-1,gained,99);
            levelEvent("Overall",total,total+1,levels.size()*99);
            total++;
        }
    }
    @Subscribe public void onGameTick(GameTick tick)
    {
        if (client.getGameState()!=GameState.LOGGED_IN) return;
        if (levels.isEmpty() || !levelAccount.equals(rsn())) baselineLevels();
        ticks++;
        if (ticks%20==1)
        {
            try { if (!uniques.load(client,items)) status("Collection-log data is not ready yet. Retrying shortly."); }
            catch (RuntimeException ex) { status("Unique detection needs an in-game check. Other notifications remain available."); }
        }
        if (petTicks>0 && --petTicks==0) { achievement("pet",petName,"");petName="A new pet"; }
        if (questDirty && ticks%5==0)
        {
            questDirty=false;
            for (Quest quest:Quest.values())
            {
                QuestState current=quest.getState(client);QuestState previous=quests.put(quest,current);
                if (previous!=null && previous!=QuestState.FINISHED && current==QuestState.FINISHED) achievement("quest",quest.getName(),"");
            }
        }
    }
}
