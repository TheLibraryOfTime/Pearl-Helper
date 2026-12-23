package dev.pearl;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static dev.pearl.Config.*;
import static dev.pearl.Pearl.*;

final class Commands {
    private static final Map<String,Config> modules=Map.of("interceptor",INTERCEPT,"trajectory",TRAJECTORY,
            "throwassist",ASSIST,"landingesp",ESP,"watermark",WATERMARK,"debug",DEBUG,"dome",DOME,
            "irondome",IRON,"stasis",STASIS,"waypoints",MARKERS);
    static void bind(KeyMapping mapping,InputConstants.Key key) {
        if(mapping==binds.get("camera") && key.getType()==InputConstants.Type.MOUSE && key.getValue()<2)
            throw new IllegalArgumentException();
        mapping.setKey(key);
        KeyMapping.resetMapping();
        mc.options.save();
    }
    static void restore() {
        binds.values().forEach(b->b.setKey(b.getDefaultKey()));
        KeyMapping.resetMapping();
        mc.options.save();
    }
    static boolean conflict(KeyMapping key) {
        if(key.isUnbound()) return false;
        for(var b:mc.options.keyMappings) if(b!=key && b.same(key)) return true;
        return false;
    }
    static InputConstants.Key parse(String name) {
        String s=switch(name) {
            case "rshift" -> "right.shift";
            case "lshift" -> "left.shift";
            case "rctrl" -> "right.control";
            case "lctrl" -> "left.control";
            case "mmb" -> "mouse.middle";
            case "lmb" -> "mouse.left";
            case "rmb" -> "mouse.right";
            default -> name;
        };
        if(s.equals("none") || s.equals("escape")) return InputConstants.UNKNOWN;
        if(s.matches("mouse[1-8]")) return InputConstants.Type.MOUSE.getOrCreate(Integer.parseInt(s.substring(5))-1);
        if(!s.matches("[a-z0-9.]+") || s.matches("\\d{2,}") || s.matches(".*\\.\\d+")) throw new IllegalArgumentException();
        return InputConstants.getKey(s.startsWith("mouse.")?"key."+s:"key.keyboard."+s);
    }
    static boolean handle(String text) {
        String raw=text.strip();
        String lower=raw.toLowerCase(Locale.ROOT);
        boolean alias=lower.matches("\\.(help|prefix|toggle|pearl|add|remove|list|clear|menu|strike|hud|debug|bind|unbind|config|target|throw|version|status)(\\s.*)?");
        if(!raw.startsWith(prefix) && !alias) return false;
        String[] a=raw.substring(1).strip().toLowerCase(Locale.ROOT).split("\\s+");
        String arg=a.length>1?a[1]:"";
        try {
            switch(a[0]) {
                case "pearl","add","remove","list","clear" -> {
                    if(!legacy("."+String.join(" ",a))) throw new IllegalArgumentException();
                }
                case "help" -> {
                    chat("Prefix "+prefix+" | menu, strike, hud, debug, version, status");
                    chat("toggle <menu/strike/interceptor/trajectory/throwassist/landingesp/watermark/debug/dome>");
                    chat("add/remove friend|target <name>  •  list/clear friends|targets");
                    chat("target set <x> <y> <z> / info / clear  •  throw");
                    chat("bind <action> <key> / list / reset  •  unbind <action>");
                    chat("prefix <char>  •  config save/reload/reset");
                    chat("toggle irondome|stasis|waypoints  •  irondome status/range <m>/preview/stats/resetstats");
                    chat("stasis list/nearest/waypoint <id>/ignore <id>/clear");
                    chat("waypoint list/remove <id>/clear/toggle  •  tips on/off/next");
                }
                case "irondome" -> {
                    switch(arg) {
                        case "status","" -> chat(IRON.text()+" / "+PROTECT.value+"m / "+IronDome.status+" / tracking "+IronDome.count());
                        case "range" -> {
                            int r=Integer.parseInt(a[2]);
                            if(r<PROTECT.min || r>PROTECT.max) throw new IllegalArgumentException();
                            PROTECT.value=r;Config.save();chat("Protection: "+r+"m");
                        }
                        case "preview" -> open="preview";
                        case "stats" -> chat(IronDome.stats());
                        case "resetstats" -> {IronDome.resetStats();chat("Stats cleared");}
                        default -> throw new IllegalArgumentException();
                    }
                }
                case "stasis","waypoint" -> {
                    boolean points=a[0].equals("waypoint");
                    switch(arg) {
                        case "list","" -> {
                            var list=points?Stasis.waypoints():Stasis.nearby();
                            chat(a[0]+": "+list.size());
                            for(var p:list) chat(p.label()+" / "+p.status()+" / "+p.xyz());
                        }
                        case "nearest" -> OverlayPanel.nearest();
                        case "waypoint","remove" -> Stasis.mark(Stasis.find(Integer.parseInt(a[2])),arg.equals("waypoint"));
                        case "ignore" -> Stasis.ignore(Stasis.find(Integer.parseInt(a[2])));
                        case "clear" -> {if(points) Stasis.clearPoints();else Stasis.clearScans();chat(a[0]+" cleared");}
                        case "toggle" -> toggle(points?MARKERS:STASIS);
                        default -> throw new IllegalArgumentException();
                    }
                }
                case "tips" -> {
                    switch(arg) {
                        case "on","off" -> {TIPS.value=arg.equals("on")?1:0;Config.save();chat("Tips: "+TIPS.text());}
                        case "next" -> {if(TIPS.on() && ALERTS.on()) OverlayPanel.nextTip();else chat("Enable notifications and tips first");}
                        default -> throw new IllegalArgumentException();
                    }
                }
                case "prefix" -> {
                    String s=raw.substring(1).strip().replaceFirst("(?i)^prefix\\s*","");
                    if(!validPrefix(s)) throw new IllegalArgumentException();
                    prefix=s; Config.save(); chat("Prefix: "+prefix);
                }
                case "menu","strike","hud","toggle" -> {
                    String action=a[0].equals("toggle")?arg:a[0];
                    if(modules.containsKey(action)) toggle(modules.get(action));
                    else open=switch(action) {
                        case "menu" -> "settings";
                        case "strike" -> "manager";
                        case "hud" -> "hud";
                        default -> throw new IllegalArgumentException();
                    };
                }
                case "debug" -> toggle(DEBUG);
                case "version" -> chat("PearlHelper "+RELEASE);
                case "status" -> modules.forEach((id,c)->chat(id+" : "+c.text()));
                case "throw" -> queue();
                case "target" -> {
                    switch(arg) {
                        case "info" -> chat(target==null?"No target":Diagnostics.xyz(target)+" / "+mode(shot));
                        case "clear" -> { clear(); chat("Target cleared"); }
                        case "set" -> {
                            if(a.length!=5 || me==null) throw new IllegalArgumentException();
                            Vec3 point=new Vec3(Double.parseDouble(a[2]),Double.parseDouble(a[3]),Double.parseDouble(a[4]));
                            if(!(point.distanceTo(me.position())<=650)) throw new IllegalArgumentException();
                            lock(point); chat("Target: "+Diagnostics.xyz(point));
                        }
                        default -> throw new IllegalArgumentException();
                    }
                }
                case "bind","unbind" -> {
                    if(arg.equals("list")) binds.forEach((id,key)->chat(id+" : "+key.getTranslatedKeyMessage().getString()));
                    else if(arg.equals("reset") && a[0].equals("bind")) { restore(); chat("Default keys restored"); }
                    else {
                        var mapping=binds.get(arg);
                        if(mapping==null || a[0].equals("bind") && a.length!=3) throw new IllegalArgumentException();
                        bind(mapping,a[0].equals("unbind")?InputConstants.UNKNOWN:parse(a[2]));
                        chat(arg+" : "+mapping.getTranslatedKeyMessage().getString()+(conflict(mapping)?" (conflict)":""));
                    }
                }
                case "config" -> {
                    boolean ok=switch(arg) {
                        case "save" -> Config.save();
                        case "reload" -> Config.load();
                        case "reset" -> {
                            if(a.length!=3 || !a[2].equals("confirm")) {
                                chat("Keep lists and keybinds. Reset settings: "+prefix+"config reset confirm");
                                yield false;
                            }
                            clear(); defaults(); yield Config.save();
                        }
                        default -> throw new IllegalArgumentException();
                    };
                    if(ok) chat("Config: "+arg);
                    else if(!arg.equals("reset") || a.length==3 && a[2].equals("confirm")) chat("Config unavailable. Check latest.log");
                }
                default -> throw new IllegalArgumentException();
            }
        } catch(RuntimeException invalid) { chat("Invalid command or value. Try "+prefix+"help"); }
        return true;
    }
}
