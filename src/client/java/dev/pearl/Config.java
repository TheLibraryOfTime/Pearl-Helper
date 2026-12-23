package dev.pearl;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.util.*;

enum Config {
    INTERCEPT("Interceptor",0), RANGE("Detection range",64,8,128,4), MIN("Min. distance",5,0,50,1),
    REACTION("Reaction ms",0,0,1000,50), MCF("Middle click friend",1), FRIENDS("Ignore friends",1),
    ONLY("Targets only",0), ENEMY_PATH("Enemy paths",0), TRACK("Refresh on release",1),
    FOLLOW("Match",1,"Impact","Landing"), IARC("Arc",0,"Stable","Low","High"),
    COMBAT("Only in combat",0), SAME("Same opponent",1), ALL("Match all",0),
    RECEIVED("Received  /  s",10,0,60,1), DEALT("Dealt  /  s",0,0,60,1), MUTUAL("Mutual  /  s",0,0,60,1),
    MODE("Throw mode",1,"Instant","Confirm","Keybind"), DELAY("Delay ms",0,0,5000,50),
    ROTATE("Silent rotation",1), SWAP("Silent swap",1), JUMP("Auto jump",1), SPRINT("Sprint jump",0),
    RESET("Reset after throw",1), EXPIRE("Reset out of range",0),
    GRACE("Grace period s",3,0,60,1), ARC("Arc",0,"Stable","Low","High"),
    GUARD("Reject risky throws",0), TOLERANCE("Risk radius / cm",100,25,300,25),
    RADIUS("Map radius",80,20,128,4),
    LIVE("Live players",1), LAND("Landing preview",1), REQUIRED("Required mode",1), ROUTE("Target path",1),
    SPREAD("Spread samples",0), MODEL("Preview model",0,"Skin","Box"), DOME("Range dome",0),
    SENS("Orbit speed %",100,25,200,5), ZOOM("Zoom",1,"Center","Cursor"),
    SPEED("Flight speed m/s",24,4,80,4), TERRAIN("Dome mode",1,"Classic","Terrain"),
    TRAJECTORY("Trajectory",1), STYLE("Line",0,"Solid","Dashed","Dots","Pulse","Gradient"),
    MARK("Impact",5,"Ring","Cross","Box","Pulse","None","Dot"), COLOR("Colour",0,"Mint","Sky","Gold","Pink","White"),
    SIZE("Thickness",1,1,4,1), FLYING("My flying pearls",1), COMPARE("Compare paths",1),
    ALERTS("Notifications",1), HUD("Target HUD",1), DEBUG("Debug overlay",0),
    NX("Notice X",98,0,100,1), NY("Notice Y",8,0,100,1),
    HX("Status X",2,0,100,1), HY("Status Y",85,0,100,1);

    static final Set<String> friends = new TreeSet<>(), targets = new TreeSet<>();
    private static final java.nio.file.Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pearlhelper.json");
    private static boolean writable=true;
    final String label;
    final String[] choices;
    final int min,max,step;
    int value;
    Config(String label,int v) { this(label,v,"Off","On"); }
    Config(String label,int v,String... choices) { this(label,v,0,choices.length-1,1,choices); }
    Config(String label,int v,int min,int max,int step,String... choices) {
        this.label=label; value=v; this.min=min; this.max=max; this.step=step; this.choices=choices;
    }
    boolean on() { return value!=0; }
    String text() { return choices.length==0 ? Integer.toString(value) : choices[value]; }
    void change(int n) {
        int next=value+n*step;
        value=choices.length==0 ? Math.clamp(next,min,max) : Math.floorMod(next,max+1);
    }
    boolean visible() {
        return this!=TOLERANCE || GUARD.on();
    }
    private static int old(JsonObject data,String name,int fallback) {
        return data.has(name)?data.get(name).getAsInt():fallback;
    }
    static void migrate(JsonObject data) {
        if(old(data,"STRIKE_ENGINE",2)==0) {
            ARC.value=old(data,"HIGH",0)==1?2:1;
            GUARD.value=0;
        }
        if(old(data,"INTER_ENGINE",2)==0) {
            IARC.value=old(data,"IHIGH",old(data,"HIGH",0))==1?2:1;
            TRACK.value=FOLLOW.value=0;
        }
        if(old(data,"MAP_ENGINE",2)==0) ZOOM.value=0;
        if(old(data,"MAP_ENGINE",2)<2) TERRAIN.value=0;
        int line=old(data,"LINE_ENGINE",2);
        if(line<2) COMPARE.value=0;
        if(line>0 && data.has("LINE_ENGINE")) {
            STYLE.value=0;
            MARK.value=old(data,"DOT",1)==1?5:4;
        }
    }
    static void load() {
        if (!Files.exists(FILE)) return;
        try {
            JsonObject data=com.google.gson.JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for (Config c:values()) if (data.has(c.name())) c.value=Math.clamp(data.get(c.name()).getAsInt(),c.min,c.max);
            if(data.has("STRIKE_ENGINE") || data.has("profiles") || data.has("HIGH")) {
                var backup=FILE.resolveSibling("pearlhelper.pre-3.5.json");
                if(!Files.exists(backup)) Files.copy(FILE,backup);
                migrate(data);
            }
            if(data.has("friends")) data.getAsJsonArray("friends").forEach(e->friends.add(e.getAsString()));
            if(data.has("targets")) data.getAsJsonArray("targets").forEach(e->targets.add(e.getAsString()));
        } catch(Exception e) {
            writable=false;
            Pearl.LOG.warn("Cannot load or back up Pearl Helper config; keeping original file",e);
        }
    }
    static void save() {
        if(!writable) return;
        try {
            var gson=new GsonBuilder().setPrettyPrinting().create();
            var data=new JsonObject();
            for(Config c:values()) data.addProperty(c.name(),c.value);
            data.addProperty("schema",350);
            data.add("friends",gson.toJsonTree(friends));
            data.add("targets",gson.toJsonTree(targets));
            Files.writeString(FILE,gson.toJson(data));
        } catch(Exception e) { Pearl.LOG.warn("Cannot save Pearl Helper config",e); }
    }
}
