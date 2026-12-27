package org.pots.potsmod.features.economysandbox;

import com.google.gson.*;
import com.wynntils.models.territories.type.GuildResource;
import java.io.InputStream;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.pots.potsmod.managers.TerritoryBaseManager;

/** Optional supplement for resource types absent from the container tooltip. Never supplies upgrade levels.
 * Client only uses rows from the exact complete menu roster, same guild and same HQ. */
final class GuildImportSnapshot {
    private static volatile CompletableFuture<Map<String,Info>> pending;
    private static volatile long started;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Potsmod-EcoRates");t.setDaemon(true);return t;});
    record Info(String guild,boolean hq,Map<GuildResource,Integer> production){}
    static void start(){
        // Repeated clicks share an in-flight lookup (or a recent completed one).
        if(pending!=null && System.nanoTime()-started<10_000_000_000L)return;
        started=System.nanoTime(); pending=CompletableFuture.supplyAsync(()->{
            HttpURLConnection c=null;
            try {
                c=(HttpURLConnection)URI.create("https://api.wynncraft.com/v3/guild/list/territory").toURL().openConnection();
                c.setInstanceFollowRedirects(false);c.setConnectTimeout(2000);c.setReadTimeout(3500);
                c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","Potsmod Eco Practice");
                if(c.getResponseCode()!=200)return Map.of();
                try(InputStream in=c.getInputStream()){byte[] raw=in.readNBytes(2_000_001);return raw.length>2_000_000?Map.of():decode(raw);}
            }catch(Exception unavailable){return Map.of();}finally{if(c!=null)c.disconnect();}
        },worker);
    }
    static Map<String,Info> decode(byte[] raw){
        JsonObject doc=JsonParser.parseString(new String(raw,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        Map<String,Info> out=new HashMap<>();
        for(var e:doc.entrySet())try{
            JsonObject row=e.getValue().getAsJsonObject();
            String guild=row.getAsJsonObject("guild").get("name").getAsString(); boolean hq=row.get("hq").getAsBoolean();
            EnumMap<GuildResource,Integer> rr=new EnumMap<>(GuildResource.class);
            for(JsonElement res:row.getAsJsonArray("resources")){
                JsonObject r=res.getAsJsonObject(); GuildResource k=GuildResource.valueOf(r.get("type").getAsString());
                int n=r.get("generation").getAsBigDecimal().intValueExact();
                if(n<0||n>10_000_000||rr.putIfAbsent(k,n)!=null)throw new IllegalArgumentException();
            }
            if(rr.size()==GuildResource.values().length)out.put(e.getKey(),new Info(guild,hq,Map.copyOf(rr)));
        }catch(RuntimeException malformed){/* Unknown format is never a measured zero. */}
        return Map.copyOf(out);
    }
    static Collection<ImportRow> supplement(Collection<ImportRow> rows,String guild) {
        var f=pending;if(f==null||!f.isDone()||System.nanoTime()-started>45_000_000_000L)return rows;
        return supplement(rows,guild,f.getNow(Map.of()));
    }
    static Collection<ImportRow> supplement(Collection<ImportRow> rows,String guild,Map<String,Info> snapshot) {
        if(guild==null||guild.isBlank()||snapshot.isEmpty())return rows;
        Map<String,Info> owned=new HashMap<>();snapshot.forEach((n,info)->{if(guild.equalsIgnoreCase(info.guild()))owned.put(n,info);});
        if(owned.size()!=rows.size())return rows;
        // Exact full ownership + a single API HQ resolves glyph-only headings.
        long explicitHq=rows.stream().filter(ImportRow::hq).count();
        if(explicitHq>1 || owned.values().stream().filter(Info::hq).count()!=1)return rows;
        List<ImportRow> result=new ArrayList<>(rows.size());Set<String> seen=new HashSet<>();
        for(ImportRow row:rows){
            String name=TerritoryBaseManager.canonicalName(row.name());Info info=owned.get(name);
            if(info==null || !seen.add(name) || (explicitHq>0&&info.hq()!=row.hq()))return rows;
            // Do not blend different economic configurations during a raid, capture or upgrade change.
            for(var kv:row.production().entrySet())if(!Objects.equals(kv.getValue(),info.production().get(kv.getKey())))return rows;
            var map=new EnumMap<GuildResource,Integer>(GuildResource.class);map.putAll(info.production());map.putAll(row.production());
            result.add(new ImportRow(name,info.hq(),row.treasuryBonus(),row.upgrades(),Map.copyOf(map),row.storage(),row.glyphMarker()));
        }return result;
    }
    static String error(RuntimeException ex) {
        String desc=ex instanceof IllegalArgumentException?Objects.toString(ex.getMessage(),""):ex.getClass().getSimpleName();
        desc=desc.replaceAll("[\\p{Cntrl}§]"," ").strip();if(desc.length()>105)desc=desc.substring(0,105);
        return "Import failed: "+(desc.isBlank()?"unreadable territory data":desc)+". Previous setup kept.";
    }
    private static GuildResource missing(ImportRow row) {
        var base=TerritoryBaseManager.getTerritory(row.name());if(base==null)return null; // stage reports the name precisely
        for(var r:GuildResource.values())if(base.getProduction(r)>0&&!row.production().containsKey(r))return r;
        return null;
    }
    static ImportPages.Move consider(ImportPages<ImportRow> pages,Map<String,ImportRow> current,boolean prev,boolean next,boolean auth,int expected){
        // Wait off the game thread only: recheck on subsequent ticks before committing a final page.
        // Confirmed numbers from menu alone never wait for the public API.
        var f=pending;
        if(!next&&auth&&f!=null&&!f.isDone()&&System.nanoTime()-started<6_000_000_000L){
            for(var row:current.values())if(missing(row)!=null)return ImportPages.Move.WAIT;
            for(var row:pages.collected())if(missing(row)!=null)return ImportPages.Move.WAIT;
        }
        return pages.consider(current,prev,next,auth,expected);
    }
    static EconomySandboxState stage(Collection<ImportRow> rows,EconomySandboxState previous,String guild){
        var measurements=supplement(rows,guild);
        long unknown=measurements.stream().filter(row->missing(row)!=null).count();
        if(unknown>0)org.pots.potsmod.PotsmodClient.LOGGER.warn("Eco Practice: {} territories have missing observed resource rates; only those rates use editable model estimates.",unknown);
        // Keep a valid full menu roster even when a tooltip omits a producing
        // resource. The existing base-catalog calculation is an estimate,
        // never inserted into the measured-rate map.

        return GuildImportRoster.stage(measurements,previous);
    }
}
