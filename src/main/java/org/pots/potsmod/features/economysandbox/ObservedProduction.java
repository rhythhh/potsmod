package org.pots.potsmod.features.economysandbox;

import com.google.gson.*;
import com.wynntils.models.territories.type.GuildResource;
import java.util.*;

/** Known per-hour values from the import, anchored to the editable practice setup at capture time. */
final class ObservedProduction {
    private ObservedProduction(){}
    static double factor(EconomySandboxState s,EconomyTerritoryState t,GuildResource r){
        boolean em=r==GuildResource.EMERALD;
        return (1+s.getTreasuryBonus(t.getName()))*(em?EconomySandboxData.EMERALD_MODIFIERS:EconomySandboxData.RESOURCE_MODIFIERS)
            .get(t.getUpgradeLevel(em?EconomySandboxData.SandboxUpgrade.EFFICIENT_EMERALDS:EconomySandboxData.SandboxUpgrade.EFFICIENT_RESOURCES))
            *EconomySandboxData.RATE_MODIFIERS.get(t.getUpgradeLevel(em?EconomySandboxData.SandboxUpgrade.EMERALD_RATE:EconomySandboxData.SandboxUpgrade.RESOURCE_RATE));
    }
    static void capture(EconomySandboxState s,EconomyTerritoryState t,Map<GuildResource,Integer> values){
        t.seenRates.clear();t.seenFactors.clear();
        values.forEach((r,v)->{if(v>=0&&v<=10_000_000){t.seenRates.put(r,v);t.seenFactors.put(r,factor(s,t,r));}});
    }
    static int orFallback(int model,EconomySandboxState s,String name,GuildResource r){Integer rate=value(s,name,r);return rate==null?model:rate;}
    static Integer value(EconomySandboxState s,String name,GuildResource r){
        EconomyTerritoryState t=s.getTerritory(name); if(t==null)return null;
        Integer rate=t.seenRates.get(r); Double ref=t.seenFactors.get(r);
        if(rate==null || ref==null || ref<=0 || !Double.isFinite(ref))return null;
        return (int)Math.min(Integer.MAX_VALUE,Math.round((double)rate*factor(s,t,r)/ref));
    }
    static int modelCapacity(EconomyTerritoryState t,GuildResource r){
        return r==GuildResource.EMERALD?EconomySandboxData.getEmeraldStorageCap(t.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.EMERALD_STORAGE),t.isHq()):EconomySandboxData.getResourceStorageCap(t.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.RESOURCE_STORAGE),t.isHq());
    }
    static void captureStorage(EconomySandboxState s,EconomyTerritoryState t,Map<GuildResource,ImportRow.Storage> values){
        t.seenStorage.clear();t.seenStorageBase.clear();for(var v:values.entrySet()){t.seenStorage.put(v.getKey(),v.getValue());t.seenStorageBase.put(v.getKey(),modelCapacity(t,v.getKey()));}
    }
    static int storageOrFallback(int model,EconomySandboxState s,String name,GuildResource r){
        EconomyTerritoryState t=s.getTerritory(name);if(t==null)return model;var seen=t.seenStorage.get(r);
        return seen!=null&&Objects.equals(t.seenStorageBase.get(r),model)?seen.limit():model;
    }
    static JsonObject save(JsonObject root,EconomySandboxState s,String label){
        if(!"autosave".equals(label))return root; // do not silently expand data in shared loadout codes
        JsonObject ts=root.getAsJsonObject("territories");if(ts==null)return root;
        for(var e:s.getTerritories().entrySet()){
            EconomyTerritoryState t=e.getValue();if((t.seenRates.isEmpty()&&t.seenStorage.isEmpty()) || !ts.has(e.getKey()))continue;
            JsonObject rates=new JsonObject();
            for(var k:t.seenRates.keySet()){if(!t.seenFactors.containsKey(k))continue;JsonArray a=new JsonArray();a.add(t.seenRates.get(k));a.add(t.seenFactors.get(k));rates.add(k.name(),a);}
            JsonObject dest=ts.getAsJsonObject(e.getKey());dest.add("observedHourly",rates);
            JsonObject caps=new JsonObject();for(var v:t.seenStorage.entrySet())if(t.seenStorageBase.containsKey(v.getKey())){JsonArray a=new JsonArray();a.add(v.getValue().stored());a.add(v.getValue().limit());a.add(t.seenStorageBase.get(v.getKey()));caps.add(v.getKey().name(),a);} dest.add("observedStorage",caps);
        }return root;
    }
    static EconomySandboxState load(EconomySandboxState s,JsonObject root,boolean local){
        if(!local)return s;
        JsonObject ts=root.getAsJsonObject("territories");if(ts==null)return s;
        for(var e:s.getTerritories().entrySet()){
            JsonElement t=ts.get(e.getKey());if(t==null||!t.isJsonObject())continue;
            JsonElement caps=t.getAsJsonObject().get("observedStorage");
            if(caps!=null&&caps.isJsonObject())for(var k:GuildResource.values())try{
                JsonArray a=caps.getAsJsonObject().getAsJsonArray(k.name());if(a==null||a.size()!=3)continue;
                int stored=a.get(0).getAsBigDecimal().intValueExact(),limit=a.get(1).getAsBigDecimal().intValueExact(),base=a.get(2).getAsBigDecimal().intValueExact();
                if(stored>=0&&limit>0&&limit<=10_000_000&&base>0){e.getValue().seenStorage.put(k,new ImportRow.Storage(stored,limit));e.getValue().seenStorageBase.put(k,base);}
            }catch(RuntimeException malformed){}
            JsonElement rates=t.getAsJsonObject().get("observedHourly");if(rates==null||!rates.isJsonObject())continue;
            for(var k:GuildResource.values())try{
                JsonElement pair=rates.getAsJsonObject().get(k.name());if(pair==null||!pair.isJsonArray())continue; JsonArray a=pair.getAsJsonArray();
                if(a.size()!=2 || !a.get(0).isJsonPrimitive()||!a.get(1).isJsonPrimitive()||!a.get(0).getAsJsonPrimitive().isNumber()||!a.get(1).getAsJsonPrimitive().isNumber())continue;
                int v=a.get(0).getAsBigDecimal().intValueExact();double f=a.get(1).getAsDouble();
                if(v<0||v>10_000_000||f<0.01||f>10_000||!Double.isFinite(f))continue;
                e.getValue().seenRates.put(k,v);e.getValue().seenFactors.put(k,f);
            }catch(RuntimeException malformed){/* Bad local metadata must not destroy the valid practice setup. */}
        }return s;
    }
}
