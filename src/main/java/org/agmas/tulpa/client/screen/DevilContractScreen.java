package org.agmas.tulpa.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.agmas.tulpa.network.DevilContractChoiceC2SPacket;

/**
 * 恶魔契约界面：三选一
 * ① 获得 200 金币
 * ② 当前阵营重新随机身份
 * ③ 重置技能冷却
 * 三个选项都会获得 jeb 修饰词。
 */
public class DevilContractScreen extends Screen {
    private static final int BTN_W = 200;
    private static final int BTN_H = 40;
    private static final int GAP = 12;

    public DevilContractScreen() {
        super(Component.translatable("screen.tulpaaddon.contract.title")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
    }

    @Override
    protected void init() {
        super.init();

        int totalH = BTN_H * 3 + GAP * 2;
        int startY = (height - totalH) / 2 + 10;
        int x = (width - BTN_W) / 2;

        addRenderableWidget(Button.builder(
                Component.translatable("screen.tulpaaddon.contract.money"),
                b -> {
                    ClientPlayNetworking.send(new DevilContractChoiceC2SPacket(0));
                    onClose();
                }).bounds(x, startY, BTN_W, BTN_H).build());

        addRenderableWidget(Button.builder(
                Component.translatable("screen.tulpaaddon.contract.reroll"),
                b -> {
                    ClientPlayNetworking.send(new DevilContractChoiceC2SPacket(1));
                    onClose();
                }).bounds(x, startY + BTN_H + GAP, BTN_W, BTN_H).build());

        addRenderableWidget(Button.builder(
                Component.translatable("screen.tulpaaddon.contract.reset"),
                b -> {
                    ClientPlayNetworking.send(new DevilContractChoiceC2SPacket(2));
                    onClose();
                }).bounds(x, startY + (BTN_H + GAP) * 2, BTN_W, BTN_H).build());
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(font, title, width / 2, 42, 0xFFFFFF);
        guiGraphics.drawCenteredString(font,
                Component.translatable("screen.tulpaaddon.contract.hint"),
                width / 2, 60, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
