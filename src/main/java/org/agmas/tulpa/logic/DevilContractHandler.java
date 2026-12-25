
package org.agmas.tulpa.logic;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.contract.economy.EconomyEvents.LedgerCategory;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.cca.SRERoleWorldComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.harpymodloader.events.ModdedRoleRemoved;
import org.agmas.harpymodloader.modded_murder.RoleAssignmentPool;
import org.agmas.harpymodloader.modifiers.SREModifier;
import io.wifi.starrailexpress.util.SREItemUtils;
import org.agmas.noellesroles.utils.RoleUtils;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.cca.DevilPlayerComponent;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.content.item.DevilContractItem;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.logic.DevilContractBlacklist;
import pro.fazeclan.river.stupid_express.constants.SEModifiers;

import java.util.HashSet;
import java.util.List;

/**
 * 恶魔契约的结算逻辑。
 * 三个选项都会：发 jeb 修饰词 + 消耗契约。
 * 小恶魔在场时额外把玩家记为签署者，供其契约数结算使用；不在场也能用。
 */
public class DevilContractHandler {

    private static final int MONEY_REWARD = 200;

    public static void applyChoice(ServerPlayer player, int choice) {
        ServerLevel level = player.serverLevel();
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(level);
        if (gameWorld == null || !gameWorld.isRunning()) return;
        if (!PlayerParticipation.isActive(player)
                || player.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)
                || player.hasEffect(org.agmas.noellesroles.init.ModEffects.USED_BANED)
                || (player.hasEffect(org.agmas.noellesroles.init.ModEffects.TIME_STOP)
                    && !org.agmas.noellesroles.content.effects.TimeStopEffect.canMovePlayers.contains(player.getUUID()))) {
            return;
        }

        // 小恶魔自己不能签
        if (gameWorld.isRole(player, DevilRole.DEVIL)) {
            player.displayClientMessage(
                    Component.translatable("message.tulpaaddon.contract.devil_cannot_sign").withStyle(ChatFormatting.RED), true);
            return;
        }

        // 魔法少女不能用契约（二次拦截，防伪造包与界面残留）
        if (DevilContractBlacklist.isBlocked(gameWorld.getRole(player))) {
            player.displayClientMessage(
                    Component.translatable("message.tulpaaddon.contract.role_cannot_sign").withStyle(ChatFormatting.RED), true);
            return;
        }

        // 手上必须有契约
        if (!tulpa$hasContract(player)) {
            TulpaAddon.LOGGER.info("[Devil] {} chose without holding a contract", player.getName().getString());
            return;
        }

        // 防重复签署记在服务端本局集合中，不在非小恶魔玩家身上创建稀疏槽位，小恶魔在不在场一律生效
        if (DevilRole.hasSignedThisRound(player.getUUID())) {
            player.displayClientMessage(
                    Component.translatable("message.tulpaaddon.contract.already_signed").withStyle(ChatFormatting.RED), true);
            return;
        }

        boolean ok = switch (choice) {
            case 1 -> tulpa$rerollInFaction(player, gameWorld, level);
            case 2 -> tulpa$resetCooldowns(player);
            default -> tulpa$giveMoney(player);
        };
        // 失败一律不消耗契约，也不授予 jeb 或记签署者
        if (!ok) {
            player.displayClientMessage(
                    Component.translatable("message.tulpaaddon.contract.failed").withStyle(ChatFormatting.RED), true);
            return;
        }

        // 契约生效后再发放 jeb 修饰词
        tulpa$grantJeb(player, level);

        // 记录签署者：本局防重复集合 + 小恶魔稀疏槽位（若在场）
        DevilRole.markSignedThisRound(player.getUUID());
        ServerPlayer devil = tulpa$findDevil(player, gameWorld);
        if (devil != null) {
            DevilPlayerComponent devilComp = TulpaComponents.getDevilComponent(devil);
            if (devilComp != null) devilComp.addSigner(player.getUUID());
        }
        tulpa$consumeContract(player);

        TulpaAddon.LOGGER.info("[Devil] {} signed the contract (choice={}), devil={}",
                player.getName().getString(), choice,
                (devil == null ? "none" : devil.getName().getString()));
    }

    /** 按当前阵营重新随机一个身份 */
    private static boolean tulpa$rerollInFaction(ServerPlayer player, SREGameWorldComponent gameWorld, ServerLevel level) {
        SRERole oldRole = SRERoleWorldComponent.KEY.get(level).getRole(player);
        if (oldRole == null) return false;

        // 按 SRE 的 getRoleType 五分类精确保类，不做阵营粗分：
        //   5 警长 / 1 平民 / 4 杀手 / 3 杀手中立 / 2 特殊中立
        // 该实现见 PlayerRoleWeightManager.getRoleType，SRERole.getRoleType() 直接转发。
        // 分叉顺序上警长优先于平民，所以平民池不会混进警长。
        final int oldType = oldRole.getRoleType();
        String poolName = switch (oldType) {
            case 1 -> "devil_contract_civilian";
            case 5 -> "devil_contract_vigilante";
            case 4 -> "devil_contract_killer";
            case 3 -> "devil_contract_neutral_killer";
            default -> "devil_contract_neutral";
        };
        java.util.function.Predicate<SRERole> predicate =
                r -> r.getRoleType() == oldType
                        && !TulpaTransformBlacklist.isOtherMode(r)
                        && !TulpaTransformBlacklist.isRestricted(r)
                        && !DevilContractRerollBlacklist.isBlocked(r);

        RoleAssignmentPool pool = RoleAssignmentPool.create(poolName, predicate);
        if (pool == null || pool.isEmpty()) return false;

        SRERole newRole = pool.selectRole();
        if (newRole == null || newRole.identifier().equals(oldRole.identifier())) {
            newRole = pool.selectRole();
            if (newRole == null) return false;
            if (newRole.identifier().equals(oldRole.identifier())) return false;
        }

        // 换角色：先移除旧角色事件，再赋新角色；清理旧背包（保留钥匙、信件与非重复左轮），
        // 新职业初始物品统一交由随后的 ModdedRoleAssigned -> RoleAssignmentService.assign 发放一次，避免双倍发放。
        ModdedRoleRemoved.EVENT.invoker().removeModdedRole(player, oldRole);
        RoleUtils.removeAllEffects(player);
        RoleUtils.removeAllPlayerAttributes(player);
        player.setHealth(player.getMaxHealth());
        gameWorld.addRole(player, newRole, false);
        tulpa$cleanInventoryBeforeAssign(player, newRole);
        ModdedRoleAssigned.EVENT.invoker().assignModdedRole(player, newRole);
        SRERoleWorldComponent.KEY.get(level).sync();
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(level);
        if (wmc != null) wmc.sync();
        RoleUtils.sendWelcomeAnnouncement(player);

        TulpaAddon.LOGGER.info("[Devil] {} rerolled {} -> {}", player.getName().getString(),
                oldRole.identifier(), newRole.identifier());
        return true;
    }

    /**
     * 换身份前清理旧背包：只保留房间钥匙、开局信件以及不会被新职业初始物品重复发放的左轮，其余清空。
     * 新角色初始物品由后续的 {@code ModdedRoleAssigned -> RoleInitialItems.addInitialItemsForRole} 统一发放，
     * 避免手动补发与事件发放叠加造成双倍初始装备。
     */
    private static void tulpa$cleanInventoryBeforeAssign(ServerPlayer player, SRERole newRole) {
        List<ItemStack> nextInitialItems = org.agmas.noellesroles.init.RoleInitialItems.getInitialItemsForRole(newRole);
        SREItemUtils.clearItem(player, stack -> {
            if (stack.isEmpty()) return false;
            // 开局统一发放的东西：房间钥匙与开局信件，不是角色默认物品。
            if (stack.is(io.wifi.starrailexpress.index.TMMItems.KEY)) return false;
            if (stack.is(org.agmas.noellesroles.init.ModItems.LETTER_ITEM)) return false;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id.getPath().contains("revolver")) {
                // 若新角色初始装备本身就会发放同款左轮，则清掉旧左轮交由 RoleAssignmentService 发一把新的，避免变成双枪
                for (ItemStack initItem : nextInitialItems) {
                    if (!initItem.isEmpty() && initItem.is(stack.getItem())) {
                        return true;
                    }
                }
                return false;
            }
            return true;
        });
        TulpaAddon.LOGGER.info("[Devil] {} inventory cleaned before assign for {}", player.getName().getString(), newRole.identifier());
    }

    /** 拿钱 */
    private static boolean tulpa$giveMoney(ServerPlayer player) {
        SREPlayerShopComponent.KEY.get(player).award(MONEY_REWARD, LedgerCategory.MODIFIER_EFFECT);
        player.displayClientMessage(
                Component.translatable("message.tulpaaddon.contract.got_money", MONEY_REWARD)
                        .withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /**
     * 重置技能冷却 + 商店冷却。
     * 技能：SREAbilityPlayerComponent.resetAllCooldowns() 自己会 sync，清技能栏位与全部 SkillState。
     * 商店：SRE 的购买冷却有两层，都要清。
     *   第一层 SREPlayerShopComponent.grenadeLastPurchaseTime——手榴弹专属购买时间戳，全 mod 只此一处商店级冷却。
     *   第二层 原版 ItemCooldowns——tryBuy 里 isOnCooldown 为真会直接拒买，所以物品冷却也会挡商店。
     *         原版没给整体清空口（只有 removeCooldown(Item)），故遍历背包逐个清。
     */
    private static boolean tulpa$resetCooldowns(ServerPlayer player) {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.maybeGet(player).orElse(null);
        if (ability == null) return false;
        ability.resetAllCooldowns();

        // 商店层一：手榴弹购买冷却归零。
        // grenadeLastPurchaseTime 是纯服务端字段（不在 writeToSyncNbt 里），故无需 sync()。
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.maybeGet(player).orElse(null);
        if (shop != null) {
            shop.grenadeLastPurchaseTime = 0;
        }

        // 商店层二：清背包物品的冷却。
        // tryBuy 用 isOnCooldown(entry.stack().getItem()) 当门禁，所以物品冷却同样会挡商店。
        // 原版 ItemCooldowns 无整体清空口（只有 removeCooldown(Item)），只能逐个清。
        // 已知边界：只清背包里还在的物品；刚被用掉、已不在背包的物品，其冷却清不到。
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var st = inv.getItem(i);
            if (!st.isEmpty()) {
                player.getCooldowns().removeCooldown(st.getItem());
            }
        }
        // 商店层三：疯魔、关灯两类「全局冷却」物品。
        // 这两个的冷却由 usePsychoMode / useBlackout 里的 addGlobalPsychoCooldown 与
        // players().forEach 直接按物品加到玩家身上，不保证那一刻物品还在背包里，
        // 所以显式按物品清，不依赖上面的背包遍历。
        // 边界：只有签署者自己身上的那份被清掉；同局别人身上那份公共冷却不动。
        player.getCooldowns().removeCooldown(TMMItems.PSYCHO_MODE);
        player.getCooldowns().removeCooldown(TMMItems.BLACKOUT);

        player.displayClientMessage(
                Component.translatable("message.tulpaaddon.contract.cooldown_reset")
                        .withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    /** 挂 jeb 修饰词 */
    private static void tulpa$grantJeb(ServerPlayer player, ServerLevel level) {
        WorldModifierComponent comp = WorldModifierComponent.KEY.get(level);
        if (comp == null) return;
        SREModifier jeb = SEModifiers.JEB_;
        if (jeb == null) {
            TulpaAddon.LOGGER.warn("[Devil] SEModifiers.JEB_ is null, skip");
            return;
        }
        if (comp.isModifier(player.getUUID(), jeb)) return;
        comp.addModifier(player.getUUID(), jeb, true);
    }

    /** 找到场上的小恶魔 */
    static ServerPlayer findDevil(ServerPlayer any, SREGameWorldComponent gameWorld) {
        return tulpa$findDevil(any, gameWorld);
    }

    private static ServerPlayer tulpa$findDevil(ServerPlayer any, SREGameWorldComponent gameWorld) {
        for (ServerPlayer sp : any.server.getPlayerList().getPlayers()) {
            if (gameWorld.isRole(sp, DevilRole.DEVIL)) return sp;
        }
        return null;
    }

    private static boolean tulpa$hasContract(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof DevilContractItem) return true;
        }
        return false;
    }

    private static void tulpa$consumeContract(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof DevilContractItem) {
                inv.getItem(i).shrink(1);
                return;
            }
        }
    }
}