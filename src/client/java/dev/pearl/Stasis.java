package dev.pearl;

import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import static dev.pearl.Pearl.*;
import static dev.pearl.Config.*;
import static dev.pearl.Hud.*;

final class Stasis {
    static final class Pull {
        final int id;
        final BlockPos pos;
        int pearls,first=-1,last=-1,emptySince=-1;
        boolean active,ignored,marked,announced;
        long notified;
        Pull(int id,BlockPos pos) { this.id=id;this.pos=pos; }
        Vec3 point() { return Vec3.atCenterOf(pos); }
        double distance() { return point().distanceTo(me.position()); }
        String xyz() { return pos.toShortString(); }
        boolean loaded() { return mc.level.getChunkSource().hasChunk(pos.getX()>>4,pos.getZ()>>4); }
        String status() { return !loaded()?"Unloaded":active?"Active":pearls>0?"Possible":emptySince>=0?"Empty":"Unverified"; }
        String label() { return "Pull #"+id; }
    }
    private static ClientLevel world;
    private static Path file;
    private static int sequence,chunkIndex;
    private static final Map<BlockPos,Pull> pulls=new LinkedHashMap<>();
    private record Observation(BlockPos column,int start) {}
    private static final Map<UUID,Observation> stable=new HashMap<>();
    static Pull recent,selected;
    static long until;
    private static boolean saving;
    static void reset() {
        pulls.clear();stable.clear();world=null;file=null;recent=selected=null;sequence=chunkIndex=0;
    }
    static List<Pull> nearby() {
        return pulls.values().stream().filter(p->!p.ignored && p.distance()<=SRANGE.value && p.loaded()
                && (p.active || p.pearls>0 || EMPTY.on() && p.emptySince>=0))
                .sorted(Comparator.comparingDouble(Pull::distance)).toList();
    }
    static List<Pull> waypoints() { return pulls.values().stream().filter(p->p.marked).toList(); }
    static Pull nearest() { return nearby().stream().filter(p->p.active).findFirst().orElse(null); }
    static Pull find(int id) { return pulls.values().stream().filter(p->p.id==id).findFirst().orElseThrow(); }
    private static Pull get(BlockPos p) { return pulls.computeIfAbsent(p.immutable(),key->new Pull(++sequence,key)); }
    static void mark(Pull p,boolean on) {
        if(p==null) { note("No active stasis nearby",true);return; }
        p.marked=on;
        if(on) p.ignored=false;
        if(recent==p) recent=null;
        save(); note((on?"Waypoint set: ":"Waypoint removed: ")+p.label(),false);
    }
    static void ignore(Pull p) {
        p.ignored=true;p.marked=false;selected=recent=null;save();
    }
    static void clearPoints() { pulls.values().forEach(p->p.marked=false);save(); }
    static void clearScans() {
        pulls.values().removeIf(p->!p.marked);
        stable.clear(); recent=selected=null;
        pulls.values().forEach(p->{p.first=-1;p.active=false;p.pearls=0;p.announced=false;});
    }
    private static void load() {
        reset();world=mc.level;
        var local=mc.getSingleplayerServer();
        String server=local!=null?"local:"+local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize():
                mc.getCurrentServer()!=null?"server:"+mc.getCurrentServer().ip:null;
        saving=PERSIST.on();
        if(server==null) return;
        String key=server+"|"+world.dimension().identifier();
        file=FabricLoader.getInstance().getConfigDir().resolve("pearlhelper-waypoints")
                .resolve(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8))+".json");
        if(!saving || !Files.exists(file)) return;
        try {
            for(var entry:JsonParser.parseString(Files.readString(file)).getAsJsonArray()) {
                var obj=entry.getAsJsonObject();
                var p=new Pull(obj.get("id").getAsInt(),BlockPos.of(obj.get("pos").getAsLong()));
                p.marked=true;pulls.put(p.pos,p);sequence=Math.max(sequence,p.id);
            }
        } catch(Exception e) { file=null;LOG.warn("Cannot read waypoints",e); }
    }
    static void save() {
        if(!PERSIST.on() || file==null) return;
        try {
            Files.createDirectories(file.getParent());
            var data=new JsonArray();
            for(Pull p:waypoints()) {
                var obj=new JsonObject();obj.addProperty("pos",p.pos.asLong());obj.addProperty("id",p.id);data.add(obj);
            }
            Path tmp=Files.createTempFile(file.getParent(),"points-",".tmp");
            Files.writeString(tmp,data.toString());
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
        } catch(Exception e) { LOG.warn("Cannot save waypoints",e); }
    }
    static boolean bubble(BlockPos pos) {
        var b=mc.level.getBlockState(pos);
        return b.is(Blocks.BUBBLE_COLUMN) && !b.getValue(BubbleColumnBlock.DRAG_DOWN);
    }
    private static BlockPos station(ThrownEnderpearl pearl) {
        if(SKIPOWN.on() && pearl.getOwner()==me || pearl.distanceTo(me)>SRANGE.value ||
                pearl.getDeltaMovement().horizontalDistance()>.13 || Math.abs(pearl.getDeltaMovement().y)>.6) return null;
        BlockPos at=pearl.blockPosition();
        if(!bubble(at) && bubble(at.below())) at=at.below();
        boolean column=bubble(at);
        if(!column && (BUBBLES.on() || !mc.level.getFluidState(at).is(FluidTags.WATER))) return null;
        BlockPos bottom=at;
        while(bottom.getY()>world.getMinY() && (column?bubble(bottom.below()):world.getFluidState(bottom.below()).is(FluidTags.WATER)))
            bottom=bottom.below();
        if(SOUL.on() && !world.getBlockState(bottom.below()).is(Blocks.SOUL_SAND)) return null;
        return bottom;
    }
    // At most one loaded chunk per tick, skipping sections without soul sand.
    private static void emptyScan() {
        int side=2*((SRANGE.value+15)/16)+1,n=chunkIndex++%(side*side);
        int cx=(me.getBlockX()>>4)+n%side-side/2,cz=(me.getBlockZ()>>4)+n/side-side/2;
        var chunk=world.getChunkSource().getChunk(cx,cz,ChunkStatus.FULL,false);
        if(chunk==null) return;
        var sections=chunk.getSections();
        for(int i=0;i<sections.length;i++) {
            var section=sections[i];
            if(!section.maybeHas(b->b.is(Blocks.SOUL_SAND))) continue;
            int y0=world.getSectionYFromSectionIndex(i)*16;
            for(int j=0;j<4096;j++) {
                int x=j&15,z=(j>>4)&15,y=j>>8;
                if(!section.getBlockState(x,y,z).is(Blocks.SOUL_SAND)) continue;
                var pos=new BlockPos(cx*16+x,y0+y+1,cz*16+z);
                if(bubble(pos) && Vec3.atCenterOf(pos).distanceTo(me.position())<=SRANGE.value) {
                    Pull p=get(pos);
                    if(p.pearls==0 && p.emptySince<0) p.emptySince=me.tickCount;
                }
            }
        }
    }
    static void tick() {
        if(world!=mc.level) load();
        if(saving!=PERSIST.on()) { saving=PERSIST.on(); if(saving) save(); }
        if(!STASIS.on()) {
            if(!stable.isEmpty()) {
                stable.clear();
                pulls.values().forEach(p->{p.active=false;p.pearls=0;});
            }
            recent=selected=null;return;
        }
        if(EMPTY.on()) emptyScan();
        int tick=me.tickCount;
        if(tick%INTERVAL.value!=0) return;
        var seen=new HashSet<UUID>();
        var count=new HashMap<BlockPos,Integer>();
        var ready=new HashSet<BlockPos>();
        for(Entity e:world.entitiesForRendering()) {
            if(!(e instanceof ThrownEnderpearl pearl)) continue;
            BlockPos pos=station(pearl);
            if(pos==null) continue;
            seen.add(e.getUUID());
            int start=stable.compute(e.getUUID(),(id,old)->old!=null && old.column.equals(pos)
                    ?old:new Observation(pos,tick)).start;
            count.merge(pos,1,Integer::sum);
            if(tick-start>=CONFIRM.value*20) ready.add(pos);
            get(pos);
        }
        stable.keySet().retainAll(seen);
        boolean changed=false;
        for(Pull p:pulls.values()) {
            if(p.ignored) continue;
            if(p.distance()>SRANGE.value || !p.loaded()) {
                p.active=false;p.pearls=0;p.emptySince=-1;continue;
            }
            p.pearls=count.getOrDefault(p.pos,0);
            if(p.pearls==0) {
                if(p.emptySince<0) p.emptySince=tick;
                if(tick-p.emptySince>=40) {
                    p.active=false;
                    if(REMOVE.on() && p.marked && p.last>=0 && (!bubble(p.pos) || p.distance()<24)) {
                        p.marked=false;changed=true;
                    }
                }
                continue;
            }
            p.last=tick;p.emptySince=-1;
            if(!ready.contains(p.pos)) continue;
            boolean fresh=!p.active;
            p.active=true;
            if(AUTOPOINT.on() && (fresh || !wasAuto) && !p.marked) { p.marked=true;changed=true; }
            if(!p.announced || SALERT.on() && now()-p.notified>=SALERT.value*1000L) {
                p.announced=true;p.notified=now();
                if(SNOTIFY.on() && ALERTS.on()) {
                    recent=p;until=now()+12000;
                    if(CHIME.on()) me.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,.45f,1.3f);
                }
            }
        }
        wasAuto=AUTOPOINT.on();
        if(changed) save();
        pulls.values().removeIf(p->!p.marked && !p.ignored && !p.announced && p.pearls==0 &&
                (p.distance()>SRANGE.value || !p.loaded() || !bubble(p.pos)));
    }
    private static boolean wasAuto;
    static String direction(Pull p) {
        Vec3 d=p.point().subtract(me.position());
        double angle=Math.toDegrees(Math.atan2(-d.x,d.z))-me.getYRot();
        return new String[]{"↑","↗","→","↘","↓","↙","←","↖"}[Math.floorMod((int)Math.round(angle/45),8)];
    }
    static void render(GuiGraphics g) {
        if(!MARKERS.on()) return;
        for(Pull p:waypoints()) {
            Pt pt=project(g,p.point());
            if(pt==null) continue;
            int color=p.active?MINT:GOLD;
            if(BEAM.on()) line(g,pt,project(g,p.point().add(0,40,0)),color,2);
            marker(g,p.point(),color,0);
            String s=(WDIR.on()?direction(p)+" ":"")+p.label()+(WDIST.on()?fmt(" %.1fm",p.distance()):"")+(WXYZ.on()?" "+p.xyz():"");
            g.drawString(mc.font,s,(int)pt.x()-mc.font.width(s)/2,(int)pt.y()-18,color);
        }
    }
}
