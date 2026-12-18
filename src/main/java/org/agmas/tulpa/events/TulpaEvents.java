package org.agmas.tulpa.events;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.OnShieldBroken;
import io.wifi.starrailexpress.event.ShouldDropOnDeath;
import io.wifi.starrailexpress.event.ShouldGiveKillerBalance;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.cca.TulpaPlayerComponent;
import org.agmas.tulpa.init.ModItems;
import org.agmas.tulpa.init.ModModifiers;
import org.agmas.tulpa.init.ModRoles;
import org.agmas.tulpa.logic.TulpaTransformHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

public class TulpaEvents {
    private static final Logger LOGGER = LoggerFactory.getLogger("TulpaAddon-Events");

    /** 待在本 tick 结束时清冷却的目标 */
    private static final java.util.concurrent.ConcurrentLinkedQueue<PendingCooldownClear> PENDING_COOLDOWN_CLEARS =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    private record PendingCooldownClear(ServerPlayer player, net.minecraft.world.item.Item item) {}

    /** 清空该玩家全部攻击类武器冷却（含手持物） */
    public static void clearWeaponCooldowns(ServerPlayer player, net.minecraft.world.item.Item heldItem) {
        var cooldowns = player.getCooldowns();
        if (heldItem != null && heldItem != net.minecraft.world.item.Items.AIR) {
            cooldowns.addCooldown(heldItem, 0);
        }
        cooldowns.addCooldown(net.minecraft.world.item.Items.TRIDENT, 0);
        cooldowns.addCooldown(io.wifi.starrailexpress.index.TMMItems.KNIFE, 0);
        cooldowns.addCooldown(io.wifi.starrailexpress.index.TMMItems.REVOLVER, 0);
        cooldowns.addCooldown(io.wifi.starrailexpress.index.TMMItems.STANDARD_REVOLVER, 0);
        cooldowns.addCooldown(io.wifi.starrailexpress.index.TMMItems.DERRINGER, 0);
        cooldowns.addCooldown(io.wifi.starrailexpress.index.TMMItems.NUNCHUCK, 0);
        cooldowns.addCooldown(io.wifi.starrailexpress.index.TMMItems.SNIPER_RIFLE, 0);
        cooldowns.addCooldown(io.wifi.starrailexpress.index.TMMItems.GRENADE, 0);
        cooldowns.addCooldown(io.wifi.starrailexpress.index.TMMItems.CROWBAR, 0);
        LOGGER.info("[剥壳] {} 冷却已刷新", player.getName().getString());
    }

    private static void warn(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
    }

    /**
     * 绑定逻辑唯一入口：右键与技能键共用
     *
     * 绑定成功返 true（技能会进冷却），任一步失败返 false（技能不进冷却，可立刻重按）。
     */
    public static boolean tryBindPlayer(ServerPlayer serverPlayer, Player targetPlayer) {
        if (serverPlayer == null || targetPlayer == null) return false;
        if (!PlayerParticipation.isActive(serverPlayer)) return false;

        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(serverPlayer.serverLevel());
        if (gameWorld == null || !gameWorld.isRunning()) return false;
        if (!gameWorld.isRole(serverPlayer, ModRoles.TULPA)) return false;

        TulpaPlayerComponent tulpaComp = TulpaComponents.getTulpaComponent(serverPlayer);
        if (tulpaComp == null) return false;

        if (tulpaComp.isTransformed()) {
            warn(serverPlayer, "message.tulpaaddon.tulpa.already_transformed");
            return false;
        }

        // 已绑定：绑定者死亡（或已离线）时允许重新绑定，活着的绑定者则拒绝。
        // 判据与 TulpaRoleSelectC2SPacket 一致：旁观态即已死。
        if (tulpaComp.isBound()) {
            UUID boundId = tulpaComp.getBoundPlayerUuid();
            ServerPlayer bound = boundId == null ? null : serverPlayer.server.getPlayerList().getPlayer(boundId);
            boolean boundDead = bound == null || GameUtils.isPlayerSpectator(bound);
            if (!boundDead) {
                String name = bound != null ? bound.getName().getString() : "?";
                serverPlayer.displayClientMessage(
                    Component.translatable("message.tulpaaddon.tulpa.already_bound_to", name)
                        .withStyle(ChatFormatting.RED), true);
                return false;
            }
            LOGGER.info("[Tulpa] 原绑定者已死亡或离线，{} 可重新绑定", serverPlayer.getName().getString());
        }

        if (targetPlayer == serverPlayer) {
            warn(serverPlayer, "message.tulpaaddon.tulpa.cannot_bind_self");
            return false;
        }

        // 目标必须同维度且为存活非旁观玩家
        if (targetPlayer.level() != serverPlayer.level()
                || !PlayerParticipation.isActive(targetPlayer)) {
            warn(serverPlayer, "message.tulpaaddon.tulpa.no_target");
            return false;
        }

        // 必须靠近（3格内）
        if (serverPlayer.distanceToSqr(targetPlayer) > 9.0D) {
            warn(serverPlayer, "message.tulpaaddon.tulpa.too_far");
            return false;
        }

        TulpaPlayerComponent targetTulpaComp = TulpaComponents.getTulpaComponent(targetPlayer);
        if ((targetTulpaComp != null && targetTulpaComp.isTransformed())
                || TulpaTransformHandler.hasTransformedThisRound(targetPlayer.getUUID())) return false;

        if (gameWorld.isRole(targetPlayer, ModRoles.TULPA)) {
            warn(serverPlayer, "message.tulpaaddon.tulpa.cannot_bind_tulpa");
            return false;
        }

        tulpaComp.setBoundPlayerUuid(targetPlayer.getUUID());
        LOGGER.info("[Tulpa] {} bound to player {}",
                serverPlayer.getName().getString(), targetPlayer.getName().getString());

        serverPlayer.displayClientMessage(
            Component.translatable("message.tulpaaddon.tulpa.bind_success",
                targetPlayer.getName()).withStyle(ChatFormatting.GREEN), true);
        if (targetPlayer instanceof ServerPlayer targetServerPlayer) {
            targetServerPlayer.displayClientMessage(
                Component.translatable("message.tulpaaddon.target.bind_notify",
                    serverPlayer.getName()).withStyle(ChatFormatting.GOLD), true);
        }
        return true;
    }

    /** 技能键绑定入口：从准星目标 UUID 取玩家 */
    public static boolean bindSkill(ServerPlayer player, UUID targetUuid) {
        if (targetUuid == null) {
            warn(player, "message.tulpaaddon.tulpa.no_target");
            return false;
        }
        ServerPlayer target = player.server.getPlayerList().getPlayer(targetUuid);
        if (target == null) {
            warn(player, "message.tulpaaddon.tulpa.no_target");
            return false;
        }
        return tryBindPlayer(player, target);
    }

    public static void registerEvents() {
        // 剥壳修饰词：击破护盾后刷新攻击武器冷却
        OnShieldBroken.EVENT.register((victim, killer) -> {
            if (!(killer instanceof ServerPlayer serverKiller)) return;
            WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(serverKiller.level());
            if (modifiers == null) return;
            if (!modifiers.isModifier(serverKiller.getUUID(), ModModifiers.PEELER)) return;

            net.minecraft.world.item.Item held = serverKiller.getMainHandItem().getItem();
            PENDING_COOLDOWN_CLEARS.add(new PendingCooldownClear(serverKiller, held));
            LOGGER.info("[剥壳] {} 击破护盾，已排入本tick末刷新冷却（手持={}）",
                    serverKiller.getName().getString(), held);
        });

        // tick 末统一清冷却
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (PENDING_COOLDOWN_CLEARS.isEmpty()) return;
            PendingCooldownClear task;
            while ((task = PENDING_COOLDOWN_CLEARS.poll()) != null) {
                clearWeaponCooldowns(task.player(), task.item());
            }
        });

        // 小恶魔杀人给钱
        ShouldGiveKillerBalance.EVENT.register((victim, killer, deathReason) -> {
            if (killer == null || victim == null) return TrueFalseResult.PASS;
            var lvl = victim.level();
            if (lvl == null || lvl.isClientSide()) return TrueFalseResult.PASS;
            SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(lvl);
            if (gw == null || !gw.isRunning()) return TrueFalseResult.PASS;
            if (gw.isRole(killer, org.agmas.tulpa.game.roles.neutral.DevilRole.DEVIL)) {
                LOGGER.info("[小恶魔] {} 击杀 {}，发放击杀金币",
                        killer.getName().getString(), victim.getName().getString());
                return TrueFalseResult.TRUE;
            }
            return TrueFalseResult.PASS;
        });

        // 击杀小恶魔不给金币：小恶魔属于中立，杀掉它不应产生击杀奖励
        ShouldGiveKillerBalance.EVENT.register((victim, killer, deathReason) -> {
            if (victim == null) return TrueFalseResult.PASS;
            var lvl = victim.level();
            if (lvl == null || lvl.isClientSide()) return TrueFalseResult.PASS;
            SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(lvl);
            if (gw == null || !gw.isRunning()) return TrueFalseResult.PASS;
            if (gw.isRole(victim, org.agmas.tulpa.game.roles.neutral.DevilRole.DEVIL)) {
                LOGGER.info("[小恶魔] {} 击杀小恶魔，不发放击杀金币",
                        killer != null ? killer.getName().getString() : "?");
                return TrueFalseResult.FALSE;
            }
            return TrueFalseResult.PASS;
        });

        // 信死亡后掉落：自定义物品不在 SRE 默认名单内，须显式注册
        ShouldDropOnDeath.EVENT.register(stack -> stack.is(ModItems.MYSTIC_LETTER));

        // 恶魔契约：签署者死亡 → 小恶魔契约完成数 +1
        OnPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) -> {
            if (!(victim instanceof ServerPlayer sp)) return;
            org.agmas.tulpa.game.roles.neutral.DevilRole.onSignerDeath(sp);
        });

        LOGGER.info("Tulpa events registered");
    }
}
