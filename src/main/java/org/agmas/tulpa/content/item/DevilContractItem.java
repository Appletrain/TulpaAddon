package org.agmas.tulpa.content.item;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.logic.DevilContractBlacklist;
import org.agmas.tulpa.network.OpenDevilContractS2CPacket;

import java.util.List;

/**
 * 恶魔契约 - 小恶魔商店出售，可丢弃。
 * 右键打开二选一界面：① 获得 200 金币 ② 当前阵营重新随机身份。
 * 两个选项都会获得 jeb 修饰词；每人只能签一次。
 */
public class DevilContractItem extends Item {
    public DevilContractItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(stack);

        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(level);
        if (gameWorld == null || !gameWorld.isRunning()) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.tulpaaddon.contract.game_not_running").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.success(stack);
        }
        if (!io.wifi.starrailexpress.game.GameUtils.isPlayerAliveAndSurvival(serverPlayer)
                || serverPlayer.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)
                || serverPlayer.hasEffect(org.agmas.noellesroles.init.ModEffects.USED_BANED)
                || (serverPlayer.hasEffect(org.agmas.noellesroles.init.ModEffects.TIME_STOP)
                    && !org.agmas.noellesroles.content.effects.TimeStopEffect.canMovePlayers.contains(serverPlayer.getUUID()))) {
            return InteractionResultHolder.fail(stack);
        }

        // 小恶魔自己不能签
        if (gameWorld.isRole(serverPlayer, DevilRole.DEVIL)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.tulpaaddon.contract.devil_cannot_sign").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.success(stack);
        }

        // 魔法少女不能用契约
        SRERole selfRole = gameWorld.getRole(serverPlayer);
        if (DevilContractBlacklist.isBlocked(selfRole)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.tulpaaddon.contract.role_cannot_sign").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.success(stack);
        }

        // 每人只能签一次（记录记在服务端本局集合里，与小恶魔在不在场无关）
        if (DevilRole.hasSignedThisRound(serverPlayer.getUUID())) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.tulpaaddon.contract.already_signed").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.success(stack);
        }

        ServerPlayNetworking.send(serverPlayer, new OpenDevilContractS2CPacket());
        TulpaAddon.LOGGER.info("[Devil] {} opened contract choice", serverPlayer.getName().getString());
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.tulpaaddon.devil_contract.tooltip1"));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
