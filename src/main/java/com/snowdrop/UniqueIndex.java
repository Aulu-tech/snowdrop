package com.snowdrop;

import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.StructComposition;
import net.runelite.client.game.ItemManager;

final class UniqueIndex
{
    // Collection-log cache schema, not account data. No named API constants exist.
    private static final int[] TABS={471,472,473,474,475};
    private static final int TAB_PAGES=683, PAGE_ITEMS=690, PAGE_NAME=689;
    private final Set<Integer> ids=new HashSet<>();
    private final Set<String> pets=new HashSet<>();
    private final Map<String,Integer> namedItems=new HashMap<>();
    private boolean loaded;
    boolean load(Client client, ItemManager items)
    {
        if (loaded) return true;
        Set<Integer> fresh=new HashSet<>();Set<String> petNames=new HashSet<>();
        Map<String,Integer> names=new HashMap<>();
        for (int tab:TABS)
        {
            StructComposition structure=client.getStructComposition(tab);
            if (structure==null) return false;
            int pagesId=structure.getIntValue(TAB_PAGES);
            if (pagesId<=0) return false;
            EnumComposition pages=client.getEnum(pagesId);
            if (pages==null || pages.getIntVals()==null) return false;
            for (int page:pages.getIntVals())
            {
                StructComposition pageData=client.getStructComposition(page);
                int listId=pageData.getIntValue(PAGE_ITEMS);
                if (listId<=0) continue;
                EnumComposition list=client.getEnum(listId);
                if (list==null || list.getIntVals()==null) continue;
                boolean petPage=pageData.getStringValue(PAGE_NAME).toLowerCase(java.util.Locale.ROOT).contains("pets");
                for (int id:list.getIntVals()) if (id>0)
                {
                    fresh.add(items.canonicalize(id));
                    names.putIfAbsent(items.getItemComposition(id).getName().toLowerCase(Locale.ROOT),items.canonicalize(id));
                    if (petPage) petNames.add(items.getItemComposition(id).getName());
                }
            }
        }
        if (fresh.size()<500) return false;
        ids.addAll(fresh);pets.addAll(petNames);namedItems.putAll(names);loaded=true;return true;
    }
    boolean isUnique(int id) { return ids.contains(id); }
    boolean isPet(String name) { return pets.contains(name); }
    Integer itemId(String name) { return namedItems.get(name.toLowerCase(Locale.ROOT)); }
}
