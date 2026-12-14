package meltype.probe;

import java.util.List;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.oyasai.meltype.MeltypeClient;
import net.oyasai.meltype.ScreenInput;

final class SearchProbe {
    private final Minecraft mc = Minecraft.getInstance();
    private final MeltypeClient client = MeltypeClient.INSTANCE;
    private EditBox box;
    private int t;
    private int before;
    private final boolean emi;
    SearchProbe(boolean emi) { this.emi=emi; }
    void key(int code) {
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),code,0,1,0);
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),code,0,0,0);
    }
    void type(String text) throws Exception {
        var method=ObfuscationReflectionHelper.findMethod(KeyboardHandler.class,"m_90889_",long.class,int.class,int.class);
        for(char c:text.toCharArray()) {
            if (c<128) key(Character.toUpperCase(c));
            method.invoke(mc.keyboardHandler,mc.getWindow().getWindow(),(int)c,0);
        }
    }
    private void check(boolean ok,String reason) {
        if(!ok) throw new AssertionError(reason+" text="+box.getValue()+" focused="+box.isFocused()+" candidates="+client.getSession().getCandidates());
    }
    List<?> results() throws Exception {
        return (List<?>)Class.forName("dev.emi.emi.search.EmiSearch").getField("stacks").get(null);
    }
    private static class Fields extends Screen {
        EditBox first, second;
        Fields() {super(Component.literal("test"));}
        protected void init() {
            first=addRenderableWidget(new EditBox(font,8,20,160,18,Component.literal("Search")));
            second=addRenderableWidget(new EditBox(font,8,50,160,18,Component.literal("検索")));
            setInitialFocus(first);
        }
    }
    private static final class Catalog extends Screen {
        private EditBox query, notes;
        private int changes;
        private List<String> hits;
        Catalog() { super(Component.literal("Catalog")); }
        protected void init() {
            query=addRenderableWidget(new EditBox(font,8,20,160,18,Component.literal("Filter")));
            notes=addRenderableWidget(new EditBox(font,8,50,160,18,Component.literal("Notes")));
            query.setResponder(text -> {
                changes++;
                hits=List.of("鉄インゴット","金インゴット","石").stream().filter(v -> v.contains(text)).toList();
            });
            setInitialFocus(query);
        }
    }

    private boolean catalog(int tick) throws Exception {
        var view=(Catalog)mc.screen;
        box=view.query;
        switch(tick) {
            case 31 -> {
                if(!java.nio.file.Files.exists(java.nio.file.Path.of("config/meltype/search-fields.txt"))) {
                    check(ScreenInput.Companion.of(view)==null,"unregistered");
                    type("tetsu");
                    check(box.getValue().equals("tetsu") && !client.getSession().isComposing(),"plain");
                    System.out.println("PROBE unregistered plain tetsu OK");
                    return true;
                }
                box.visible=false;
                check(ScreenInput.Companion.of(view)==null,"hidden");
                box.visible=true; box.setEditable(false);
                check(ScreenInput.Companion.of(view)==null,"readonly");
                box.setEditable(true);
                box.setValue("古インゴット"); box.setCursorPosition(1); box.setHighlightPos(0);
                check(ScreenInput.Companion.of(view).before().isEmpty(),"context");
                view.changes=0;
                type("tetsu ");
                check(view.hits.isEmpty() && client.getSession().getHasCandidates(),"before");
            }
            case 47 -> {
                type("1");
                check(box.getValue().equals("鉄インゴット") && view.changes==1 && box.getCursorPosition()==1
                        && view.hits.equals(List.of("鉄インゴット")),"digit + filter");
                System.out.println("PROBE configured 0 -> 1 "+view.hits+" notifications="+view.changes);
                type("kyou "); key(256);
                check(mc.screen==view && view.changes==1 && !client.getSession().isComposing(),"escape");
                type("hashi "); view.setFocused(view.notes);
            }
            case 60 -> {
                check(ScreenInput.Companion.of(view)==null && !client.getSession().getHasCandidates(),"blur");
                type("abc");
                check(view.notes.getValue().equals("abc") && view.changes==1,"notes");
                view.setFocused(box);
                box.setValue("前古後"); box.setCursorPosition(2); box.setHighlightPos(1);
                check(ScreenInput.Companion.of(view).before().equals("前"),"left");
                view.changes=0;
                type("tetsu ");
            }
            case 76 -> {
                key(257);
                check(box.getValue().equals("前鉄後") && view.changes==1 && view.notes.getValue().equals("abc"),"enter");
                type("kyou "); mc.setScreen(null);
                check(!client.getSession().isComposing(),"close");
                System.out.println("PROBE configured focus notes context Enter Esc close OK");
                return true;
            }
        }
        return false;
    }

    boolean tick() throws Exception {
        var session = client.getSession();
        // EMI は各文字で新たな検索スレッドを作る。実際の打鍵に近い間隔で送る。
        String syntax="@minecraft #iron | /test/ -foo";
        ++t;
        if (!emi && t>27) return catalog(t);
        if (t>=87 && t<87+syntax.length()*2 && t%2==1) {
            int i=(t-87)/2;
            type(syntax.substring(i,i+1));
        }
        switch (t) {
            case 1 -> mc.setScreen(new Fields());
            case 4 -> {
                var screen=(Fields)mc.screen;
                box=screen.first;
                type("hashi ");
                check(session.isComposing(),"standard compose");
                screen.setFocused(screen.second);
            }
            case 13 -> {
                var screen=(Fields)mc.screen;
                check(!session.isComposing() && !session.getHasCandidates(),"late result");
                box=screen.second;
                box.setValue("前古後"); box.setCursorPosition(2); box.setHighlightPos(1);
                check(ScreenInput.Companion.of(screen).before().equals("前"),"selected context");
                type("tetsu ");
            }
            case 27 -> {
                key(257);
                check(box.getValue().equals("前鉄後"),"standard selection");
                System.out.println("PROBE standard focus + selection OK "+box.getValue());
                mc.setScreen(null);
                if (!emi) { mc.setScreen(new Catalog()); break; }
                mc.setScreen(new InventoryScreen(mc.player));
            }
            case 40 -> {
                var manager=Class.forName("dev.emi.emi.screen.EmiScreenManager");
                if ((boolean)manager.getMethod("isDisabled").invoke(null) || results().isEmpty()) {t--;break;}
                box=(EditBox)manager.getField("search").get(null);
                before=results().size();
                box.mouseClicked(box.getX()+6,box.getY()+6,0);
                check(box.canConsumeInput(),"EMI focus");
                box.setValue("古インゴット"); box.setCursorPosition(0); box.setHighlightPos(1);
                type("tetsu ");
                check(box.getValue().equals("古インゴット") && session.getHasCandidates(),"space");
            }
            case 55 -> {
                System.out.println("PROBE EMI before="+before+" selectedResults="+results().size()+" candidates="+session.getCandidates());
                check(results().isEmpty(),"initial query");
                type("1");
                check(box.getValue().equals("鉄インゴット") && box.getCursorPosition()==1 && box.isFocused(),"digit");
            }
            case 72 -> {
                var list=results();
                var stack=Class.forName("dev.emi.emi.api.stack.EmiStack");
                boolean iron=false;
                for(Object item:list) if(stack.isInstance(item) && stack.getMethod("getId").invoke(item).toString().equals("minecraft:iron_ingot")) iron=true;
                System.out.println("PROBE EMI query="+box.getValue()+" results="+list.size()+" iron_ingot="+iron);
                check(iron && list.size()<before,"search results");
                box.setValue("川に架かる後"); box.setCursorPosition(5); box.setHighlightPos(5);
                type("hashi ");
            }
            case 85 -> {
                key(257);
                check(box.getValue().equals("川に架かる橋後") && box.isFocused(),"enter");
                type("kou "); key(256);
                check(!session.isComposing() && box.isFocused() && box.getValue().equals("川に架かる橋後"),"esc");
                System.out.println("PROBE EMI Enter + Esc OK "+box.getValue());
                box.setValue(""); key(96);
            }
            case 155 -> {
                check(box.getValue().equals("@minecraft #iron | /test/ -foo"),"direct syntax");
                key(257); check(!box.isFocused(),"direct enter");
                // EMI は履歴の 0 番を現在の検索語として扱い、上キーで 1 番に移動する。
                box.setFocused(true); box.setValue("stone"); key(257);
                box.setFocused(true); key(265);
                check(box.getValue().equals("@minecraft #iron | /test/ -foo"),"history");
                if (Boolean.getBoolean("meltype.clearF8")) {
                    key(297);
                    check(box.getValue().isEmpty(),"EMI shortcut");
                    System.out.println("PROBE direct EMI clear shortcut F8 OK");
                }
                key(96); type("kyou "); box.setFocused(false);
            }
            case 169 -> {
                check(!session.isComposing() && !session.getHasCandidates(),"EMI blur");
                System.out.println("PROBE EMI direct syntax, history, focus loss OK");
                mc.setScreen(null); return true;
            }
        }
        return false;
    }
}
