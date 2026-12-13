package com.snowdrop;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.ItemComposition;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.http.api.loottracker.LootRecordType;
import net.runelite.api.Skill;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SnowdropLevelsTest
{
    private final SnowdropPlugin plugin=new SnowdropPlugin();
    private final Client client=mock(Client.class);
    private final List<JsonObject> sent=new CopyOnWriteArrayList<>();
    private final Gson gson=new Gson();
    private OkHttpClient http;
    private ScheduledExecutorService executor;
    private SnowdropConfig config;

    private void inject(String name,Object value) throws Exception
    {
        Field field=SnowdropPlugin.class.getDeclaredField(name);
        field.setAccessible(true);field.set(plugin,value);
    }
    @Before public void setup() throws Exception
    {
        Player player=mock(Player.class);when(player.getName()).thenReturn("Test Player");
        when(client.getLocalPlayer()).thenReturn(player);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        for (Skill skill:Skill.values()) when(client.getRealSkillLevel(skill)).thenReturn(50);
        config=new SnowdropConfig(){
            public String code(){return "a".repeat(32);}
            public String webhook(){return "https://discord.com/api/webhooks/123456789012345678/"+"b".repeat(60);}
            public String approvedConnection(){return ConnectionConsent.fingerprint(code(),webhook());}
            public boolean showSidebar(){return false;}
        };
        // Intercept locally before networking. No request reaches Discord.
        http=new OkHttpClient.Builder().addInterceptor(chain -> {
            Buffer body=new Buffer();chain.request().body().writeTo(body);
            JsonObject envelope=gson.fromJson(body.readUtf8(),JsonObject.class);
            sent.add(gson.fromJson(envelope.get("content").getAsString(),JsonObject.class));
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(204).message("No Content").body(ResponseBody.create(null,"")).build();
        }).build();
        inject("client",client);inject("config",config);inject("http",http);inject("gson",gson);
        executor=Executors.newSingleThreadScheduledExecutor();
        inject("executor",executor);plugin.startUp();
    }
    @After public void cleanup()
    {
        plugin.shutDown();
        if (executor!=null) executor.shutdownNow();
        if (http!=null) { http.dispatcher().executorService().shutdownNow();http.connectionPool().evictAll(); }
    }
    private void chat(ChatMessageType type,String text)
    {
        plugin.onChatMessage(new ChatMessage(null,type,"",text,"Snowdrop",0));
    }
    private void awaitSent(int count) throws Exception
    {
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        while (sent.size()<count && System.nanoTime()<deadline) Thread.sleep(10);
        assertEquals(count,sent.size());
    }
    private void assertNothingQueued() throws Exception
    {
        Field recent=SnowdropPlugin.class.getDeclaredField("recent");recent.setAccessible(true);
        assertTrue(((Map<?,?>)recent.get(plugin)).isEmpty());assertTrue(sent.isEmpty());
    }
    private void baseline() throws Exception
    {
        inject("ticks",1);plugin.onGameTick(new GameTick());
    }
    private void stat(Skill skill,int level,int boosted)
    {
        when(client.getRealSkillLevel(skill)).thenReturn(level);
        plugin.onStatChanged(new StatChanged(skill,1000000,level,boosted));
    }
    @Test public void sendsEverySkillAndTotalIncreaseWithoutClanBroadcasts() throws Exception
    {
        baseline();int total=Skill.values().length*50;
        stat(Skill.FISHING,51,51);stat(Skill.FISHING,51,60);
        stat(Skill.FISHING,52,52);
        awaitSent(4);
        assertEquals("Fishing 51",sent.get(0).get("title").getAsString());
        assertEquals("Total level "+(total+1),sent.get(1).get("title").getAsString());
        assertEquals("Fishing 52",sent.get(2).get("title").getAsString());
        assertEquals(total+2,sent.get(3).get("level").getAsInt());
        assertEquals(50,sent.get(0).get("previous_level").getAsInt());
        assertEquals("Fishing",sent.get(0).get("skill").getAsString());
    }
    @Test public void sendsEveryCrossedLevelFromLargeXpRewardAcrossSkills() throws Exception
    {
        baseline();int total=Skill.values().length*50;
        stat(Skill.ATTACK,53,53);stat(Skill.STRENGTH,51,51);
        awaitSent(8);
        for (int i=0;i<4;i++)
            assertEquals(total+i+1,sent.get(i*2+1).get("level").getAsInt());
        assertEquals("Attack 51",sent.get(0).get("title").getAsString());
        assertEquals("Attack 53",sent.get(4).get("title").getAsString());
        assertEquals("Strength 51",sent.get(6).get("title").getAsString());
    }
    @Test public void ignoresBoostsDrainsXpOnlyUpdatesAndClanMessages() throws Exception
    {
        baseline();stat(Skill.FISHING,50,60);stat(Skill.FISHING,50,40);
        chat(ChatMessageType.CLAN_MESSAGE,"Test Player has reached Fishing level 65.");
        chat(ChatMessageType.CLAN_CHAT,"Other Player has reached Fishing level 65.");
        assertNothingQueued();
    }
    @Test public void capsRealLevelsAt99WithoutVirtualLevelSpam() throws Exception
    {
        when(client.getRealSkillLevel(Skill.FISHING)).thenReturn(98);baseline();
        stat(Skill.FISHING,99,99);stat(Skill.FISHING,100,99);stat(Skill.FISHING,101,99);
        awaitSent(2);assertEquals("Fishing 99",sent.get(0).get("title").getAsString());
    }
    @Test public void noConsentNeverSendsOrBackfillsLevels() throws Exception
    {
        baseline();SnowdropConfig approved=config;
        inject("config",new SnowdropConfig(){});stat(Skill.FISHING,51,51);
        assertNothingQueued();inject("config",approved);stat(Skill.FISHING,52,52);
        awaitSent(2);assertEquals("Fishing 52",sent.get(0).get("title").getAsString());
    }
    @Test public void loginHopsAccountChangesAndIncompleteSnapshotsDoNotBackfill() throws Exception
    {
        stat(Skill.FISHING,70,70);baseline();assertNothingQueued();
        GameStateChanged hop=new GameStateChanged();hop.setGameState(GameState.HOPPING);
        plugin.onGameStateChanged(hop);stat(Skill.FISHING,80,80);baseline();
        assertNothingQueued();
        Player alternate=mock(Player.class);when(alternate.getName()).thenReturn("Alt");
        when(client.getLocalPlayer()).thenReturn(alternate);stat(Skill.FISHING,90,90);baseline();
        assertNothingQueued();
        plugin.onGameStateChanged(hop);when(client.getRealSkillLevel(Skill.ATTACK)).thenReturn(0);
        baseline();stat(Skill.FISHING,91,91);assertNothingQueued();
    }
    @Test public void newlyCompletedQuestIsSentWithoutBackfillingFinishedQuests() throws Exception
    {
        // Quest reads a script result; a stubbed result lets us exercise the existing poller.
        when(client.getIntStack()).thenReturn(new int[]{2});
        when(client.getIntStackSize()).thenReturn(1);
        inject("ticks",4);plugin.onGameTick(new GameTick());
        assertNothingQueued();
        Field questsField=SnowdropPlugin.class.getDeclaredField("quests");questsField.setAccessible(true);
        @SuppressWarnings("unchecked") Map<Quest,QuestState> quests=(Map<Quest,QuestState>)questsField.get(plugin);
        Quest quest=Quest.values()[0];
        quests.put(quest,QuestState.IN_PROGRESS);
        inject("questDirty",true);inject("ticks",9);plugin.onGameTick(new GameTick());
        awaitSent(1);assertEquals("quest",sent.get(0).get("kind").getAsString());
        assertEquals(quest.getName(),sent.get(0).get("title").getAsString());
        inject("questDirty",true);inject("ticks",14);plugin.onGameTick(new GameTick());
        assertEquals(1,sent.size());
    }
    @Test public void lowValueLootAndNonMilestoneAchievementsReachTheBridge() throws Exception
    {
        ItemManager items=mock(ItemManager.class);ItemComposition item=mock(ItemComposition.class);
        when(items.canonicalize(526)).thenReturn(526);when(items.getItemComposition(526)).thenReturn(item);
        when(item.getName()).thenReturn("Bones");when(items.getItemPrice(526)).thenReturn(1L);
        inject("items",items);
        plugin.onLootReceived(new LootReceived("Chicken",1,LootRecordType.NPC,List.of(new ItemStack(526,1)),1,null));
        chat(ChatMessageType.GAMEMESSAGE,"New item added to your collection log: Example item");
        chat(ChatMessageType.GAMEMESSAGE,"Congratulations, you've completed an easy combat task: Example task.");
        awaitSent(3);
        assertEquals(1,sent.get(0).getAsJsonArray("items").get(0).getAsJsonObject().get("price").getAsInt());
        assertEquals("collection",sent.get(1).get("kind").getAsString());
        assertEquals("combat",sent.get(2).get("kind").getAsString());
    }
}
