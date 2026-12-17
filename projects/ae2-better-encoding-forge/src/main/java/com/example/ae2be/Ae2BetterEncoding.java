package com.example.ae2be;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod(Ae2BetterEncoding.ID)
public final class Ae2BetterEncoding {
    public static final String ID = "ae2_be";

    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public Ae2BetterEncoding() {
        CHANNEL.messageBuilder(SetSecondaryRequests.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((packet, buf) -> {
                    buf.writeVarInt(packet.menuId());
                    buf.writeBoolean(packet.enabled());
                })
                .decoder(buf -> new SetSecondaryRequests(buf.readVarInt(), buf.readBoolean()))
                .consumerMainThread((packet, context) -> {
                    var player = context.get().getSender();
                    if (player != null && player.containerMenu.containerId == packet.menuId()
                            && player.containerMenu instanceof EncodingMenu menu) {
                        menu.ae2be$setEnabled(packet.enabled());
                    }
                })
                .add();
    }

    public static void setSecondaryRequests(int menuId, boolean enabled) {
        CHANNEL.sendToServer(new SetSecondaryRequests(menuId, enabled));
    }

    private record SetSecondaryRequests(int menuId, boolean enabled) {}
}
