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
    FOLLOW("Match",1,"Impact","Landing"), IARC("Arc",0,"Stable","Low","High"), IHIGH("Prefer high arc",0),
    COMBAT("Only in combat",0), SAME("Same opponent",1), ALL("Match all",0),
    RECEIVED("Received  /  s",10,0,60,1), DEALT("Dealt  /  s",0,0,60,1), MUTUAL("Mutual  /  s",0,0,60,1),
    MODE("Throw mode",1,"Instant","Confirm","Keybind"), DELAY("Delay ms",0,0,5000,50),
    ROTATE("Silent rotation",1), SWAP("Silent swap",1), JUMP("Auto jump",1), SPRINT("Sprint jump",0),
    HIGH("Prefer high arc",0), RESET("Reset after throw",1), EXPIRE("Reset out of range",0),
    GRACE("Grace period s",3,0,60,1), ARC("Arc",0,"Stable","Low","High"),
    GUARD("Reject risky throws",0), TOLERANCE("Risk radius / cm",100,25,300,25),
    RADIUS("Map radius",80,20,128,4),
    LIVE("Live players",1), LAND("Landing preview",1), REQUIRED("Required mode",1), ROUTE("Target path",1),
    SPREAD("Spread samples",0), MODEL("Preview model",0,"Skin","Box"), DOME("Range dome",0),
    SENS("Orbit speed %",100,25,200,5), ZOOM("Zoom to cursor",1),
    TRAJECTORY("Trajectory",1), STYLE("Line",0,"Solid","Dashed","Dots","Pulse","Gradient"),
    MARK("Impact",0,"Ring","Cross","Box","Pulse","None"), COLOR("Colour",0,"Mint","Sky","Gold","Pink","White"),
    SIZE("Thickness",1,1,4,1), FLYING("My flying pearls",1), DOT("Impact dot",1),
    ALERTS("Notifications",1), HUD("Target HUD",1), DEBUG("Debug overlay",0),
    NX("Notice X",98,0,100,1), NY("Notice Y",8,0,100,1),
    HX("Status X",2,0,100,1), HY("Status Y",85,0,100,1),
    INTER_ENGINE("Engine Version",2,"V1","V2","V3"), STRIKE_ENGINE("Engine Version",2,"V1","V2","V3"),
    MAP_ENGINE("Engine Version",2,"V1","V2","V3"), LINE_ENGINE("Engine Version",2,"V1","V2","V3");

    static final Set<String> friends = new TreeSet<>(), targets = new TreeSet<>();
    private static final java.nio.file.Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pearlhelper.json");
    final String label;
    final String[] choices;
    final int min,max,step;
    int value;
    private final int[] profiles=new int[3];
    Config(String label,int v) { this(label,v,"Off","On"); }
    Config(String label,int v,String... choices) { this(label,v,0,choices.length-1,1,choices); }
    Config(String label,int v,int min,int max,int step,String... choices) {
        this.label=label; value=v; Arrays.fill(profiles,v); this.min=min; this.max=max; this.step=step; this.choices=choices;
    }
    boolean on() { return value!=0; }
    boolean v3() { return value==2; }
    String text() { return choices.length==0 ? Integer.toString(value) : choices[value]; }
    void change(int n) {
        int next=value+n*step;
        value=choices.length==0 ? Math.clamp(next,min,max) : Math.floorMod(next,max+1);
    }
    // Keep safety filters / key bindings common. Each engine owns its tuning.
    Config profile() {
        if(ordinal()>=RANGE.ordinal() && ordinal()<=REACTION.ordinal() || this==IARC || this==TRACK || this==FOLLOW) return INTER_ENGINE;
        if(this==MODE || this==DELAY || this==GRACE || this==RESET || this==EXPIRE || this==ARC || this==GUARD || this==TOLERANCE) return STRIKE_ENGINE;
        if(ordinal()>=RADIUS.ordinal() && ordinal()<=ZOOM.ordinal()) return MAP_ENGINE;
        if(this==COLOR || this==SIZE || this==FLYING || this==DOT) return LINE_ENGINE;
        return null;
    }
    void select(int version) {
        if(value==version) return;
        for(Config c:values()) if(c.profile()==this) {
            c.profiles[value]=c.value;
            c.value=c.profiles[version];
        }
        value=version;
        save();
    }
    boolean visible() {
        return switch(this) {
            case TRACK,FOLLOW,IARC -> INTER_ENGINE.on();
            case HIGH -> !STRIKE_ENGINE.on();
            case IHIGH -> !INTER_ENGINE.on();
            case ARC,GUARD -> STRIKE_ENGINE.on();
            case TOLERANCE -> STRIKE_ENGINE.on() && GUARD.on();
            case SENS,ZOOM -> MAP_ENGINE.on();
            case STYLE,MARK -> !LINE_ENGINE.on();
            case DOT -> LINE_ENGINE.on();
            default -> true;
        };
    }
    static void load() {
        if (!Files.exists(FILE)) return;
        try {
            JsonObject data=com.google.gson.JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for (Config c:values()) if (data.has(c.name())) c.value=Math.clamp(data.get(c.name()).getAsInt(),c.min,c.max);
            if(!data.has("IHIGH")) IHIGH.value=HIGH.value;
            JsonObject other=data.has("inactive")?data.getAsJsonObject("inactive"):new JsonObject();
            JsonObject saved=data.has("profiles")?data.getAsJsonObject("profiles"):new JsonObject();
            for(Config c:values()) if(c.profile()!=null) {
                Arrays.fill(c.profiles,c.value);
                int active=c.profile().value;
                if(active<2 && other.has(c.name()))
                    c.profiles[1-active]=Math.clamp(other.get(c.name()).getAsInt(),c.min,c.max);
                if(saved.has(c.name())) {
                    var values=saved.getAsJsonArray(c.name());
                    for(int i=0;i<Math.min(3,values.size());i++)
                        c.profiles[i]=Math.clamp(values.get(i).getAsInt(),c.min,c.max);
                }
                c.profiles[active]=c.value;
            }
            if(data.has("friends")) data.getAsJsonArray("friends").forEach(e->friends.add(e.getAsString()));
            if(data.has("targets")) data.getAsJsonArray("targets").forEach(e->targets.add(e.getAsString()));
        } catch(Exception e) { Pearl.LOG.warn("Cannot read Pearl Helper config",e); }
    }
    static void save() {
        try {
            var gson=new GsonBuilder().setPrettyPrinting().create();
            var data=new JsonObject();
            for(Config c:values()) data.addProperty(c.name(),c.value);
            var saved=new JsonObject();
            for(Config c:values()) if(c.profile()!=null) {
                c.profiles[c.profile().value]=c.value;
                saved.add(c.name(),gson.toJsonTree(c.profiles));
            }
            data.add("profiles",saved);
            data.add("friends",gson.toJsonTree(friends));
            data.add("targets",gson.toJsonTree(targets));
            Files.writeString(FILE,gson.toJson(data));
        } catch(Exception e) { Pearl.LOG.warn("Cannot save Pearl Helper config",e); }
    }
}
