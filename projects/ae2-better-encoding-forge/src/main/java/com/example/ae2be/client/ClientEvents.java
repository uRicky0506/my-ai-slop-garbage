package com.example.ae2be.client;

import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import com.example.ae2be.Ae2BetterEncoding;
import com.example.ae2be.EncodingMenu;
import com.example.ae2be.SecondaryRequests;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Ae2BetterEncoding.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static boolean enabled;

    private ClientEvents() {}

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen
                && screen.getMenu() instanceof AEBaseMenu menu && menu instanceof EncodingMenu encoding) {
            applySetting(menu, encoding);
            var button = new SecondaryButton(menu, encoding);
            button.updatePosition(screen);
            event.addListener(button);
        }
    }

    private static void applySetting(AEBaseMenu menu, EncodingMenu encoding) {
        encoding.ae2be$setEnabled(enabled);
        Ae2BetterEncoding.setSecondaryRequests(menu.containerId, enabled);
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen
                && screen.getMenu() instanceof EncodingMenu) {
            for (var listener : screen.children()) {
                if (listener instanceof SecondaryButton button) {
                    button.updatePosition(screen);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (SecondaryRequests.isEnabled(event.getItemStack().getTag())) {
            event.getToolTip().add(Component.translatable("tooltip.ae2_be.secondary_requests")
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    private static final class SecondaryButton extends AbstractButton {
        private static final int SIZE = 8;
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
                Ae2BetterEncoding.ID, "textures/gui/second_process.png");

        private final AEBaseMenu menu;
        private final EncodingMenu encoding;

        private SecondaryButton(AEBaseMenu menu, EncodingMenu encoding) {
            super(0, 0, SIZE, SIZE, Component.empty());
            this.menu = menu;
            this.encoding = encoding;
            updateLabel();
        }

        private void updatePosition(AbstractContainerScreen<?> screen) {
            visible = false;
            if (!encoding.ae2be$isProcessing()) {
                return;
            }

            for (var slot : menu.getSlots(SlotSemantics.BLANK_PATTERN)) {
                if (slot.isActive() && slot.x > -1000 && slot.y > -1000) {
                    setX(screen.getGuiLeft() + slot.x - (encoding.ae2be$isWcwt() ? 61 : 68));
                    setY(screen.getGuiTop() + slot.y + 16);
                    visible = true;
                    break;
                }
            }
        }

        @Override
        public void onPress() {
            enabled = !encoding.ae2be$isEnabled();
            applySetting(menu, encoding);
            updateLabel();
        }

        private void updateLabel() {
            var title = Component.translatable(encoding.ae2be$isEnabled()
                    ? "gui.ae2_be.secondary_requests.on" : "gui.ae2_be.secondary_requests.off");
            setMessage(title);
            setTooltip(Tooltip.create(title.copy().append("\n")
                    .append(Component.translatable("gui.ae2_be.secondary_requests.desc"))));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int u = encoding.ae2be$isEnabled() ? 0 : SIZE;
            graphics.blit(TEXTURE, getX(), getY(), (float) u, 0, SIZE, SIZE, 2 * SIZE, SIZE);
            if (isHoveredOrFocused()) {
                graphics.fill(getX(), getY(), getX() + SIZE, getY() + SIZE, 0x40FFFFFF);
            }
        }
    }
}
