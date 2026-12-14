package meltype.probe;

import java.util.function.BooleanSupplier;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.me.common.Repo;
import appeng.core.AEConfig;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.integration.abstraction.ItemListMod;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.MenuOpener;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;
import appeng.menu.locator.MenuLocators;
import appeng.parts.reporting.AbstractTerminalPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.oyasai.meltype.MeltypeClient;
import net.oyasai.meltype.ScreenInput;

// 専用のシングルプレイ検証ワールドでのみ使用する。
public final class TerminalProbe implements BooleanSupplier {
    private final Minecraft mc=Minecraft.getInstance();
    private final boolean emi=System.getProperty("meltype.probe").equals("ae2emi");
    private final SearchProbe keys=new SearchProbe(emi);
    private final MeltypeClient client=MeltypeClient.INSTANCE;
    private final AbstractTerminalPart[] parts=new AbstractTerminalPart[3];
    private static final String[] MENUS = {"ae2:item_terminal", "ae2:craftingterm", "ae2:patternterm",
            "ae2:wirelessterm", "ae2:wirelesscraftingterm"};
    private int unfiltered;
    private volatile Throwable failure;
    private volatile boolean ready;
    private int stage, t;
    private net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen;
    private EditBox ae, external;
    private Repo repo;
    private Class<?> manager;

    private void setup(ServerPlayer player) {
        var level=player.serverLevel();
        var pos=player.blockPosition().above(3);
        while (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above()) || !level.isEmptyBlock(pos.below()) || !level.isEmptyBlock(pos.above(2))) {
            pos=pos.east();
            if(pos.distSqr(player.blockPosition())>36) throw new AssertionError("No space");
        }
        PartHelper.setPart(level,pos,Direction.UP,player,AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        parts[0]=(AbstractTerminalPart)PartHelper.setPart(level,pos,Direction.NORTH,player,(appeng.api.parts.IPartItem<?>)AEParts.TERMINAL.stack().getItem());
        parts[1]=(AbstractTerminalPart)PartHelper.setPart(level,pos,Direction.SOUTH,player,(appeng.api.parts.IPartItem<?>)AEParts.CRAFTING_TERMINAL.stack().getItem());
        parts[2]=(AbstractTerminalPart)PartHelper.setPart(level,pos,Direction.WEST,player,
                (appeng.api.parts.IPartItem<?>)AEParts.PATTERN_ENCODING_TERMINAL.stack().getItem());
        level.setBlockAndUpdate(pos.above(),((net.minecraft.world.level.block.Block)AEBlocks.CREATIVE_ENERGY_CELL.block()).defaultBlockState());
        level.setBlockAndUpdate(pos.below(),((net.minecraft.world.level.block.Block)AEBlocks.DRIVE.block()).defaultBlockState());
        var drive=(DriveBlockEntity)level.getBlockEntity(pos.below());
        var item=AEItems.ITEM_CELL_1K.stack();
        var cell=StorageCells.getCellInventory(item,null);
        for (var material:new net.minecraft.world.item.Item[]{Items.IRON_INGOT,Items.GOLD_INGOT,Items.STONE}) {
            if(cell.insert(AEItemKey.of(material),16,Actionable.MODULATE,IActionSource.empty())!=16)
                throw new AssertionError("cell insert");
        }
        cell.persist();
        drive.getInternalInventory().setItemDirect(0,item);
        var access=pos.above(2);
        var block=(net.minecraft.world.level.block.Block)AEBlocks.WIRELESS_ACCESS_POINT.block();
        level.setBlockAndUpdate(access,block.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.UP));
        for(int i=0;i<2;i++) {
            var stack=i==0 ? AEItems.WIRELESS_TERMINAL.stack() : AEItems.WIRELESS_CRAFTING_TERMINAL.stack();
            var terminal=(WirelessTerminalItem)stack.getItem();
            terminal.injectAEPower(stack,10000,Actionable.MODULATE);
            WirelessTerminalItem.LINKABLE_HANDLER.link(stack,GlobalPos.of(level.dimension(),access));
            player.getInventory().setItem(7+i,stack);
        }
        ready=true;
    }

    private void server(int index) {
        var server=mc.getSingleplayerServer();
        var uuid=mc.player.getUUID();
        server.execute(()->{
            try {
                var player=server.getPlayerList().getPlayer(uuid);
                if(index<0) setup(player);
                else if(index>=parts.length) {
                    int slot=7+index-parts.length;
                    var item=(WirelessTerminalItem)player.getInventory().getItem(slot).getItem();
                    if(!item.openFromInventory(player,slot)) throw new AssertionError("wireless open "+index);
                }
                else {
                    var part=parts[index];
                    if(!MenuOpener.open(part.getMenuType(player),player,MenuLocators.forPart(part)))
                        throw new AssertionError("menu open");
                }
            } catch(Throwable e) {failure=e;}
        });
    }

    @Override public boolean getAsBoolean() {
        if(failure!=null) throw new AssertionError(failure);
        try {return run();} catch(Exception e) {throw new RuntimeException(e);}
    }

    private void check(boolean ok,String msg) {
        if (!ok) throw new AssertionError("stage="+stage+" tick="+t+" "+msg+
            " ae="+ae.getValue()+"/"+ae.isFocused()+" emi="+(external==null?"-":external.getValue()+"/"+external.isFocused())+
            " repo="+repo.getSearchString()+"/"+repo.size()+" candidates="+client.getSession().getCandidates());
    }

    private void click(EditBox target) throws Exception {
        double x=target.getX()+6, y=target.getY()+5;
        boolean taken=emi && (boolean)manager.getMethod("mouseClicked",double.class,double.class,int.class).invoke(null,x,y,0);
        if (!taken) {screen.mouseClicked(x,y,0); screen.mouseReleased(x,y,0);}
        var input=ScreenInput.Companion.of(screen);
        check(input!=null && input.getOwner()==target,"focus");
        check(target.isFocused() && (external==null || ae.isFocused()!=external.isFocused()),"exclusive");
    }

    private boolean run() throws Exception {
        if(stage==0) {
            if(emi) {
                manager=Class.forName("dev.emi.emi.screen.EmiScreenManager");
                if((boolean)manager.getMethod("isDisabled").invoke(null) || keys.results().isEmpty()) return false;
                external=(EditBox)manager.getField("search").get(null);
            }
            System.out.println("PROBE runtime="+client.zenzaiStatus()+" list="+ItemListMod.getShortName()+
                " sync="+AEConfig.instance().isSyncWithExternalSearch());
            server(-1); stage++; return false;
        }
        if(!ready) return false;
        if(++t==50) server(stage-1);
        if(t<=50) return false;
        if(!(mc.screen instanceof MEStorageScreen<?> opened)) {t=51;return false;}
        if(t==52) {
            screen=opened;
            var field=MEStorageScreen.class.getDeclaredField("searchField");
            field.setAccessible(true);
            ae=(EditBox)field.get(screen);
            repo=(Repo)((appeng.menu.me.common.MEStorageMenu)screen.getMenu()).getClientRepo();
            ae.setValue("");
            if(emi) external.setValue("stone");
            var menu=ForgeRegistries.MENU_TYPES.getKey(screen.getMenu().getType()).toString();
            System.out.println("PROBE screen="+screen.getClass().getName()+" menu="+menu);
            check(MENUS[stage-1].equals(menu),"unexpected menu");
        }
        switch(t) {
            case 73 -> {
                check(repo.hasPower() && repo.size()==3,"grid");
                click(ae);
                ae.setValue("古インゴット"); ae.setCursorPosition(1); ae.setHighlightPos(0);
                check(ScreenInput.Companion.of(screen).before().isEmpty(),"selection context");
                keys.type("tetsu ");
                check(client.getSession().getHasCandidates() && ae.getValue().equals("古インゴット"),"space");
            }
            case 90 -> {
                check(repo.size()==0,"before");
                System.out.println("PROBE "+stage+" iron candidates="+client.getSession().getCandidates()+" "+client.zenzaiStatus());
                if(stage%2==1) keys.type("1"); else keys.key(257);
            }
            case 101 -> {
                check(ae.getValue().equals("鉄インゴット") && ae.getCursorPosition()==1 && ae.isFocused(),"commit");
                check(repo.size()==1 && repo.get(0).getWhat().equals(AEItemKey.of(Items.IRON_INGOT)),"filter");
                check(!emi || external.getValue().equals("stone"),"EMI changed");
                System.out.println("PROBE "+stage+" 3 -> 0 -> 1 minecraft:iron_ingot text="+ae.getValue()+" EMI="+(emi?external.getValue():"absent"));
                ae.setValue(""); keys.type("kyou ");
                if(emi) click(external); else keys.key(256);
            }
            case 113 -> {
                check(!client.getSession().isComposing() && !client.getSession().getHasCandidates(),"stale");
                if(emi) {
                    external.setValue("");
                    keys.type("tetsu ");
                }
            }
            case 130 -> {
                if(emi) {
                    unfiltered=keys.results().size();
                    keys.key(257);
                }
            }
            case 142 -> {
                if(emi) {
                    check(external.getValue().equals("鉄") && ae.getValue().isEmpty() && repo.size()==3,"AE changed");
                    var stack=Class.forName("dev.emi.emi.api.stack.EmiStack");
                    boolean iron=false;
                    for(Object entry:keys.results()) if(stack.isInstance(entry) &&
                        stack.getMethod("getId").invoke(entry).toString().equals("minecraft:iron_ingot")) iron=true;
                    check(iron && keys.results().size()<unfiltered,"EMI filter");
                    System.out.println("PROBE "+stage+" EMI=鉄 before="+unfiltered+" hits="+keys.results().size()+" minecraft:iron_ingot AE2=empty rows="+repo.size());
                    keys.type("kyou ");
                    click(ae);
                }
            }
            case 153 -> {
                check(!client.getSession().isComposing() && !client.getSession().getHasCandidates(),"return stale");
                ae.setValue("インゴット"); ae.setCursorPosition(0); ae.setHighlightPos(0);
                keys.type("tetsu ");
            }
            case 170 -> keys.key(257);
            case 179 -> {
                check(ae.getValue().equals("鉄インゴット") && repo.size()==1 && (!emi || external.getValue().equals("鉄")),"return commit");
                System.out.println("PROBE "+stage+" back to AE2=鉄インゴット other unchanged, stale cleared OK");
                mc.player.closeContainer();
                if(stage==MENUS.length) return true;
                stage++; t=0;
            }
        }
        return false;
    }
}
