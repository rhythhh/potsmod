package org.pots.potsmod.features.economysandbox;

import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.pots.potsmod.managers.TerritoryBaseManager;

/** Only called for actual server container items in a bound /gu manage > Territories window. */
record ImportRow(String name, boolean hq, float treasuryBonus, Map<TerritoryUpgrade,Integer> upgrades,
                 Map<GuildResource,Integer> production, Map<GuildResource,Storage> storage, boolean glyphMarker) {
    record Storage(int stored,int limit){}
    ImportRow(String name,boolean hq,float treasury,Map<TerritoryUpgrade,Integer> upgrades,Map<GuildResource,Integer> production) {
        this(name,hq,treasury,upgrades,production,Map.of(),false);
    }
    ImportRow(String name,boolean hq,float treasury,Map<TerritoryUpgrade,Integer> upgrades) {
        this(name,hq,treasury,upgrades,Map.of());
    }
    private static final Pattern MARKUP=Pattern.compile("(?i)§[0-9a-fk-orx]|[\\p{Cf}\\p{Co}]");
    private static final Pattern SPACES=Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern HQ=Pattern.compile("(?i)\\s*\\(\\s*HQ\\s*\\)\\s*$");
    private static final Pattern GEN=Pattern.compile("(?i)(?:^|[\\s+])\\+?([0-9][0-9,]*)\\s+(emeralds?|ore|wood|fish|crops?)\\s+(?:per\\s+hour|/h)\\s*$");
    private static final Pattern STORE=Pattern.compile("(?i)^(.*?)\\s*([0-9][0-9,]*)\\s*/\\s*([0-9][0-9,]*)\\s+stored$");
    private static final Pattern TREAS=Pattern.compile("(?i).*?treasury bonus\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)\\s*%$");
    private static final Pattern UPGRADE=Pattern.compile("(?i)^(?:[-•–]\\s*)?(.+?)\\s*\\[\\s*(?:lv\\.?|level)\\s*(\\d{1,2})\\s*]$");
    private static final Pattern LEVEL=Pattern.compile("(?i)\\[\\s*(?:lv|level)");
    static String clean(String text) {
        return SPACES.matcher(Normalizer.normalize(MARKUP.matcher(text).replaceAll(""),Normalizer.Form.NFKC)).replaceAll(" ").strip();
    }
    static Optional<ImportRow> read(ItemStack stack) {
        ItemLore lore=stack.get(DataComponents.LORE);
        if(lore==null || lore.lines().isEmpty())return Optional.empty();
        return decode(stack.getHoverName().getString(),lore.lines().stream().map(Component::getString).toList());
    }
    static int storageLevel(GuildResource resource,int limit,boolean hq){
        for(int i=0;i<7;i++){
            int cap=resource==GuildResource.EMERALD?EconomySandboxData.getEmeraldStorageCap(i,hq):EconomySandboxData.getResourceStorageCap(i,hq);
            if(cap==limit)return i;
        }
        return -1;
    }
    static Optional<ImportRow> decode(String label,List<String> lore) {
        if(lore.isEmpty() || lore.size()>256)return Optional.empty();
        List<String> lines=lore.stream().map(ImportRow::clean).filter(s->!s.isEmpty()).toList();
        if(lines.isEmpty() || !Set.of("left-click to view territory","click to select","click to unselect").contains(lines.getLast().toLowerCase(Locale.ROOT)))return Optional.empty();
        String name=clean(label).replaceFirst("^\\[!\\]\\s*",""); Matcher hit=HQ.matcher(name);boolean hq=hit.find();
        if(hq)name=name.substring(0,hit.start()).strip();
        if(name.isEmpty() || name.length()>96 || name.codePoints().anyMatch(Character::isISOControl))return Optional.empty();
        String canonical=TerritoryBaseManager.canonicalName(name);
        boolean glyph=canonical!=null && name.matches("(?s)^.*?À.*") && !canonical.equals(name);
        var storage=new EnumMap<GuildResource,Storage>(GuildResource.class);
        boolean witnessed=false;float treasury=-1;
        var levels=new EnumMap<TerritoryUpgrade,Integer>(TerritoryUpgrade.class);
        var rates=new EnumMap<GuildResource,Integer>(GuildResource.class);
        for(String line:lines){
            Matcher g=GEN.matcher(line), t=TREAS.matcher(line),u=UPGRADE.matcher(line);
            if(g.find()){
                long v;
                try{v=Long.parseLong(g.group(1).replace(",",""));}catch(NumberFormatException e){throw new IllegalArgumentException("Invalid production in "+name);}
                String id=g.group(2).toUpperCase(Locale.ROOT);if(id.equals("EMERALDS")||id.equals("CROPS"))id=id.substring(0,id.length()-1);
                GuildResource r=GuildResource.valueOf(id);
                if(v>10_000_000L || rates.putIfAbsent(r,(int)v)!=null)throw new IllegalArgumentException("Invalid or duplicate production in "+name);
                witnessed=true;
            }else if(t.matches()){
                treasury=Float.parseFloat(t.group(1));if(!Float.isFinite(treasury)||treasury>1000)throw new IllegalArgumentException("Invalid treasury in "+name);witnessed=true;
            }else if(STORE.matcher(line).matches()){
                witnessed=true;Matcher cap=STORE.matcher(line);cap.matches();
                String symbol=cap.group(1).strip().toLowerCase(Locale.ROOT);
                // Wynntils' own TerritoryAnnotator recognizes these four resource
                // glyphs (NFKC normalizes them into B/C/K/J); emerald has no icon.
                GuildResource key=switch(symbol){case "", "emerald", "emeralds"->GuildResource.EMERALD;case "b","ore"->GuildResource.ORE;case "c","wood"->GuildResource.WOOD;case "k","fish"->GuildResource.FISH;case "j","crop","crops"->GuildResource.CROP;default->null;};
                if(key!=null)try{
                    int stored=Integer.parseInt(cap.group(2).replace(",","")),limit=Integer.parseInt(cap.group(3).replace(",",""));
                    if(stored>=0&&limit>0&&limit<=10_000_000)storage.putIfAbsent(key,new Storage(stored,limit));
                }catch(NumberFormatException ignored){}
            }
            else if(u.matches()){
                TerritoryUpgrade up=TerritoryUpgrade.fromName(u.group(1).strip()); int level=Integer.parseInt(u.group(2));
                if(up==null || level>=up.getLevels().length || levels.putIfAbsent(up,level)!=null)
                    throw new IllegalArgumentException("Unknown upgrade or level in "+name+": "+u.group(1)+" "+level);
            }else if(LEVEL.matcher(line).find()){throw new IllegalArgumentException("Unreadable upgrade in "+name);}
        }
        // Do not call Wynntils' optional, style-sensitive global item annotator here.
        // The freshly witnessed server tooltip above already contains every displayed value.
        // The literal glyph may not be a semantic HQ label on its own. Establish
        // HQ from actual storage values when no explicit (HQ) text remains.
        boolean normalCap=false,hqCap=false;
        for(var e:storage.entrySet()){
            normalCap|=storageLevel(e.getKey(),e.getValue().limit(),false)>=0;
            hqCap|=storageLevel(e.getKey(),e.getValue().limit(),true)>=0;
        }
        hq|=hqCap&&!normalCap;
        return witnessed?Optional.of(new ImportRow(canonical==null?name:canonical,hq,treasury,Map.copyOf(levels),Map.copyOf(rates),Map.copyOf(storage),glyph)):Optional.empty();
    }
}
