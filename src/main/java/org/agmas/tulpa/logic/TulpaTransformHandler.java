package org.agmas.tulpa.logic;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.cca.SRERoleWorldComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.CollisionRuntimeCache;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.game.modifier.NRModifiers;
import pro.fazeclan.river.stupid_express.constants.SEModifiers;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.harpymodloader.events.ModdedRoleRemoved;
import org.agmas.harpymodloader.events.ModifierRemoved;
import org.agmas.harpymodloader.events.ModifierAssigned;
import org.agmas.noellesroles.utils.RoleUtils;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.cca.TulpaPlayerComponent;
import org.agmas.tulpa.content.item.MysticLetterItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TulpaTransformHandler {

    /** 界面选项「黑白」的 path：实际变义警 + 黑白修饰词，后续交给 SRE 原生机制 */
    public static final String MONOKUMA_PATH = "monokuma";
    /** 界面选项「红海军」的 path：实际变平民 + 远征队修饰词，后续交给 SRE 原生机制 */
    public static final String BETTER_VIGILANTE_PATH = "better_vigilante";
    /** 本局已完成变身的玩家（在图帕稀疏槽位移除后仍可防重入或禁止作为绑定目标） */
    private static final Set<UUID> TRANSFORMED_THIS_ROUND = ConcurrentHashMap.newKeySet();

    public static void resetRoundState() {
        TRANSFORMED_THIS_ROUND.clear();
    }

    public static void markTransformed(UUID uuid) {
        if (uuid != null) {
            TRANSFORMED_THIS_ROUND.add(uuid);
        }
    }

    public static boolean hasTransformedThisRound(UUID uuid) {
        return uuid != null && TRANSFORMED_THIS_ROUND.contains(uuid);
    }

    public static boolean transform(ServerPlayer tulpa, ResourceLocation newRoleId) {
        ServerLevel level = tulpa.serverLevel();
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(level);
        if (gameWorld == null || !gameWorld.isRunning()) return false;

        SRERole oldRole = SRERoleWorldComponent.KEY.get(level).getRole(tulpa);
        if (oldRole == null) return false;

        // 界面选项 -> 实际角色 + 附加修饰词
        // 「黑白」不再直接变黑白，而是变义警 + 黑白修饰词；
        // 「红海军」不再直接变红海军，而是变平民 + 远征队修饰词。
        // 之后完全交给 SRE 自己的修饰词机制去触发进一步转变。
        ResourceLocation effectiveRoleId = newRoleId;
        SREModifier extraModifier = null;
        if (MONOKUMA_PATH.equals(newRoleId.getPath())) {
            effectiveRoleId = TMMRoles.VIGILANTE.identifier();
            extraModifier = SEModifiers.BLACK_WHITE;
        } else if (BETTER_VIGILANTE_PATH.equals(newRoleId.getPath())) {
            effectiveRoleId = TMMRoles.CIVILIAN.identifier();
            extraModifier = NRModifiers.EXPEDITION;
        }

        if (TulpaTransformBlacklist.isBlocked(effectiveRoleId.getPath())) {
            TulpaAddon.LOGGER.warn("[Tulpa] Blocked transform to role: {}", effectiveRoleId);
            return false;
        }

        SRERole newRole = TMMRoles.ROLES.get(effectiveRoleId);
        if (newRole == null) {
            TulpaAddon.LOGGER.warn("[Tulpa] Role not found: {}", effectiveRoleId);
            return false;
        }

        if (TulpaTransformBlacklist.isOtherMode(newRole)) {
            TulpaAddon.LOGGER.warn("[Tulpa] Blocked non-murder-mode role: {}", effectiveRoleId);
            return false;
        }

        if (TulpaTransformBlacklist.isRestricted(newRole)) {
            TulpaAddon.LOGGER.warn("[Tulpa] Blocked restricted or disabled role: {}", effectiveRoleId);
            return false;
        }

        // 旧角色必须是图帕，且禁止转化为自身
        if (!gameWorld.isRole(tulpa, org.agmas.tulpa.init.ModRoles.TULPA)) return false;
        if (oldRole == newRole || oldRole.identifier().equals(newRole.identifier())) {
            TulpaAddon.LOGGER.warn("[Tulpa] Blocked self-transform to {}", effectiveRoleId);
            return false;
        }

        // ===== 执行变身 =====
        // 1. 清背包（保留KEY/LETTER）
        clearInventoryExceptKeysAndLetters(tulpa);

        // 2. 移除旧修饰符
        WorldModifierComponent worldModifierComponent = WorldModifierComponent.KEY.get(level);
        HashSet<org.agmas.harpymodloader.modifiers.SREModifier> oldModifiers = new HashSet<>(worldModifierComponent.getModifiers(tulpa));
        for (org.agmas.harpymodloader.modifiers.SREModifier modifier : oldModifiers) {
            worldModifierComponent.removeModifier(tulpa.getUUID(), modifier, false);
            ModifierRemoved.EVENT.invoker().removeModifier(tulpa, modifier);
        }

        // 3. 移除旧角色（触发清理逻辑）
        ModdedRoleRemoved.EVENT.invoker().removeModdedRole(tulpa, oldRole);

        // 4. 清药水效果 + 重置属性（并显式兜底清除灵体隐身状态位）
        RoleUtils.removeAllEffects(tulpa);
        if (tulpa.isInvisible()) {
            tulpa.setInvisible(false);
        }
        RoleUtils.removeAllPlayerAttributes(tulpa);
        tulpa.setHealth(tulpa.getMaxHealth());

        // 5. 切换角色（不自动同步，最后统一sync）
        gameWorld.addRole(tulpa, newRole, false);
        CollisionRuntimeCache.invalidateEntity(tulpa);

        // 5.1 若该界面选项需要附加修饰词（黑白 / 红海军），在此挂上。
        //     addModifier 只往集合里写，不触发 ModifierAssigned；
        //     SRE 自己的 /changeModifier 命令同样是 addModifier 之后手动补发
        //     （ChangeModifierCommand 偏移 184 addModifier，198 assignModifier）。
        //     不补发则 SEModifiers 判 black_white 的 lambda 不被调用，
        //     MonokumaPlayerComponent.init() 不执行，黑白会停在义警不变身。
        if (extraModifier != null && worldModifierComponent != null) {
            worldModifierComponent.addModifier(tulpa.getUUID(), extraModifier);
            ModifierAssigned.EVENT.invoker().assignModifier(tulpa, extraModifier);
            TulpaAddon.LOGGER.info("[Tulpa] {} gained extra modifier {} for option {}",
                    tulpa.getName().getString(), extraModifier.identifier(), newRoleId);
        }

        // 6. 金币：直接保留100%（图帕用自己的钱买了信物完成转化，不应再被扣成比例金币）
        // SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(tulpa);

        // 7. 触发新角色事件（内部自动发初始物品 + onInit）
        ModdedRoleAssigned.EVENT.invoker().assignModdedRole(tulpa, newRole);

        // 8. 同步角色与修饰符
        SRERoleWorldComponent.KEY.get(level).sync();
        if (worldModifierComponent != null) {
            worldModifierComponent.sync();
        }

        // 9. 标记图帕为已变身（记录本局集合；若稀疏槽位仍在也同步置位，不强行重建已卸载槽位）
        markTransformed(tulpa.getUUID());
        TulpaPlayerComponent tulpaComp = TulpaComponents.TULPA_PLAYER_KEY.getNullable(tulpa);
        if (tulpaComp != null) {
            tulpaComp.setTransformed(true);
            tulpaComp.setTransformedRoleId(effectiveRoleId.toString());
        }

        // 10. 欢迎消息
        RoleUtils.sendWelcomeAnnouncement(tulpa);

        TulpaAddon.LOGGER.info("[Tulpa] {} transformed to {} (option {})", tulpa.getName().getString(), effectiveRoleId, newRoleId);
        return true;
    }

    /**
     * 复活已死亡的图帕并执行变身
     * 场景：图帕在状态二（已绑定未变身）时死亡，绑定者使用信件将其复活并选择职业
     */
    public static boolean reviveAndTransform(ServerPlayer selector, ServerPlayer deadTulpa, ResourceLocation newRoleId) {
        // 仅当图帕处于死亡（旁观）状态才走此路径
        if (!GameUtils.isPlayerSpectator(deadTulpa)) {
            return transform(deadTulpa, newRoleId);
        }

        // 复活：传送到selector身边
        GameUtils.revivePlayer(deadTulpa, selector.getX(), selector.getY(), selector.getZ());
        TulpaAddon.LOGGER.info("[Tulpa] {} has been revived by {} via letter, transforming to {}",
            deadTulpa.getName().getString(), selector.getName().getString(), newRoleId);

        // 走完整变身链路
        return transform(deadTulpa, newRoleId);
    }

    /**
     * 清除背包中除了KEY和LETTER（含MysticLetterItem）之外的所有物品
     */
    public static void clearInventoryExceptKeysAndLetters(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            Item item = stack.getItem();
            boolean isKey = item == TMMItems.KEY;
            boolean isLetter = item == TMMItems.LETTER;
            boolean isMysticLetter = item instanceof MysticLetterItem;
            if (!isKey && !isLetter && !isMysticLetter) {
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
    }
}
