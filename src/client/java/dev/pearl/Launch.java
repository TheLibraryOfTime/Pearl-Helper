package dev.pearl;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import static dev.pearl.Flight.*;

/** V2: position transmitted by vanilla and scatter around each feasible angle. */
public final class Launch {
    private static Vec3 sent=Vec3.ZERO, motion=Vec3.ZERO;
    private static int tick;
    private static LocalPlayer source;
    static void reset() { source=null; }
    public static void record(LocalPlayer p,Vec3 before,Vec3 after) {
        source=p;
        tick=p.tickCount;
        sent=after;
        motion=after.subtract(before);
        if(motion.lengthSqr()>16) motion=Vec3.ZERO;
    }
    private static boolean fresh(Player p) {
        return p==source && tick==p.tickCount && sent.distanceToSqr(p.position())<.001;
    }
    static Vec3 start(Player p) {
        return (fresh(p)?sent:p.position()).add(0,p.getEyeHeight()-.1f,0);
    }
    static Vec3 carry(Player p) {
        if(!fresh(p)) return inertia(p);
        return p.onGround()?motion.multiply(1,0,1):motion;
    }
    static Vec3 direction(float yaw,float pitch) {
        float y=yaw*Mth.DEG_TO_RAD, x=pitch*Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(y)*Mth.cos(x),-Mth.sin(x),Mth.cos(y)*Mth.cos(x)).normalize().scale(SPEED);
    }
    // One standard deviation per axis of vanilla's triangular launch noise.
    private static final double SIGMA=.0172275*SPEED/Math.sqrt(6);
    private static final Vec3[] OFFSETS={
        new Vec3(SIGMA,0,0), new Vec3(-SIGMA,0,0), new Vec3(0,SIGMA,0),
        new Vec3(0,-SIGMA,0), new Vec3(0,0,SIGMA), new Vec3(0,0,-SIGMA)
    };
    static final class Request {
        final int arc;
        final Vec3 landing;
        final boolean guard,refine;
        boolean rejected;
        Request(int arc,Vec3 landing,boolean guard,boolean refine) {
            this.arc=arc; this.landing=landing; this.guard=guard; this.refine=refine;
        }
    }
    static final class Choice {
        final Request request;
        double best=Double.POSITIVE_INFINITY;
        Shot selected;
        Choice(Request request) { this.request=request; }

        void test(Player p,Mode mode,Vec3 start,Vec3 carry,Vec3 aim,Vec3 target) {
            float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z));
            float pitch=(float)Math.toDegrees(Math.atan2(-aim.y,aim.horizontalDistance()));
            Vec3 direction=direction(yaw,pitch);
            float sendYaw=yaw,sendPitch=pitch;
            if(request.refine) {
                // Vanilla indexes a 65536-entry sine table. The analytical angle can
                // truncate into the neighbouring cell, especially for negative yaw.
                double error=direction.distanceToSqr(aim);
                for(int i=-2;i<=2;i++) for(int j=-2;j<=2;j++) {
                    float y=Mth.wrapDegrees(yaw+i*(180f/65536));
                    float x=Math.clamp(pitch+j*(180f/65536),-90f,90f);
                    Vec3 candidate=direction(y,x);
                    double d=candidate.distanceToSqr(aim);
                    if(d<error) { error=d; direction=candidate; sendYaw=y; sendPitch=x; }
                }
            }
            Vec3 velocity=direction.add(carry);
            Path path=trace(p,start,velocity);
            if(request.refine && (!path.hit() || path.end().distanceToSqr(target)>.0225) &&
                    (sendYaw!=yaw || sendPitch!=pitch)) {
                sendYaw=yaw; sendPitch=pitch;
                velocity=direction(yaw,pitch).add(carry);
                path=trace(p,start,velocity);
            }
            if(!path.hit() || path.end().distanceToSqr(target)>.0225) return;
            Vec3 goal=request.landing==null?target:request.landing;
            double error=distance(path,goal);
            double sum=0;
            int misses=0;
            if(request.arc==0 || request.guard) {
                for(Vec3 offset:OFFSETS) {
                    Path sample=trace(p,start,velocity.add(offset));
                    double miss=sample.hit()?distance(sample,goal):10;
                    if(miss>Config.TOLERANCE.value/100d) misses++;
                    sum+=Math.min(10,miss);
                }
            }
            if(request.guard && misses>=3) { request.rejected=true; return; }
            double score=switch(request.arc) {
                case 1 -> path.points().size();
                case 2 -> -path.points().size();
                default -> error+sum/OFFSETS.length;
            };
            if(score<best) {
                best=score;
                selected=new Shot(mode,aim,path,sendYaw,sendPitch);
            }
        }
        private double distance(Path path,Vec3 goal) {
            return (request.landing==null?path.end():path.landing()).distanceTo(goal);
        }
    }
}
