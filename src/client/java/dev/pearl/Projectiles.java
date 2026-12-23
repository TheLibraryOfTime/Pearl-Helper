package dev.pearl;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static dev.pearl.Config.*;
import static dev.pearl.Pearl.*;
import static dev.pearl.Flight.Physics;

final class Projectiles {
    private static final Physics ARROW=new Physics(.05,.99f,.6f,true),
            SPEAR=new Physics(.05,.99f,.99f,true), LINEAR=new Physics(0,1,1,false),
            XP=new Physics(.07,.99f,.8f,false), POTION=new Physics(.05,.99f,.8f,false),
            HOOK=new Physics(.03,.92f,0,false);
    private static final Map<Integer,Flight.Path> flying=new LinkedHashMap<>();
    private static final Map<Item,Config> HELD=Map.ofEntries(
            Map.entry(Items.BOW,BOW),Map.entry(Items.CROSSBOW,CROSSBOW),Map.entry(Items.TRIDENT,TRIDENT),
            Map.entry(Items.SNOWBALL,SNOW),Map.entry(Items.EGG,EGG),Map.entry(Items.EXPERIENCE_BOTTLE,EXP),
            Map.entry(Items.SPLASH_POTION,SPLASH),Map.entry(Items.LINGERING_POTION,LINGER),
            Map.entry(Items.WIND_CHARGE,WIND),Map.entry(Items.FISHING_ROD,ROD),Map.entry(Items.ENDER_PEARL,OTHER_PEARLS));
    private record Kind(Config option,Physics physics) {}
    private static final Map<EntityType<?>,Kind> FIRED_TYPES=new HashMap<>();
    static {
        add(ARROWS,ARROW,EntityType.ARROW,EntityType.SPECTRAL_ARROW);
        add(SPEARS,SPEAR,EntityType.TRIDENT);
        add(FLAKES,Flight.PEARL,EntityType.SNOWBALL);
        add(EGGS,Flight.PEARL,EntityType.EGG);
        add(BOTTLES,XP,EntityType.EXPERIENCE_BOTTLE);
        add(POTIONS,POTION,EntityType.SPLASH_POTION,EntityType.LINGERING_POTION);
        add(BALLS,LINEAR,EntityType.FIREBALL,EntityType.SMALL_FIREBALL);
        add(DRAGON,LINEAR,EntityType.DRAGON_FIREBALL);
        add(SKULLS,LINEAR,EntityType.WITHER_SKULL);
        add(GUSTS,LINEAR,EntityType.WIND_CHARGE,EntityType.BREEZE_WIND_CHARGE);
        add(ROCKETS,LINEAR,EntityType.FIREWORK_ROCKET);
    }
    private static void add(Config config,Physics physics,EntityType<?>... types) {
        for(var type:types) FIRED_TYPES.put(type,new Kind(config,physics));
    }
    private static boolean allowed(Entity owner) {
        if(owner==me) return OWN.on();
        if(owner instanceof Player p) return OTHERS.on() && (PALS.on() || !friends.contains(name(p)));
        return HOSTILE.on();
    }
    static void tick() {
        flying.clear();
        if(!TRAJECTORY.on() || !FIRED.on()) return;
        for(Entity e:mc.level.entitiesForRendering()) {
            if(!(e instanceof Projectile projectile) || e.distanceTo(me)>DISTANCE.value || e.getDeltaMovement().lengthSqr()<.0001) continue;
            Kind kind=FIRED_TYPES.get(e.getType());
            if(kind==null || !kind.option.on()) continue;
            Entity owner=projectile.getOwner();
            if(!allowed(owner)) continue;
            Physics physics=kind.physics;
            if(e.isNoGravity()) physics=new Physics(0,physics.air(),physics.water(),physics.after());
            flying.put(e.getId(),Flight.trace(owner==null?e:owner,e.position(),e.getDeltaMovement(),physics,STEPS.value,e));
            if(flying.size()>=48) break;
        }
    }
    static void draw(GuiGraphics g,float partial) {
        if(!TRAJECTORY.on()) return;
        if(OWN.on()) preview(g,me,partial);
        if(OTHERS.on()) for(Player p:mc.level.players()) {
            if(p!=me && allowed(p) && !p.isSpectator() && !p.isInvisibleTo(me) && p.distanceTo(me)<=DISTANCE.value)
                preview(g,p,partial);
        }
        if(FIRED.on()) flying.forEach((id,path)->{
            if(mc.level.getEntity(id) instanceof Projectile e)
                Hud.path(g,path,e.getOwner()==me?Hud.colors[COLOR.value]:Hud.RED,e.getPosition(partial),false);
        });
    }
    private static void preview(GuiGraphics g,Player p,float partial) {
        ItemStack stack=p.isUsingItem()?p.getUseItem():p.getMainHandItem();
        if(!p.isUsingItem() && !HELD.containsKey(stack.getItem())) stack=p.getOffhandItem();
        Config type=HELD.get(stack.getItem());
        if(type==null || !type.on() || type==OTHER_PEARLS && p==me) return;
        boolean off=stack==p.getOffhandItem();
        Vec3 start=p.getEyePosition(partial).add(0,-.1,0);
        float yaw=p==me?p.getYRot():p.getViewYRot(partial),pitch=p==me?p.getXRot():p.getViewXRot(partial);
        Vec3 look=Vec3.directionFromRotation(pitch,yaw);
        Vec3 carry=p==me?Launch.carry(p):Flight.inertia(p);
        Physics physics=Flight.PEARL;
        double speed=1.5;
        switch(type) {
            case BOW -> {
                if(!p.isUsingItem()) return;
                float power=BowItem.getPowerForTime(p.getTicksUsingItem());
                if(power<=.1) return;
                speed=power*3; physics=ARROW;
            }
            case CROSSBOW -> {
                var ammo=stack.getOrDefault(DataComponents.CHARGED_PROJECTILES,ChargedProjectiles.EMPTY).getItems();
                for(int i=0;i<ammo.size();i++) {
                    boolean rocket=ammo.get(i).is(Items.FIREWORK_ROCKET);
                    double angle=Math.toRadians(i==0?0:(i%2==1?-10:10));
                    Vec3 v=look.scale(Math.cos(angle)).add(Vec3.directionFromRotation(0,yaw+90).scale(Math.sin(angle)));
                    render(g,p,off,start,v.scale(rocket?1.6:3.15),rocket?LINEAR:ARROW);
                }
                return;
            }
            case TRIDENT -> {
                if(EnchantmentHelper.getTridentSpinAttackStrength(stack,p)>0) return;
                speed=2.5; physics=SPEAR;
            }
            case EXP,SPLASH,LINGER -> {
                speed=type==EXP?.7:.5;
                physics=type==EXP?XP:POTION;
                look=new Vec3(look.x,-Math.sin(Math.toRadians(pitch-20)),look.z).normalize();
            }
            case WIND -> {physics=LINEAR;start=p.getEyePosition(partial);}
            case ROD -> {
                if(p.fishing!=null) return;
                Vec3 flat=Vec3.directionFromRotation(0,yaw);
                start=p.getEyePosition(partial).add(flat.scale(.3));
                Vec3 v=flat.add(0,Math.clamp(-Math.tan(Math.toRadians(pitch)),-5,5),0);
                render(g,p,off,start,v.scale(.6/v.length()+.5),HOOK);
                return;
            }
            default -> {}
        }
        render(g,p,off,start,look.scale(speed).add(carry),physics);
    }
    private static void render(GuiGraphics g,Player p,boolean off,Vec3 start,Vec3 velocity,Physics physics) {
        var path=Flight.trace(p,start,velocity,physics,STEPS.value,null);
        if(p==me) Hud.held(g,path,Hud.colors[COLOR.value],off);
        else Hud.path(g,path,friends.contains(name(p))?Hud.MINT:Hud.RED);
    }
}
