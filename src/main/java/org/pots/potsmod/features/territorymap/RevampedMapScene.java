package org.pots.potsmod.features.territorymap;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.services.map.pois.TerritoryPoi;
import java.util.*;
import org.pots.potsmod.features.TerritoryApiFeature;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.models.records.TerritoryBase;

/** Per-screen, client-thread snapshot. Pan, zoom, hover and animated war timers render each
 * frame, but none rebuild the owner index or a graph of every trade link. */
final class RevampedMapScene {
    private static final long RESAMPLE_NANOS = 1_000_000_000L; // catch upstream in-place changes
    record Tile(String name, TerritoryInfo bounds, MapOwnership.Owner owner, TerritoryInfo info) {
        int cx() { return (bounds.getStartX()+bounds.getEndX())/2; }
        int cz() { return (bounds.getStartZ()+bounds.getEndZ())/2; }
    }
    record Link(Tile a, Tile b, boolean sameGuild, boolean hq) {}
    record Pair(String a,String b) {
        static Pair of(String a,String b) { return a.compareTo(b) < 0 ? new Pair(a,b) : new Pair(b,a); }
    }
    final Map<String,Tile> byName = new LinkedHashMap<>();
    final List<Link> links = new ArrayList<>();
    Set<String> headquarters = Set.of();
    private Object lastPois,lastAdvancements;
    private long revision = Long.MIN_VALUE, capture = Long.MIN_VALUE, nextRecheck;
    private int count = -1;
    private boolean sampled;

    boolean refresh(Collection<TerritoryPoi> pois, Map<String,TerritoryPoi> advancements, TerritoryApiFeature feed, long now) {
        long liveRevision = feed == null ? 0L : feed.sceneRevision();
        long liveCapture = MapOwnership.captureRevision();
        int n = pois == null ? 0 : pois.size();
        if (sampled && lastPois == pois && lastAdvancements == advancements && count == n && revision == liveRevision && capture == liveCapture && now-nextRecheck<0L) return false;
        lastPois = pois; lastAdvancements = advancements; count = n; revision = liveRevision; capture = liveCapture;
        nextRecheck = now+RESAMPLE_NANOS; sampled = true;
        Map<String,TerritoryInfo> nativeRows = new LinkedHashMap<>();
        if (pois != null) for (TerritoryPoi poi : pois) if (poi!=null && poi.getName()!=null) nativeRows.put(poi.getName(),poi.getTerritoryInfo());
        // A fresh public snapshot can arrive before Wynntils' first list at sign-in.
        if (feed!=null) for (TerritoryInfo r : feed.freshRows()) if (r != null && r.getName()!=null) nativeRows.putIfAbsent(r.getName(),null);
        byName.clear(); links.clear();
        List<HeadquartersIndex.Evidence> evidence = new ArrayList<>();
        for (var entry : nativeRows.entrySet()) {
            String name=entry.getKey();
            TerritoryInfo visible=entry.getValue(), api=Models.Territory.getApiTerritoryInfo(name), sample=feed==null ? null : feed.freshRow(name);
            MapOwnership.Owner owner=MapOwnership.resolve(name,visible,api,sample,now);
            TerritoryPoi adv=advancements==null?null:advancements.get(name);
            TerritoryInfo preferred=adv!=null?adv.getTerritoryInfo():visible;
            boolean usableSample=sameHolding(owner,sample);
            TerritoryInfo detail=MapOwnership.matchingDetails(name,owner,preferred);
            if (usableSample && sample.hasDetails() && (detail==null || !detail.hasDetails() || detail.getAcquired()!=null)) detail=sample;
            TerritoryInfo bounds=located(visible)?visible:located(api)?api:located(sample)?sample:null;
            if (bounds==null) continue;
            Tile tile=new Tile(name,bounds,owner,detail);
            byName.put(name,tile);
            String ownerKey=key(owner);
            String declared=usableSample?feed.declaredHeadquarters(name):null;
            Boolean officialFlag=usableSample && sample.hasDetails()?sample.isHeadquarters():null;
            evidence.add(new HeadquartersIndex.Evidence(name,ownerKey,declared,officialFlag,detail!=null&&detail.isHeadquarters()));
        }
        headquarters=HeadquartersIndex.resolve(evidence);
        Set<Pair> distinct=new HashSet<>();
        for (var e: TerritoryBaseManager.getTerritories().entrySet()) {
            Tile a=byName.get(e.getKey()); TerritoryBase base=e.getValue();
            if (a==null || base==null || base.connections()==null) continue;
            for (String end:base.connections()) {
                Tile b=byName.get(end); if(b==null || a==b || !distinct.add(Pair.of(a.name,b.name))) continue;
                String owner=key(a.owner);
                boolean same=owner!=null && owner.equals(key(b.owner));
                links.add(new Link(a,b,same,same&&(headquarters.contains(a.name)||headquarters.contains(b.name))));
            }
        }
        return true;
    }
    Set<String> reachOwned(String territory, int maxDepth) {
        Tile start = byName.get(territory);
        String guild = start == null ? null : key(start.owner());
        if (guild == null || maxDepth < 1) return Set.of();

        record Step(Tile tile, int depth) {}
        Set<String> visited = new HashSet<>(), owned = new HashSet<>();
        ArrayDeque<Step> work = new ArrayDeque<>();
        visited.add(territory);
        work.add(new Step(start, 0));
        Map<String, TerritoryBase> catalog = TerritoryBaseManager.getTerritories();
        while (!work.isEmpty()) {
            Step next = work.removeFirst();
            if (next.depth() >= maxDepth) continue;
            Tile tile = next.tile();
            List<String> routes = tile.info() == null ? null : tile.info().getTradingRoutes();
            if (routes == null || routes.isEmpty()) routes = tile.bounds().getTradingRoutes();
            if (routes == null || routes.isEmpty()) {
                TerritoryBase base = catalog.get(tile.name());
                routes = base == null ? null : base.connections();
            }
            if (routes == null) continue;
            for (String neighbor : routes) {
                Tile other = byName.get(neighbor);
                if (other != null && visited.add(neighbor)) {
                    if (guild.equals(key(other.owner()))) owned.add(neighbor);
                    work.addLast(new Step(other, next.depth() + 1));
                }
            }
        }
        return owned;
    }

    private static boolean located(TerritoryInfo row) { return row!=null && row.getLocation()!=null; }
    private static boolean sameHolding(MapOwnership.Owner owner,TerritoryInfo row) {
        return owner.matches(row) && (row.getAcquired()==null || owner.acquired()==null || row.getAcquired().equals(owner.acquired()));
    }
    private static String key(MapOwnership.Owner o) {
        if(o.name()!=null && !o.name().isBlank()) return "n:"+o.name().toLowerCase(Locale.ROOT);
        if(o.tag()!=null && !o.tag().isBlank()) return "p:"+o.tag().toLowerCase(Locale.ROOT);
        return null;
    }
}
