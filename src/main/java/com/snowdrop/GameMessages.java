package com.snowdrop;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class GameMessages
{
    private static final Pattern COLLECTION=Pattern.compile("^New item added to your collection log: (.+)$");
    private static final Pattern COMBAT=Pattern.compile("^Congratulations, you've completed an? (Easy|Medium|Hard|Elite|Master|Grandmaster) combat task: (.+)\\.$",Pattern.CASE_INSENSITIVE);
    static Map<String,String> parse(String text)
    {
        Matcher collection=COLLECTION.matcher(text);
        if (collection.matches()) return Map.of("kind","collection","title",collection.group(1),"tier","");
        Matcher combat=COMBAT.matcher(text);
        if (combat.matches()) return Map.of("kind","combat","title",combat.group(2).replaceFirst("\\s+\\(\\d+ points?\\)$",""),"tier",combat.group(1));
        return null;
    }
    static boolean pet(String text)
    {
        return text.startsWith("You have a funny feeling like you're being followed")
            || text.startsWith("You feel something weird sneaking into your backpack");
    }
}
