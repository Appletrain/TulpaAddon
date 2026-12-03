package org.agmas.tulpa.shop;

import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.util.ShopEntry;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.init.ModItems;
import org.agmas.tulpa.init.ModRoles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class TulpaShopHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("TulpaAddon-Shop");

    /** 图帕商店条目 */
    public static List<ShopEntry> getTulpaEntries() {
        List<ShopEntry> entries = new ArrayList<>();
        // 「不存在的信件」——绑定者购买后用于转化图帕
        entries.add(new ShopEntry(
                ModItems.MYSTIC_LETTER.getDefaultInstance(),
                400,
                ShopEntry.Type.TOOL
        ));
        return entries;
    }

    /** 小恶魔商店条目 */
    public static List<ShopEntry> getDevilEntries() {
        List<ShopEntry> entries = new ArrayList<>();
        // 「简易长矛」——商店通用武器，可丢弃给队友
        entries.add(new ShopEntry(
                ModItems.SIMPLE_SPEAR.getDefaultInstance(),
                20,
                ShopEntry.Type.TOOL
        ));
        // 「恶魔契约」——40 金币，可丢弃；使用后二选一：200 金币 / 按当前阵营重抽身份
        entries.add(new ShopEntry(
                ModItems.DEVIL_CONTRACT.getDefaultInstance(),
                40,
                ShopEntry.Type.TOOL
        ));
        return entries;
    }

    public static void init() {
        // 图帕商店
        ShopContent.customEntries.put(ModRoles.TULPA_ID, getTulpaEntries());
        // 小恶魔商店
        ShopContent.customEntries.put(DevilRole.DEVIL_ID, getDevilEntries());
        LOGGER.info("Shop entries registered for {} and {}", ModRoles.TULPA_ID, DevilRole.DEVIL_ID);
    }
}
