package org.agmas.tulpa.client.screen;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.client.util.PinYinUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.agmas.noellesroles.utils.RoleUtils;
import org.agmas.tulpa.logic.TulpaTransformBlacklist;
import org.agmas.tulpa.network.TulpaRoleSelectC2SPacket;

import java.util.ArrayList;
import java.util.List;

public class TulpaRoleSelectScreen extends Screen {
    private static final int COLUMNS = 4;
    private static final int ROWS = 3;
    private static final int PER_PAGE = COLUMNS * ROWS;
    private static final int CARD_W = 120;
    private static final int CARD_H = 45;
    private static final int GAP = 10;

    private final List<SRERole> allRoles = new ArrayList<>();
    private List<SRERole> filteredRoles = new ArrayList<>();
    private EditBox searchWidget;
    private String searchContent = null;
    private int page = 0;
    private int totalPages;

    public TulpaRoleSelectScreen() {
        super(Component.translatable("screen.tulpaaddon.role_select.title")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

        for (ResourceLocation id : TMMRoles.ROLES.keySet()) {
            if (TulpaTransformBlacklist.isBlocked(id.getPath())) continue;
            SRERole role = TMMRoles.ROLES.get(id);
            if (role == null) continue;
            if (TulpaTransformBlacklist.isOtherMode(role)) continue;
            if (TulpaTransformBlacklist.isRestricted(role)) continue;
            allRoles.add(role);
        }
        applyFilter();
    }

    private void applyFilter() {
        filteredRoles = new ArrayList<>();
        for (SRERole role : allRoles) {
            if (searchContent == null) {
                filteredRoles.add(role);
                continue;
            }
            String roleName = RoleUtils.getRoleName(role).getString();
            String lower = searchContent.toLowerCase();
            if (roleName.toLowerCase().contains(lower)
                    || role.identifier().toString().contains(lower)
                    || PinYinUtils.contains(searchContent, roleName)) {
                filteredRoles.add(role);
            }
        }
        page = 0;
        totalPages = Math.max(1, (int) Math.ceil(filteredRoles.size() / (double) PER_PAGE));
    }

    private void onRoleSearch(String text) {
        searchContent = text.isEmpty() ? null : text;
        applyFilter();
        rebuildPage();
    }

    @Override
    protected void init() {
        super.init();
        rebuildPage();
    }

    private void rebuildPage() {
        clearWidgets();

        // 搜索框
        int searchW = Math.min(300, width - 40);
        int searchX = (width - searchW) / 2;
        int searchY = 60;
        if (searchWidget == null) {
            searchWidget = new EditBox(font, searchX, searchY, searchW, 20, Component.nullToEmpty(""));
            searchWidget.setHint(Component.translatable("screen.tulpaaddon.role_select.search_hint")
                    .withStyle(ChatFormatting.GRAY));
            searchWidget.setEditable(true);
            searchWidget.setResponder(this::onRoleSearch);
        } else {
            searchWidget.setPosition(searchX, searchY);
            searchWidget.setWidth(searchW);
        }
        if (filteredRoles.isEmpty() && searchContent != null) {
            searchWidget.setTextColor(0xFFAA0000);
        } else {
            searchWidget.setTextColor(0xFFFFFFFF);
        }
        addRenderableWidget(searchWidget);

        int totalW = COLUMNS * CARD_W + (COLUMNS - 1) * GAP;
        int totalH = ROWS * CARD_H + (ROWS - 1) * GAP;
        int startX = (width - totalW) / 2;
        int startY = (height - totalH) / 2 - 10;

        if (filteredRoles.isEmpty()) {
            // 无匹配结果显示居中提示，直接返回（不需要翻页按钮）
            return;
        }

        int from = page * PER_PAGE;
        int to = Math.min(from + PER_PAGE, filteredRoles.size());

        for (int i = from; i < to; i++) {
            SRERole role = filteredRoles.get(i);
            int idx = i - from;
            int row = idx / COLUMNS;
            int col = idx % COLUMNS;
            int x = startX + col * (CARD_W + GAP);
            int y = startY + row * (CARD_H + GAP);

            Component roleName = RoleUtils.getRoleName(role);
            Button btn = Button.builder(roleName, b -> {
                ClientPlayNetworking.send(new TulpaRoleSelectC2SPacket(role.identifier()));
                onClose();
            }).bounds(x, y, CARD_W, CARD_H).build();
            addRenderableWidget(btn);
        }

        // 翻页按钮
        int pageBtnY = startY + totalH + 10;
        int pageBtnW = 60;
        Button prevBtn = Button.builder(
                Component.translatable("screen.tulpaaddon.role_select.prev_page"),
                b -> {
                    if (page > 0) {
                        page--;
                        rebuildPage();
                    }
                }).bounds(width / 2 - pageBtnW - 15, pageBtnY, pageBtnW, 20).build();
        prevBtn.active = page > 0;
        addRenderableWidget(prevBtn);

        Button nextBtn = Button.builder(
                Component.translatable("screen.tulpaaddon.role_select.next_page"),
                b -> {
                    if (page < totalPages - 1) {
                        page++;
                        rebuildPage();
                    }
                }).bounds(width / 2 + 15, pageBtnY, pageBtnW, 20).build();
        nextBtn.active = page < totalPages - 1;
        addRenderableWidget(nextBtn);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fillGradient(0, 0, width, height, 0xCC1A1A2E, 0xCC16213E);
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        guiGraphics.drawCenteredString(font, this.title, width / 2, 30, 0xFFFFFFFF);

        if (filteredRoles.isEmpty()) {
            Component noResult = Component.translatable("screen.tulpaaddon.role_select.no_result")
                    .withStyle(ChatFormatting.RED);
            guiGraphics.drawCenteredString(font, noResult, width / 2, height / 2 - 10, 0xFFFFFF);
            return;
        }

        guiGraphics.drawCenteredString(font,
                Component.translatable("screen.tulpaaddon.role_select.page_info", page + 1, totalPages)
                        .withStyle(ChatFormatting.YELLOW),
                width / 2, 42, 0xFFFFFF);

        // 按钮下方显示概率
        int totalW = COLUMNS * CARD_W + (COLUMNS - 1) * GAP;
        int startX = (width - totalW) / 2;
        int startY = (height - (ROWS * CARD_H + (ROWS - 1) * GAP)) / 2 - 10;
        int from = page * PER_PAGE;
        int to = Math.min(from + PER_PAGE, filteredRoles.size());
        for (int i = from; i < to; i++) {
            SRERole role = filteredRoles.get(i);
            int idx = i - from;
            int row = idx / COLUMNS;
            int col = idx % COLUMNS;
            int x = startX + col * (CARD_W + GAP);
            int y = startY + row * (CARD_H + GAP);

            Component chanceText = Component.translatable("screen.tulpaaddon.role_select.chance", role.defaultEnableChance)
                    .withStyle(ChatFormatting.GOLD);
            guiGraphics.drawCenteredString(font, chanceText, x + CARD_W / 2, y + CARD_H - 10, 0xFFFFFF);
        }

        Component hint = Component.translatable("screen.tulpaaddon.role_select.hint")
                .withStyle(ChatFormatting.GRAY);
        guiGraphics.drawCenteredString(font, hint, width / 2, height - 40, 0x888888);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}