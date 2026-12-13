package com.snowdrop;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

final class WebhookSender
{
    private final OkHttpClient http;
    private final Gson gson;
    private final ScheduledExecutorService executor;
    private final Consumer<String> status;
    private final Deque<Pending> queue = new ArrayDeque<>();
    private Call active;
    private ScheduledFuture<?> retry;
    private boolean closed;
    private long generation;
    private static final class Pending
    {
        final HttpUrl url; final String body; int attempts;
        Pending(HttpUrl url, String body) { this.url=url; this.body=body; }
    }
    WebhookSender(OkHttpClient http, Gson gson, ScheduledExecutorService executor, Consumer<String> status)
    {
        this.http=http.newBuilder().followRedirects(false).followSslRedirects(false).callTimeout(15,TimeUnit.SECONDS).build();
        this.gson=gson; this.executor=executor; this.status=status;
    }
    static HttpUrl validateUrl(String value)
    {
        HttpUrl url=HttpUrl.parse(value.trim());
        if (url==null || !url.isHttps() || !url.host().equals("discord.com") || url.port()!=443
            || !url.username().isEmpty() || !url.password().isEmpty() || url.query()!=null || url.fragment()!=null
            || !url.encodedPath().matches("/api(?:/v10)?/webhooks/[0-9]{15,22}/[A-Za-z0-9_-]{50,100}"))
        { throw new IllegalArgumentException("Paste the Discord webhook from the Link account button in Discord."); }
        return url.newBuilder().addQueryParameter("wait","true").build();
    }
    synchronized boolean send(String webhook, String code, Map<String,Object> event)
    {
        if (closed) return false;
        if (!code.matches("[A-Za-z0-9_-]{32,64}")) { status.accept("Paste your private Snowdrop CC code first."); return false; }
        HttpUrl url;
        try { url=validateUrl(webhook); }
        catch (IllegalArgumentException ex) { status.accept(ex.getMessage()); return false; }
        event.put("code",code);
        String content=gson.toJson(event);
        if (content.length()>1950) { status.accept("An oversized event was skipped."); return false; }
        if (queue.size()>=1000) { status.accept("Connection busy. Some events could not be queued."); return false; }
        queue.add(new Pending(url,gson.toJson(Map.of("content",content,"allowed_mentions",Map.of("parse",List.of())))));
        if (active==null && retry==null) next();
        return true;
    }
    private synchronized void next()
    {
        if (closed || queue.isEmpty()) return;
        Pending pending=queue.peek(); long current=generation;
        active=http.newCall(new Request.Builder().url(pending.url).post(RequestBody.create(MediaType.parse("application/json; charset=utf-8"),pending.body)).build());
        active.enqueue(new Callback()
        {
            @Override public void onFailure(Call call, IOException exception) { complete(current,pending,0,2); }
            @Override public void onResponse(Call call, Response response)
            {
                try (Response ignored=response)
                {
                    double delay=2;
                    if (response.code()==429 && response.body()!=null)
                    {
                        try { JsonObject body=gson.fromJson(response.body().string(),JsonObject.class); delay=body.get("retry_after").getAsDouble(); }
                        catch (Exception ignoredBody) { delay=5; }
                    }
                    complete(current,pending,response.code(),delay);
                }
            }
        });
    }
    private synchronized void complete(long current, Pending pending, int code, double delay)
    {
        if (closed || current!=generation || queue.peek()!=pending) return;
        active=null;
        if ((code==0 || code==429 || code>=500) && ++pending.attempts<5)
        {
            status.accept("Discord is busy. Retrying shortly…");
            retry=executor.schedule(() -> { synchronized(this) { retry=null; next(); } },Math.max(1,Math.min(60,(long)Math.ceil(delay*pending.attempts))),TimeUnit.SECONDS);
            return;
        }
        queue.remove();
        status.accept(code>=200 && code<300 ? "Sent to Snowdrop CC. Check Discord for the result." : "Could not send. Check your link or try again.");
        if (!queue.isEmpty()) retry=executor.schedule(() -> { synchronized(this) { retry=null; next(); } },500,TimeUnit.MILLISECONDS);
    }
    synchronized void clear()
    {
        generation++;
        if (active!=null) active.cancel();
        if (retry!=null) retry.cancel(false);
        active=null; retry=null; queue.clear();
    }
    synchronized void close() { closed=true; clear(); }
}
