package dev.pearl;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

import java.util.ArrayList;
import java.util.List;

final class Flight {
    static final double DRAG = .99f, SPEED = 1.5;
    enum Mode { CURRENT, JUMP, SPRINT }
    record Path(List<Vec3> points, boolean hit) {
        Vec3 end() { return points.getLast(); }
        // ThrownEnderpearl.onHit teleports to oldPosition(), before the last move.
        Vec3 landing() { return hit ? points.get(points.size()-2) : end(); }
    }
    record Shot(Mode mode, Vec3 aim, Path path,float yaw,float pitch) {
        Shot(Mode mode,Vec3 aim,Path path) {
            this(mode,aim,path,(float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),
                    (float)Math.toDegrees(Math.atan2(-aim.y,aim.horizontalDistance())));
        }
    }
    static Vec3 origin(Player p) { return p.getEyePosition().add(0,-.1,0); }
    static Vec3 inertia(Player p) {
        // ServerPlayer uses the displacement sent with the last movement packet,
        // not the velocity left over after friction at the end of the client tick.
        Vec3 v = p.position().subtract(p.oldPosition());
        if (v.lengthSqr()>16) v=Vec3.ZERO;
        return p.onGround() ? new Vec3(v.x,0,v.z) : v;
    }

    static Path trace(Entity owner, Vec3 pos, Vec3 velocity) {
        var world = owner.level();
        var points = new ArrayList<Vec3>();
        points.add(pos);
        for (int i=0; i<Envelope.TICKS; i++) {
            BlockPos block = BlockPos.containing(pos);
            if (!world.getChunkSource().hasChunk(block.getX()>>4,block.getZ()>>4) || pos.y < world.getMinY()-4) break;
            boolean wet = world.getFluidState(block).is(FluidTags.WATER);
            velocity = velocity.add(0,-.03,0).scale(wet ? .8f : DRAG);
            Vec3 next = pos.add(velocity);
            var collision = world.clip(new ClipContext(pos,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner));
            boolean hit = collision.getType() != HitResult.Type.MISS;
            if (hit) next = collision.getLocation();
            for (Entity e : world.getEntities(owner,new AABB(pos,next).inflate(.45),
                    e -> !e.isSpectator() && e.isPickable() && !e.isPassengerOfSameVehicle(owner))) {
                var box = e.getBoundingBox().inflate(.3);
                var cross = box.clip(pos,next);
                if (cross.isPresent() || box.contains(pos)) {
                    next = cross.orElse(pos);
                    hit = true;
                }
            }
            points.add(next);
            if (hit) return new Path(points,true);
            pos = next;
        }
        return new Path(points,false);
    }

    // At fractional tick t, displacement = S(t)*(aim + inherited velocity) - G(t)*up.
    // S and G are linear within each tick. Solve |aim|² = SPEED² for both arcs.
    static Shot solve(Player p, Vec3 target, Mode mode, boolean high) {
        return solve(p,target,mode,high,false);
    }
    static boolean reachable(Player p,Vec3 target) {
        return solve(p,target,Mode.CURRENT,false,true)!=null ||
                Config.JUMP.on() && solve(p,target,Mode.JUMP,false,true)!=null ||
                Config.SPRINT.on() && solve(p,target,Mode.SPRINT,false,true)!=null;
    }
    private static Shot solve(Player p,Vec3 target,Mode mode,boolean high,boolean ignoreBlocks) {
        return solve(p,target,mode,high,ignoreBlocks,null);
    }
    static Shot solveV2(Player p,Vec3 target,Mode mode,Launch.Request request) {
        return solve(p,target,mode,false,false,new Launch.Choice(request));
    }
    private static Shot solve(Player p,Vec3 target,Mode mode,boolean high,boolean ignoreBlocks,Launch.Choice choice) {
        Vec3 start = choice==null?origin(p):Launch.start(p), carry = choice==null?inertia(p):Launch.carry(p);
        if (mode != Mode.CURRENT) {
            if (!p.onGround() || p.isInWater() || !p.level().noCollision(p,p.getBoundingBox().move(0,.42,0))) return null;
            carry = p.getDeltaMovement().multiply(1,0,1);
            if (mode == Mode.SPRINT || p.isSprinting())
                carry = carry.add(Vec3.directionFromRotation(0,p.getYRot()).scale(.2));
            carry = carry.add(0,.42,0);
            start = start.add(carry);
        }
        Vec3 delta = target.subtract(start);
        double s=0, g=0, ds=1, dg=0;
        Shot best = null;
        int ticks=choice!=null && choice.request.refine || ignoreBlocks && Config.STRIKE_ENGINE.v3()?Envelope.TICKS:180;
        for (int i=0;i<ticks;i++) {
            ds *= DRAG;
            dg = (dg+.03)*DRAG;
            Vec3 u = delta.add(0,g,0).subtract(carry.scale(s));
            Vec3 v = new Vec3(0,dg,0).subtract(carry.scale(ds));
            double a = v.lengthSqr()-SPEED*SPEED*ds*ds;
            double b = u.dot(v)-SPEED*SPEED*s*ds;
            double c = u.lengthSqr()-SPEED*SPEED*s*s;
            double disc = b*b-a*c;
            if (disc>=0) for (int sign=-1;sign<=1;sign+=2) {
                double f = Math.abs(a)<1e-12 ? -c/(2*b) : (-b+sign*Math.sqrt(disc))/a;
                if (!(f>0 && f<=1)) continue;
                Vec3 aim = u.add(v.scale(f)).normalize().scale(SPEED);
                if(ignoreBlocks) return new Shot(mode,aim,null);
                if(choice!=null) {
                    choice.test(p,mode,start,carry,aim,target);
                    continue;
                }
                Path path = trace(p,start,aim.add(carry));
                if (path.hit && path.end().distanceToSqr(target)<.0225) {
                    best = new Shot(mode,aim,path);
                    if (!high) return best;
                }
            }
            s+=ds;
            g+=dg;
        }
        return choice==null?best:choice.selected;
    }
}
