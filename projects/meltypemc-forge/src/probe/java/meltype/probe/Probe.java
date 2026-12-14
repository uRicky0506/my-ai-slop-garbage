package meltype.probe;

import java.util.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.oyasai.meltype.*;
import net.oyasai.meltype.config.MeltypeConfig;

@Mod("meltypeprobe")
public class Probe {
    private final String mode = System.getProperty("meltype.probe", "");
    private int step, ticks;
    private SearchProbe searches;
    private java.util.function.BooleanSupplier terminal;
    private Screen target;
    private final MeltypeClient client = MeltypeClient.INSTANCE;

    public Probe() {
        if (!mode.isEmpty()) MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || step < 0) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.getOverlay() != null) return;
            if (++ticks > 1200) throw new AssertionError("timeout " + mc.screen);
            if (step == 0) {
                if (!(mc.screen instanceof TitleScreen)) return;
                if (Boolean.getBoolean("meltype.single")) {
                    String world=mode.startsWith("ae2") ? "TerminalTest" : "SearchTest";
                    if (java.nio.file.Files.exists(java.nio.file.Path.of("saves",world,"level.dat"))) {
                        mc.createWorldOpenFlows().loadLevel(mc.screen,world);
                    } else {
                        mc.createWorldOpenFlows().createFreshLevel(world,net.minecraft.server.MinecraftServer.DEMO_SETTINGS,
                            net.minecraft.world.level.levelgen.WorldOptions.DEMO_OPTIONS,
                            net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions);
                    }
                    step++; ticks=0; return;
                }
                var addr = "127.0.0.1:25973";
                ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(addr), new ServerData("test",addr,false),false);
                step++; ticks=0; return;
            }
            if (mc.player == null || mc.level == null) return;
            if (mode.startsWith("ae2")) {
                if (terminal == null) {
                    if (mc.screen != null) return;
                    terminal=(java.util.function.BooleanSupplier)Class.forName("meltype.probe.TerminalProbe").getConstructor().newInstance();
                }
                if (terminal.getAsBoolean()) {
                    System.out.println("PROBE PASS "+mode);
                    step=-1;
                    mc.stop();
                }
                return;
            }
            var session = client.getSession();
            boolean missing = mode.equals("missing");
            if (step == 1) {
                if (mc.screen != null) return;
                System.out.println("PROBE connected " + client.zenzaiStatus());
                if (mode.equals("restart")) {
                    check(!MeltypeConfig.INSTANCE.getUseGoogleCgi() && MeltypeConfig.INSTANCE.getZenzai().getEnabled(), "config");
                    check(session.getLearningStore().getLearnedCandidates("はし").contains("橋"), "learning");
                    System.out.println("PROBE restart config + learning OK");
                }
                target = new ChatScreen("");
                mc.setScreen(target);
                key(301);
                check(mc.screen instanceof net.oyasai.meltype.gui.MeltypeConfigScreen,"F12");
                step++; ticks=0; return;
            }
            if (step == 2 && ticks == 6) {
                if (MeltypeConfig.INSTANCE.getUseGoogleCgi()) press(mc.screen,"Google");
                press(mc.screen,"Zenzai");
                if (!MeltypeConfig.INSTANCE.getZenzai().getEnabled()) press(mc.screen,"Zenzai");
            }
            if (step == 2) {
                if (ticks < 18 || !client.zenzaiStatus().contains(missing ? "モデルなし" : "CPU 2T")) return;
                mc.screen.onClose();
                mc.screen.onClose();
                System.out.println("PROBE settings " + client.zenzaiStatus());
                step++; ticks=0; return;
            }
            if (step==7 && searches!=null) {
                if (searches.tick()) {
                    System.out.println("PROBE PASS search "+mode);
                    step=-1; mc.stop();
                }
                return;
            }
            if (ticks == 1) {
                var player=mc.player;
                target=switch(step) {
                    case 4 -> new AnvilScreen(new AnvilMenu(1,player.getInventory()),player.getInventory(),Component.literal("probe"));
                    case 5 -> {
                        var sign=new SignBlockEntity(player.blockPosition(),Blocks.OAK_SIGN.defaultBlockState());
                        sign.setLevel(mc.level);
                        yield new SignEditScreen(sign,true,false);
                    }
                    case 6 -> new BookEditScreen(player,new ItemStack(Items.WRITABLE_BOOK),InteractionHand.MAIN_HAND);
                    default -> new ChatScreen("");
                };
                mc.setScreen(target);
                if(step==4) {
                    var box=(EditBox)target.children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow();
                    box.setEditable(true); box.setValue(""); target.setFocused(box);
                }
                check(!session.isComposing(),"stale");
            }
            boolean local = missing || step==7;
            if (ticks == 3) {
                if (step==3) {
                    check(!character('/'),"slash");
                    key(96); check(!character('x'),"direct"); key(96);
                    type("kyou");
                    int i=295;
                    for(String form:List.of("きょう","キョウ","ｷｮｳ","ｋｙｏｕ","kyou")) {
                        key(i++); check(form.equals(session.getCandidates().get(0)),form);
                    }
                    session.reset();
                    System.out.println("PROBE slash direct F6-F10 OK");
                }
                for(char c:"川に架かる後".toCharArray()) target.charTyped(c,0);
                target.keyPressed(263,0,0);
                check(input().before().equals("川に架かる"), "context "+input().before());
                type(local ? "tetsu" : "hashi"); key(32);
            }
            if (ticks < 18) return;
            String candidates=session.getCandidates().toString();
            key(step==3 ? 49 : 257);
            String actual=input().getValue();
            System.out.println("PROBE "+target.getClass().getSimpleName()+" "+candidates+" "+actual+" "+client.zenzaiStatus());
            check(actual.equals("川に架かる"+(local ? "鉄" : "橋")+"後"), "commit");
            type("kou"); key(32); mc.setScreen(null); check(!session.isComposing(),"close");
            if (step==6 && (mode.equals("emi") || missing)) {
                searches=new SearchProbe(!missing);
            } else if (step==6 && !missing) {
                ProcessHandle.current().children().filter(p -> p.info().command().orElse("").endsWith("llama-server.exe"))
                    .findFirst().orElseThrow().destroy();
            } else if (step>=6) {
                if (!missing) check(client.zenzaiStatus().contains("サーバー停止"),"server exit");
                System.out.println("PROBE PASS "+mode); step=-1; mc.stop(); return;
            }
            step++; ticks=0;
        } catch(Throwable t) {
            System.out.println("PROBE FAIL "+step+" "+ticks+" "+client.zenzaiStatus()+" "+t);
            t.printStackTrace(); step=-1; mc.stop();
        }
    }

    private ScreenInput input() {return Objects.requireNonNull(ScreenInput.Companion.of(target));}
    private void check(boolean ok,String msg) {if(!ok)throw new AssertionError(msg);}
    private boolean character(char c) {return MinecraftForge.EVENT_BUS.post(new ScreenEvent.CharacterTyped.Pre(target,c,0));}
    private void type(String s) {for(char c:s.toCharArray()) check(character(c),"char "+c);}
    private void key(int k) {check(MinecraftForge.EVENT_BUS.post(new ScreenEvent.KeyPressed.Pre(target,k,0,0)),"key "+k);}
    private void press(Screen s,String label) {
        s.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
            .filter(b -> b.getMessage().getString().startsWith(label)).findFirst().orElseThrow().onPress();
    }
}
