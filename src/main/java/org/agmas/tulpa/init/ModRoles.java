package org.agmas.tulpa.init;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.shop.TulpaShopHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.awt.Color;
import net.minecraft.resources.ResourceLocation;

public class ModRoles {
    private static final Logger LOGGER = LoggerFactory.getLogger("TulpaAddon-Roles");

    public static final ResourceLocation TULPA_ID = TulpaAddon.id("tulpa");
    public static final int TULPA_COLOR = new Color(180, 180, 220).getRGB();

    public static final SRERole TULPA;

    static {
        TULPA = TMMRoles.registerRole(new NormalRole(
                TULPA_ID,
                TULPA_COLOR,
                false,          // isKillerTeam — false → 中立
                false,          // canUseKiller — false → 无刀
                SRERole.MoodType.REAL,
                Integer.MAX_VALUE,
                false
        ) {
            @Override
            public List<ShopEntry> getShopEntries() {
                return TulpaShopHandler.getTulpaEntries();
            }
        }.setComponentKey(TulpaComponents.TULPA_PLAYER_KEY))
                .setCanSeeCoin(true)
                .setOccupiedRoleCount(1)
                .setCanBeRandomedByOtherRoles(false)
                .setDefaultMax(1)
                .setDefaultEnableChance(100)
                .setBeSeenInstinctType(io.wifi.starrailexpress.api.InstinctType.DEFAULT, io.wifi.starrailexpress.api.InstinctType.NONE)
                // 图帕要有自己的透视：绑定者白色框。不用原版杀手直觉（会给所有人套红/橙/平民色），
                // 取色全部由 TulpaInstinctHandler 的 OBSERVER_HIGHLIGHT 链接管。
                .setInstinctType(io.wifi.starrailexpress.api.InstinctType.NONE,
                        io.wifi.starrailexpress.api.InstinctType.NONE)
                .setCanUseInstinctAndNightVision(true);
    }

    public static void init() {
        // 触发DevilRole静态块完成注册
        DevilRole.init();

        // 绑定技能：按技能键，取准星目标的玩家建立绑定
        // 绑定失败（无目标、太远、已绑定等）时 handler 返 false，框架不进冷却，可立刻重按
        RoleSkill.register(TULPA,
                RoleSkill.skill(TulpaAddon.id("bind"), "skill.tulpaaddon.bind", context -> {
                    var sp = context.player();
                    if (sp == null || sp.isSpectator()) return false;
                    return org.agmas.tulpa.events.TulpaEvents.bindSkill(sp, context.target());
                }).cooldownSeconds(3).showOnHud(true).announceToSelf(false).build());
        LOGGER.info("Registered roles: TULPA={}, DEVIL={}", TULPA_ID, DevilRole.DEVIL_ID);
    }
}
