package dev.pearl;

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.*;
import java.util.function.Supplier;
import static dev.pearl.Config.*;
import static dev.pearl.Pearl.*;

public final class Assist {
    private static Flight.Shot preview;
    private static Flight.Path lastPath;
    private static long lastTick;
    private static Player lastPlayer;
    private static boolean eligible(Flight.Path path) {
        return !TOP.on() || path.block()!=null && path.block().getDirection()==net.minecraft.core.Direction.UP
                && path.points().getFirst().y>path.end().y && path.landing().y>path.end().y;
    }
    static Flight.Shot preview(Flight.Path raw) {
        if(!ASSIST.on() || raw.block()==null || !eligible(raw)) return null;
        if(lastPlayer!=me || lastTick!=me.tickCount || lastPath==null ||
                !raw.block().getBlockPos().equals(lastPath.block().getBlockPos()) ||
                raw.block().getDirection()!=lastPath.block().getDirection() ||
                raw.end().distanceToSqr(lastPath.end())>.001) {
            lastPlayer=me; lastTick=me.tickCount; lastPath=raw;
            preview=correction(raw);
        }
        return preview;
    }
    static AABB surface(BlockHitResult hit) {
        var pos=hit.getBlockPos();
        var shape=mc.level.getBlockState(pos).getCollisionShape(mc.level,pos);
        Vec3 inside=hit.getLocation().relative(hit.getDirection(),-.0001);
        for(AABB local:shape.toAabbs()) {
            AABB b=local.move(pos);
            if(b.inflate(.00001).contains(inside)) return b;
        }
        return new AABB(pos);
    }
    static Flight.Shot correction(Flight.Path raw) {
        var hit=raw.block();
        if(!ASSIST.on() || hit==null || !eligible(raw)) return null;
        var axis=hit.getDirection().getAxis();
        Vec3 center=surface(hit).getCenter().with(axis,hit.getLocation().get(axis));
        Flight.Shot best=null;
        double threshold=Math.cos(Math.toRadians(LIMIT.value));
        for(int arc=1;arc<=(PRESERVE.on()?2:1);arc++) {
            var shot=Flight.solve(me,center,Flight.Mode.CURRENT,new Launch.Request(arc,null,false));
            if(shot==null) continue;
            var block=shot.path().block();
            if(block==null || !block.getBlockPos().equals(hit.getBlockPos()) || block.getDirection()!=hit.getDirection()
                    || block.getLocation().distanceTo(center)>.035) continue;
            double dot=Launch.direction(shot.yaw(),shot.pitch()).normalize().dot(me.getLookAngle());
            if(dot>=threshold) { threshold=dot; best=shot; }
        }
        return best;
    }
    public static InteractionResult use(Player p,InteractionHand hand,Supplier<InteractionResult> normal) {
        if(!ASSIST.on() || p!=me || !p.getItemInHand(hand).is(Items.ENDER_PEARL) ||
                p.getCooldowns().isOnCooldown(p.getItemInHand(hand)) || p.isSpectator()) return normal.get();
        float yaw=p.getYRot(),pitch=p.getXRot();
        var path=Flight.trace(p,Launch.start(p),Launch.direction(yaw,pitch).add(Launch.carry(p)));
        if(path.block()!=null && !eligible(path)) return normal.get();
        var shot=correction(path);
        if(shot==null) {
            if(FALLBACK.on()) return normal.get();
            Hud.note("No valid centre correction",true);
            return InteractionResult.FAIL;
        }
        try {
            p.setYRot(shot.yaw()); p.setXRot(shot.pitch());
            Diagnostics.begin(shot,shot.path().end(),false);
            return normal.get();
        } finally {
            Diagnostics.end();
            if(SILENT.on()) {
                p.setYRot(yaw); p.setXRot(pitch);
                me.connection.send(new ServerboundMovePlayerPacket.Rot(yaw,pitch,p.onGround(),p.horizontalCollision));
            }
        }
    }
}
