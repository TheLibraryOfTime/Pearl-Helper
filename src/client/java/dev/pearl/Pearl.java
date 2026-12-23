package dev.pearl;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pearl.mixin.GameMode;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.*;
import org.slf4j.*;
import java.util.*;
import static dev.pearl.Config.*;
import static dev.pearl.Flight.Mode;

public final class Pearl implements ClientModInitializer {
    static final String RELEASE=net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("pearlhelper")
            .orElseThrow().getMetadata().getVersion().getFriendlyString();
    static final Map<String,KeyMapping> binds=new LinkedHashMap<>();
    static final Logger LOG=LoggerFactory.getLogger("Pearl Helper");
    static final Minecraft mc=Minecraft.getInstance();
    static LocalPlayer me;
    static Vec3 target;
    static Flight.Shot shot;
    static final Map<Integer,Flight.Path> paths=new HashMap<>();
    static final Map<UUID,long[]> combat=new HashMap<>();
    static final Set<UUID> seen=new HashSet<>();
    static long lost=-1;
    static boolean blocked,risky;
    static String open="";
    record Job(Vec3 point, long time, ThrownEnderpearl enemy, boolean jumped, Vec3 landing) {}
    static Job job;
    private KeyMapping settings,manager,fire,cancel,middle,interceptor,trajectory;
    private KeyMapping.Category category;

    private KeyMapping key(String id,int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.pearlhelper."+id,code,category));
    }
    @Override public void onInitializeClient() {
        Config.load();
        category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pearlhelper","main"));
        settings=key("settings",344); manager=key("manager",80); fire=key("throw",86); cancel=key("cancel",88);
        interceptor=key("interceptor",-1); trajectory=key("trajectory",-1);
        middle=KeyBindingHelper.registerKeyBinding(new KeyMapping("key.pearlhelper.friend",InputConstants.Type.MOUSE,2,category));
        binds.put("menu",settings); binds.put("strike",manager); binds.put("throw",fire); binds.put("cancel",cancel);
        binds.put("camera",key("camera",67)); binds.put("interceptor",interceptor); binds.put("trajectory",trajectory);
        binds.put("throwassist",key("throwassist",-1)); binds.put("friend",middle); binds.put("debug",key("debug",-1));
        binds.put("landingesp",key("landingesp",-1)); binds.put("hud",key("hud",-1));
        for(String id:List.of("irondome","preview","stasis","nearest","waypoint","waypoints","tips","interact"))
            binds.put(id,key(id,id.equals("interact")?342:-1));
        ClientSendMessageEvents.ALLOW_CHAT.register(message->!Commands.handle(message));
        ClientTickEvents.START_CLIENT_TICK.register(client->{
            if(client.player==null || client.screen!=null) return;
            if(manager.consumeClick()) {
                if(manager.same(client.options.keySocialInteractions)) client.options.keySocialInteractions.consumeClick();
                open="manager";
            }
            if(middle.consumeClick() && MCF.on() && client.hitResult instanceof EntityHitResult hit
                    && hit.getEntity() instanceof Player p && p!=client.player) {
                if(middle.same(client.options.keyPickItem)) client.options.keyPickItem.consumeClick();
                legacy((friends.contains(name(p))?".remove":".add")+" friend "+name(p));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }
    static long now() { return System.nanoTime()/1_000_000; }
    static String name(Player p) { return p.getGameProfile().name().toLowerCase(Locale.ROOT); }
    static void chat(String s) { mc.gui.getChat().addMessage(Component.literal("§bPearl §8› §f"+s)); }
    static void toggle(Config c) { c.change(1); Config.save(); Hud.note(c.label+" : "+c.text(),false); }
    static boolean legacy(String message) {
        String[] a=message.strip().toLowerCase(Locale.ROOT).split("\\s+");
        if (a.length==0) return false;
        if (a[0].equals(".pearl")) {
            if (a.length==3 && a[1].equals("toggle") && Set.of("interceptor","trajectory").contains(a[2]))
                toggle(a[2].equals("trajectory")?TRAJECTORY:INTERCEPT);
            else if(a.length==2 && a[1].equals("debug")) toggle(DEBUG);
            else if (a.length==2 && Set.of("manager","settings","hud").contains(a[1])) open=a[1];
            else chat(".pearl manager | settings | hud | debug | toggle interceptor | toggle trajectory");
            return true;
        }
        if (!Set.of(".add",".remove",".list",".clear").contains(a[0]) || a.length<2 ||
                !a[1].matches("friends?|targets?")) return false;
        Set<String> list=a[1].startsWith("friend")?friends:targets;
        switch(a[0]) {
            case ".list" -> { chat(a[1]+": "+String.join(", ",list)); return true; }
            case ".clear" -> list.clear();
            default -> {
                if (a.length!=3 || !a[2].matches("[a-z0-9_]{1,16}")) { chat("Expected player name"); return true; }
                if(a[0].equals(".add")) list.add(a[2]); else list.remove(a[2]);
            }
        }
        Config.save();
        chat(a[1]+": "+String.join(", ",list));
        return true;
    }

    public static void damage(int from,int to) {
        if (me==null || from==to || (from!=me.getId() && to!=me.getId())) return;
        boolean received=to==me.getId();
        if (me.level().getEntity(received?from:to) instanceof Player p)
            combat.computeIfAbsent(p.getUUID(),id->new long[]{Long.MIN_VALUE,Long.MIN_VALUE})[received?0:1]=now();
    }
    static boolean fighting(Player p) {
        long t=now();
        for(var e:combat.entrySet()) {
            if(SAME.on() && !e.getKey().equals(p.getUUID())) continue;
            long r=e.getValue()[0], d=e.getValue()[1];
            int enabled=0, matched=0;
            if(RECEIVED.on()) { enabled++; if(r>=t-RECEIVED.value*1000L) matched++; }
            if(DEALT.on()) { enabled++; if(d>=t-DEALT.value*1000L) matched++; }
            if(MUTUAL.on()) { enabled++; if(Math.min(r,d)>=t-MUTUAL.value*1000L) matched++; }
            if(matched>0 && (!ALL.on() || enabled==matched)) return true;
        }
        return false;
    }
    static boolean allowed(Player p) {
        return INTERCEPT.on() && p!=me && p.distanceTo(me)<=RANGE.value &&
                (!FRIENDS.on() || !friends.contains(name(p))) && (!ONLY.on() || targets.contains(name(p))) &&
                (!COMBAT.on() || fighting(p));
    }
    static void clear() { target=null; shot=null; lost=-1; job=null; blocked=risky=false; }
    static void lock(Vec3 point) { clear(); target=point; update(); }
    static void queue() {
        if(target==null) { Hud.note("No target locked",true); return; }
        job=new Job(target,now()+DELAY.value,null,false,null);
    }
    static Flight.Shot plan(Vec3 point,boolean enemy,Vec3 landing,boolean jumped) {
        if(!enemy) risky=false;
        var request=new Launch.Request((enemy?IARC:ARC).value,enemy && FOLLOW.on()?landing:null,!enemy && GUARD.on());
        for(Mode mode:Mode.values()) {
            if(jumped && mode!=Mode.CURRENT || mode==Mode.JUMP && !JUMP.on() || mode==Mode.SPRINT && !SPRINT.on()) continue;
            var s=Flight.solve(me,point,mode,request);
            if(s!=null) return s;
        }
        if(!enemy) risky=request.rejected;
        return null;
    }
    static String mode(Flight.Shot s) {
        if(s==null) return risky?"High spread":blocked?"Path blocked":"Out of range";
        return switch(s.mode()) {
            case CURRENT -> !me.onGround()?"Airborne":me.getKnownMovement().horizontalDistance()>.02?"Moving":"Standing";
            case JUMP -> "Jump throw";
            case SPRINT -> "Sprint jump";
        };
    }
    static void update() {
        if(target==null) return;
        Flight.Shot old=shot;
        shot=plan(target,false,null,false);
        blocked=shot==null && (risky || Flight.reachable(me,target));
        if(old!=null && (shot==null || shot.mode().ordinal()>old.mode().ordinal())) {
            String type=switch(old.mode()) {
                case CURRENT -> "standing";
                case JUMP -> "jump";
                case SPRINT -> "sprint jump";
            };
            Hud.note(blocked?mode(null):"You left "+type+" throw range",true);
        }
        if(shot!=null && lost>=0) Hud.note("Back in range",false);
        if(shot!=null || blocked || !EXPIRE.on() || job!=null && job.jumped) lost=-1;
        else {
            if(lost<0) lost=now();
            if(now()-lost>=GRACE.value*1000L) { clear(); Hud.note("Target expired",true); }
        }
    }
    private void tick(Minecraft client) {
        if(me!=client.player || client.level==null || me!=null && !me.isAlive()) {
            clear(); combat.clear(); paths.clear(); seen.clear(); Diagnostics.reset();
            Launch.reset(); IronDome.reset(); Stasis.reset(); OverlayPanel.reset();
            me=client.player;
        }
        if(me==null || client.level==null || !me.isAlive()) return;
        if(settings.consumeClick()) open="settings";
        if(binds.get("hud").consumeClick()) open="hud";
        if(binds.get("throwassist").consumeClick()) toggle(ASSIST);
        if(binds.get("debug").consumeClick()) toggle(DEBUG);
        if(binds.get("landingesp").consumeClick()) toggle(ESP);
        if(binds.get("irondome").consumeClick()) toggle(IRON);
        if(binds.get("stasis").consumeClick()) toggle(STASIS);
        if(binds.get("waypoints").consumeClick()) toggle(MARKERS);
        if(binds.get("tips").consumeClick()) toggle(TIPS);
        if(binds.get("preview").consumeClick()) open="preview";
        if(binds.get("nearest").consumeClick()) OverlayPanel.nearest();
        if(binds.get("waypoint").consumeClick()) Stasis.mark(Stasis.nearest(),true);
        if(binds.get("interact").consumeClick() && client.screen==null && open.isEmpty()) open="interact";
        while(binds.get("camera").consumeClick()) { /* in-game C has no action */ }
        if(!open.isEmpty()) {
            client.setScreen(switch(open) {
                case "manager" -> new Strike();
                case "preview" -> new DomePreview(null);
                case "interact" -> new OverlayPanel();
                default -> new Settings(open.equals("hud"));
            });
            open="";
        }
        if(cancel.consumeClick()) { clear(); Hud.note("Target cleared",false); }
        if(fire.consumeClick()) queue();
        if(interceptor.consumeClick()) toggle(INTERCEPT);
        if(trajectory.consumeClick()) toggle(TRAJECTORY);
        OverlayPanel.updateTips();
        Stasis.tick();
        update();
        paths.clear();
        Projectiles.tick();
        IronDome.tick();
        if(me.tickCount%100==0) combat.values().removeIf(t->Math.max(t[0],t[1])<now()-60000);
        if(INTERCEPT.on() || ENEMY_PATH.on() || FLYING.on() || DEBUG.on()) {
            Set<UUID> active=new HashSet<>();
            for(var entity:client.level.entitiesForRendering()) {
                if(!(entity instanceof ThrownEnderpearl pearl) || !(pearl.getOwner() instanceof Player owner)) continue;
                active.add(pearl.getUUID());
                boolean fresh=seen.add(pearl.getUUID());
                boolean react=(fresh || IronDome.fallback(pearl)) && job==null && allowed(owner) && !IronDome.reserved(pearl);
                boolean draw=owner==me?FLYING.on():ENEMY_PATH.on();
                if(!react && !draw && !DEBUG.on()) continue;
                var path=Flight.trace(owner,pearl.position(),pearl.getDeltaMovement());
                if(draw || DEBUG.on()) paths.put(pearl.getId(),path);
                if(react && path.hit() && me.position().distanceTo(path.end())>=MIN.value &&
                        plan(path.end(),true,path.landing(),false)!=null)
                    job=new Job(path.end(),now()+REACTION.value,pearl,false,path.landing());
            }
            seen.retainAll(active);
        }
        if(job!=null && now()>=job.time) execute();
        else if(job==null) IronDome.release();
    }
    private void execute() {
        Job pending=job;
        job=null;
        if(pending.enemy!=null && (!(pending.enemy.getOwner() instanceof Player p) || !allowed(p))) return;
        if(me.isSpectator() || me.isUsingItem() || mc.gameMode==null) { Hud.note("Cannot throw now",true); return; }
        var inv=me.getInventory();
        int old=inv.getSelectedSlot(),slot=old;
        boolean off=!me.getMainHandItem().is(Items.ENDER_PEARL) && me.getOffhandItem().is(Items.ENDER_PEARL);
        if(!off && !inv.getItem(slot).is(Items.ENDER_PEARL)) {
            for(slot=0;slot<9 && !inv.getItem(slot).is(Items.ENDER_PEARL);slot++);
            if(slot==9) { Hud.note("No pearl in hotbar",true); return; }
        }
        if(me.getCooldowns().isOnCooldown(off?me.getOffhandItem():inv.getItem(slot))) { Hud.note("Pearl on cooldown",true); return; }
        Vec3 point=pending.point, landing=pending.landing;
        if(pending.enemy!=null && TRACK.on() && !pending.enemy.isRemoved()) {
            var e=pending.enemy;
            var latest=Flight.trace(e.getOwner(),e.position(),e.getDeltaMovement());
            if(!latest.hit() || me.position().distanceTo(latest.end())<MIN.value) return;
            point=latest.end(); landing=latest.landing();
        }
        // update() solved this same point with this tick's sent movement, immediately before execute().
        var s=pending.enemy==null && !pending.jumped && point.equals(target)
                ?shot:plan(point,pending.enemy!=null,landing,pending.jumped);
        if(s==null) { Hud.note(pending.enemy==null && risky?"High spread":"No viable trajectory",true); return; }
        if(s.mode()!=Mode.CURRENT) {
            boolean sprint=me.isSprinting();
            if(s.mode()==Mode.SPRINT) me.setSprinting(true);
            me.jumpFromGround();
            if(!sprint && s.mode()==Mode.SPRINT) me.setSprinting(false);
            job=new Job(point,now(),pending.enemy,true,landing);
            return;
        }
        boolean used=useSlot(slot,off,s.yaw(),s.pitch(),ROTATE.on(),SWAP.on(),s,point,pending.enemy!=null);
        if(!used) Diagnostics.reset();
        if(used && pending.enemy==null && RESET.on()) clear();
        Hud.note(!used?"Throw rejected":pending.enemy==null?"Pearl thrown":"Intercept thrown",!used);
    }
    static boolean useSlot(int slot,boolean off,float aimYaw,float aimPitch,boolean rotate,boolean swap,
                           Flight.Shot s,Vec3 point,boolean enemy) {
        var inv=me.getInventory();
        int old=inv.getSelectedSlot();
        float yaw=me.getYRot(),pitch=me.getXRot();
        try {
            inv.setSelectedSlot(slot);
            me.setYRot(aimYaw); me.setXRot(aimPitch);
            if(s!=null) Diagnostics.begin(s,point,enemy);
            return mc.gameMode.useItem(me,off?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND).consumesAction();
        } finally {
            if(s!=null) Diagnostics.end();
            if(rotate) {
                me.setYRot(yaw); me.setXRot(pitch);
                me.connection.send(new ServerboundMovePlayerPacket.Rot(yaw,pitch,me.onGround(),me.horizontalCollision));
            }
            if(swap && slot!=old) {
                inv.setSelectedSlot(old);
                ((GameMode)mc.gameMode).pearl$sync();
            }
        }
    }
}
