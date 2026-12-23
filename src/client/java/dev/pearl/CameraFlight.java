package dev.pearl;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import java.util.List;
import static dev.pearl.Pearl.*;

final class CameraFlight {
    private long lastFrame;
    private Vec3 velocity=Vec3.ZERO;
    void stop() { lastFrame=0; velocity=Vec3.ZERO; }
    private static final double SIZE=.20;

    private static boolean down(int key) {
        return InputConstants.isKeyDown(mc.getWindow(),key);
    }

    Vec3 input(float yaw,float pitch) {
        long time=System.nanoTime();
        double dt=lastFrame==0?0:Math.min(.075,(time-lastFrame)*1e-9);
        lastFrame=time;
        if(!mc.isWindowActive() || dt<=0) return Vec3.ZERO;
        int forward=(down(GLFW.GLFW_KEY_W)?1:0)-(down(GLFW.GLFW_KEY_S)?1:0);
        int right=(down(GLFW.GLFW_KEY_D)?1:0)-(down(GLFW.GLFW_KEY_A)?1:0);
        int up=(down(GLFW.GLFW_KEY_SPACE)?1:0)-(down(GLFW.GLFW_KEY_LEFT_SHIFT)?1:0);
        Vec3 direction=Vec3.directionFromRotation(pitch,yaw).scale(forward)
                .add(Vec3.directionFromRotation(0,yaw+90).scale(right)).add(0,up,0);
        double speed=Config.SPEED.value*(down(GLFW.GLFW_KEY_LEFT_CONTROL)?Config.BOOST.value/10d:1);
        Vec3 desired=direction.normalize().scale(speed);
        velocity=Config.SMOOTH.on()?velocity.lerp(desired,1-Math.exp(-18*dt)):desired;
        return velocity.scale(dt);
    }

    // Resolve against vanilla collision shapes per axis. Short steps prevent corner
    // cutting and keep a wall from swallowing the tangential component of movement.
    static Vec3 move(Vec3 from,Vec3 delta,boolean slide) {
        if(mc.level==null || delta.lengthSqr()<1e-12) return from;
        int count=Math.max(1,(int)Math.ceil(delta.length()/(slide?.12:.16)));
        Vec3 step=delta.scale(1d/count),pos=from;
        for(int i=0;i<count;i++) {
            Vec3 next=pos.add(step);
            if(!mc.level.getChunkSource().hasChunk((int)Math.floor(next.x)>>4,(int)Math.floor(next.z)>>4)) break;
            AABB box=AABB.ofSize(pos,SIZE,SIZE,SIZE);
            Vec3 actual=Entity.collideBoundingBox(null,step,box,mc.level,List.of());
            pos=pos.add(actual);
            if(actual.lengthSqr()<1e-14 || !slide && actual.distanceToSqr(step)>1e-12) break;
        }
        return pos;
    }
}
