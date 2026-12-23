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
    GRACE("Out of range delay (s)",3,0,60,1), ARC("Arc",0,"Stable","Low","High"),
    GUARD("Reject risky throws",0), TOLERANCE("Risk radius / cm",100,25,300,25),
    CAMERA("Camera mode",0,"Orbit","Freecam"), REMEMBER("Remember mode",1),
    LOOK("Freecam sensitivity %",100,10,250,5), INVERT("Invert vertical look",0),
    BOOST("Boost x10",25,10,50,5), SMOOTH("Smooth movement",0), CROSSHAIR("Crosshair",1),
    RADIUS("Map radius",80,20,128,4),
    LIVE("Live players",1), LAND("Landing preview",1), REQUIRED("Required mode",1), ROUTE("Target path",1),
    SPREAD("Spread samples",0), MODEL("Preview model",0,"Skin","Box"), DOME("Range dome",0),
    SENS("Orbit speed %",100,25,200,5), ZOOM("Zoom",1,"Center","Cursor"),
    SPEED("Flight speed m/s",24,4,80,4), TERRAIN("Dome mode",1,"Classic","Terrain"),
    TRAJECTORY("Trajectory",1), STYLE("Line",0,"Solid","Dashed","Dots","Pulse","Gradient"),
    MARK("Impact",5,"Ring","Cross","Box","Pulse","None","Dot"), COLOR("Colour",0,"Mint","Sky","Gold","Pink","White"),
    SIZE("Thickness",1,1,4,1), FLYING("My flying pearls",1), COMPARE("Compare paths",1),
    OPACITY("Line opacity %",100,10,100,5), OFFSET("Offset",1), PRESET("Position",0,"Default","Hand","Centered","Left","Custom"),
    OX("X / cm",28,-100,100,1), OY("Y / cm",-18,-100,100,1), OZ("Z / cm",15,-100,100,1),
    FADE("Convergence (m)",6,1,24,1), MIRROR("Mirror offhand",1), PERSPECTIVE("Perspective",1),
    ESP("Landing ESP",1), SHAPE("Render mode",2,"Outline","Filled","Both","Face","Corners","Pulse"),
    TINT("ESP colour",0,"Mint","Sky","Gold","Pink","White"), FILL("Fill opacity %",20,0,100,5),
    EDGE("Outline width",1,1,4,1), IMPACT("Impact point",1), HITBOX("Player hitbox",0),
    METERS("Distance",0), TIME("Flight time",0), DYNAMIC("Dynamic colour",1), SCATTER("Spread preview",0),
    ASSIST("Throw Assist",0), TOP("Target surface",1,"All Faces","Top Only"), SILENT("Silent rotation",1), LIMIT("Max angle (deg)",5,1,30,1),
    PRESERVE("Preserve arc",1), CORRECTED("Corrected path",1), ORIGINAL("Original path",0),
    CORRECTION("Correction point",1), FALLBACK("Normal fallback",1),
    PEARLS("Ender pearl",1), BOW("Bow",0), CROSSBOW("Crossbow",0), TRIDENT("Trident",0), SNOW("Snowball",0), EGG("Egg",0),
    EXP("XP bottle",0), SPLASH("Splash potion",0), LINGER("Lingering potion",0), WIND("Wind charge",0), ROD("Fishing rod",0),
    OTHERS("Other players",0), PALS("Include friends",0), OTHER_PEARLS("Held pearls of others",0),
    FIRED("Flying projectiles",0), OWN("Include own",1), HOSTILE("Include mobs",1),
    ARROWS("Flying arrows",0), SPEARS("Flying tridents",0), FLAKES("Flying snowballs",0), EGGS("Flying eggs",0),
    BOTTLES("Flying XP bottles",0), POTIONS("Flying potions",0), BALLS("Fireballs",0), DRAGON("Dragon fireballs",0),
    SKULLS("Wither skulls",0), GUSTS("Flying wind charges",0), ROCKETS("Flying fireworks",0),
    DISTANCE("Render range",64,8,160,8), STEPS("Simulation ticks",160,20,400,20),
    ALERTS("Notifications",1), HUD("Target HUD",1), DEBUG("Debug overlay",0),
    WATERMARK("Watermark",1), SCALE("Watermark size %",100,50,200,5), BACK("Background",1),
    ALPHA("Background %",85,0,100,5), ACCENT("Accent",0,"Mint","Sky","Gold","Pink","White"),
    VERSION("Show version",1), ICON("Show icon",1),
    IRON("Iron Dome",0), PROTECT("Protection radius",32,4,96,1), DETECT("Detection range",96,8,192,4),
    STRATEGY("Mode",0,"Smart","Earliest","Accuracy","Closest"),
    PRIORITY("Priority",0,"Dome first","Pearl first","Dome only","Fallback"),
    IROT("Silent rotation",1), ISWAP("Silent swap",1), IOFF("Use offhand",1), WAIT("Reaction ms",0,0,1000,50),
    INEW("Launch inside",1), INCOMING("Incoming",1), TRANSIT("Passing through",1),
    IOWN("Ignore own",1), ITEAM("Ignore friends",1), ITARGET("Targets only",0), ICOMBAT("Only in combat",0), UNKNOWN("Unknown owner",0),
    COMPENSATE("Movement correction",1), LATENCY("Latency correction",1), AUTOPING("Automatic ping",1),
    MANUALPING("Manual ping ms",50,0,500,5), EXTRA("Extra ticks",0,-5,10,1), HORIZON("Prediction ticks",100,10,180,5),
    ANALYSE("Spread samples",1), CONFIDENCE("Min. confidence %",60,0,100,5),
    SAFE("Avoid knockback",1), MINIMUM("Min. distance",3,0,16,1), RESERVE("Keep charges",0,0,64,1),
    RETRY("Retry missed shots",0), ATTEMPTS("Max attempts",1,1,4,1),
    INOTIFY("Notifications",1), IHUD("Iron Dome HUD",1), IRING("Protection dome",0), IPATH("Pearl path",0),
    WPATH("Charge path",0), IPOINT("Intercept point",1), TRACKED("Tracked pearls",0), SHOWCONF("Show confidence",1),
    SHOWTIME("Time to intercept",1), ICOLOR("Dome colour",0,"Mint","Sky","Gold","Pink","White"), IALPHA("Dome opacity %",45,5,100,5),
    STASIS("Stasis Finder",0), SRANGE("Scan radius",96,8,192,4), INTERVAL("Scan ticks",10,2,40,2),
    CONFIRM("Confirm seconds",2,1,10,1), BUBBLES("Require bubbles",1), SOUL("Require soul sand",1),
    EMPTY("Find empty columns",0), SKIPOWN("Ignore own",0), AUTOPOINT("Auto waypoint",0),
    SNOTIFY("Notifications",1), CHIME("Sound",1), SALERT("Repeat delay (s)",0,0,600,10),
    SHUD("Nearby pulls HUD",1), ENTRIES("Max entries",5,1,8,1), HIDEEMPTY("Hide when empty",1), SSCALE("HUD scale %",100,60,150,5),
    MARKERS("Waypoints",1), WDIST("Distance",1), WXYZ("Coordinates",0), WDIR("Direction",1),
    BEAM("Beam",0), PERSIST("Save waypoints",1), REMOVE("Remove inactive",0),
    TIPS("Feature tips",1), FIRST("First tip (min)",3,1,60,1), EVERY("Interval (min)",20,1,120,1), DURATION("Duration (s)",12,4,60,1),
    QUIET("Hide in combat",1), MENUS("Hide in menus",1), UNIQUE("Avoid repeats",1), BELL("Sound",0),
    NX("Notice X",98,0,100,1), NY("Notice Y",8,0,100,1),
    HX("Status X",2,0,100,1), HY("Status Y",85,0,100,1),
    WX("Logo X",2,0,100,1), WY("Logo Y",2,0,100,1), TAB("Last tab",0,0,13,1),
    IX("Iron X",2,0,100,1), IY("Iron Y",22,0,100,1), SX("Pull X",98,0,100,1), SY("Pull Y",60,0,100,1),
    HINTS("Strike controls",1);

    static final Set<String> friends = new TreeSet<>(), targets = new TreeSet<>();
    static String prefix="+";
    static final int[] scroll=new int[14];
    static final Set<String> folded=new TreeSet<>();
    private static final java.nio.file.Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pearlhelper.json");
    private static boolean writable=true;
    final String label;
    final String[] choices;
    final int min,max,step,initial;
    int value;
    Config(String label,int v) { this(label,v,"Off","On"); }
    Config(String label,int v,String... choices) { this(label,v,0,choices.length-1,1,choices); }
    Config(String label,int v,int min,int max,int step,String... choices) {
        this.label=label; initial=value=v; this.min=min; this.max=max; this.step=step; this.choices=choices;
    }
    boolean on() { return value!=0; }
    String text() { return choices.length==0 ? Integer.toString(value) : choices[value]; }
    void change(int n) {
        int next=value+n*step;
        value=choices.length==0 ? Math.clamp(next,min,max) : Math.floorMod(next,max+1);
        if(this==PRESET && value<4) {
            OX.value=new int[]{28,42,0,-28}[value];
            OY.value=new int[]{-18,-31,0,-18}[value];
            OZ.value=new int[]{15,25,0,15}[value];
        }
    }
    boolean visible() {
        return switch(this) {
            case TOLERANCE -> GUARD.on();
            case GRACE -> EXPIRE.on();
            case ATTEMPTS -> RETRY.on();
            case MANUALPING -> LATENCY.on() && !AUTOPING.on();
            case CONFIDENCE -> ANALYSE.on();
            case OX,OY,OZ,PRESET,FADE,MIRROR,PERSPECTIVE -> OFFSET.on();
            default -> true;
        };
    }
    static boolean validPrefix(String s) {
        return s!=null && s.length()==1 && !Character.isSurrogate(s.charAt(0)) && !Character.isWhitespace(s.charAt(0)) &&
                !Character.isISOControl(s.charAt(0)) && !"/§".contains(s);
    }
    static void defaults() {
        for(Config c:values()) c.value=c.initial;
        prefix="+"; Arrays.fill(scroll,0); folded.clear();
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
    static boolean load() {
        if (!Files.exists(FILE)) return false;
        try {
            JsonObject data=com.google.gson.JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            if(old(data,"schema",0)<450) {
                var backup=FILE.resolveSibling("pearlhelper.pre-4.5.json");
                if(!Files.exists(backup)) Files.copy(FILE,backup);
            }
            if(old(data,"schema",0)<400) {
                var backup=FILE.resolveSibling("pearlhelper.pre-4.0.json");
                if(!Files.exists(backup)) Files.copy(FILE,backup);
            }
            defaults();
            friends.clear(); targets.clear();
            if(data.has("prefix") && validPrefix(data.get("prefix").getAsString())) prefix=data.get("prefix").getAsString();
            if(data.has("scroll")) {
                var a=data.getAsJsonArray("scroll");
                for(int i=0;i<Math.min(scroll.length,a.size());i++) scroll[i]=a.get(i).getAsInt();
            }
            if(data.has("folded")) data.getAsJsonArray("folded").forEach(e->folded.add(e.getAsString()));
            for (Config c:values()) if (data.has(c.name())) c.value=Math.clamp(data.get(c.name()).getAsInt(),c.min,c.max);
            if(data.has("STRIKE_ENGINE") || data.has("profiles") || data.has("HIGH")) {
                var backup=FILE.resolveSibling("pearlhelper.pre-3.5.json");
                if(!Files.exists(backup)) Files.copy(FILE,backup);
                migrate(data);
            }
            if(data.has("friends")) data.getAsJsonArray("friends").forEach(e->friends.add(e.getAsString()));
            if(data.has("targets")) data.getAsJsonArray("targets").forEach(e->targets.add(e.getAsString()));
            writable=true;
            return true;
        } catch(Exception e) {
            writable=false;
            Pearl.LOG.warn("Cannot load or back up Pearl Helper config; keeping original file",e);
            return false;
        }
    }
    static boolean save() {
        if(!writable) return false;
        try {
            var gson=new GsonBuilder().setPrettyPrinting().create();
            var data=new JsonObject();
            for(Config c:values()) data.addProperty(c.name(),c.value);
            data.addProperty("schema",450);
            data.addProperty("prefix",prefix);
            data.add("scroll",gson.toJsonTree(scroll));
            data.add("folded",gson.toJsonTree(folded));
            data.add("friends",gson.toJsonTree(friends));
            data.add("targets",gson.toJsonTree(targets));
            var temp=Files.createTempFile(FILE.getParent(),"pearlhelper-",".tmp");
            try {
                Files.writeString(temp,gson.toJson(data));
                Files.move(temp,FILE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                return true;
            } finally { Files.deleteIfExists(temp); }
        } catch(Exception e) { Pearl.LOG.warn("Cannot save Pearl Helper config",e); return false; }
    }
}
