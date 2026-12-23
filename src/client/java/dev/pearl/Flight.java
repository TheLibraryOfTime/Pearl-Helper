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
    record Path(List<Vec3> points, boolean hit,BlockHitResult block) {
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
    static Vec3 inertia(Player p) {
        // ServerPlayer uses the displacement sent with the last movement packet,
        // not the velocity left over after friction at the end of the client tick.
        Vec3 v = p.position().subtract(p.oldPosition());
        if (v.lengthSqr()>16) v=Vec3.ZERO;
        return p.onGround() ? new Vec3(v.x,0,v.z) : v;
    }

    record Physics(double gravity,double air,double water,boolean after) {}
    static final Physics PEARL=new Physics(.03,DRAG,.8f,false);
    static Path trace(Entity owner, Vec3 pos, Vec3 velocity) {
        return trace(owner,pos,velocity,PEARL,Envelope.TICKS,null);
    }
    static Path trace(Entity owner, Vec3 pos, Vec3 velocity,Physics physics,int ticks,Entity projectile) {
        var world = owner.level();
        var points = new ArrayList<Vec3>();
        points.add(pos);
        for (int i=0; i<ticks; i++) {
            BlockPos block = BlockPos.containing(pos);
            if (!world.getChunkSource().hasChunk(block.getX()>>4,block.getZ()>>4) || pos.y < world.getMinY()-4) break;
            boolean wet = world.getFluidState(block).is(FluidTags.WATER);
            double drag=wet?physics.water:physics.air;
            if(!physics.after) velocity = velocity.add(0,-physics.gravity,0).scale(drag);
            Vec3 next = pos.add(velocity);
            if(physics.after) velocity=velocity.scale(drag).add(0,-physics.gravity,0);
            var collision = world.clip(new ClipContext(pos,next,ClipContext.Block.COLLIDER,
                    physics.water==0?ClipContext.Fluid.ANY:ClipContext.Fluid.NONE,owner));
            boolean hit = collision.getType() != HitResult.Type.MISS;
            if (hit) next = collision.getLocation();
            for (Entity e : world.getEntities(owner,new AABB(pos,next).inflate(.45),
                    e -> e!=projectile && !e.isSpectator() && e.isPickable() && !e.isPassengerOfSameVehicle(owner))) {
                var box = e.getBoundingBox().inflate(.3);
                var cross = box.clip(pos,next);
                if (cross.isPresent() || box.contains(pos)) {
                    next = cross.orElse(pos);
                    collision=null;
                    hit = true;
                }
            }
            points.add(next);
            if (hit) return new Path(points,true,collision);
            pos = next;
        }
        return new Path(points,false,null);
    }

    // At fractional tick t, displacement = S(t)*(aim + inherited velocity) - G(t)*up.
    // S and G are linear within each tick. Solve |aim|² = SPEED² for both arcs.
    static boolean reachable(Player p,Vec3 target) {
        return solve(p,target,Mode.CURRENT,null)!=null ||
                Config.JUMP.on() && solve(p,target,Mode.JUMP,null)!=null ||
                Config.SPRINT.on() && solve(p,target,Mode.SPRINT,null)!=null;
    }
    static Shot solve(Player p,Vec3 target,Mode mode,Launch.Request request) {
        Launch.Choice choice=request==null?null:new Launch.Choice(request);
        Vec3 start=Launch.start(p), carry=Launch.carry(p);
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
        for (int i=0;i<Envelope.TICKS;i++) {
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
                if(choice==null) return new Shot(mode,aim,null);
                choice.test(p,mode,start,carry,aim,target);
            }
            s+=ds;
            g+=dg;
        }
        return choice==null?null:choice.selected;
    }
}
