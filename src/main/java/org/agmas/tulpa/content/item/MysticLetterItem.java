package org.agmas.tulpa.content.item;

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
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.cca.TulpaPlayerComponent;
import org.agmas.tulpa.init.ModRoles;
import org.agmas.tulpa.network.OpenTulpaRoleSelectS2CPacket;

import java.util.List;

public class MysticLetterItem extends Item {
    public MysticLetterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }

        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(level);
        if (gameWorld == null || !gameWorld.isRunning()) {
            serverPlayer.displayClientMessage(
                Component.translatable("message.tulpaaddon.letter.game_not_running").withStyle(ChatFormatting.RED),
                true
            );
            return InteractionResultHolder.success(stack);
        }

        // 查找与该玩家绑定的图帕；若图帕已死亡，任何持信者都可复活（不限绑定者）
        ServerPlayer boundTulpa = null;
        ServerPlayer deadTulpa = null;
        for (ServerPlayer onlinePlayer : serverPlayer.server.getPlayerList().getPlayers()) {
            if (onlinePlayer == serverPlayer) continue;
            if (!gameWorld.isRole(onlinePlayer, ModRoles.TULPA)) continue;
            TulpaPlayerComponent tulpaComp = TulpaComponents.getTulpaComponent(onlinePlayer);
            if (tulpaComp == null || tulpaComp.isTransformed()
                    || org.agmas.tulpa.logic.TulpaTransformHandler.hasTransformedThisRound(onlinePlayer.getUUID())) {
                continue;
            }
            if (serverPlayer.getUUID().equals(tulpaComp.getBoundPlayerUuid())) {
                boundTulpa = onlinePlayer;
                break;
            }
            // 备选：任意一个已死亡的图帕，持信即可复活
            if (deadTulpa == null && GameUtils.isPlayerSpectator(onlinePlayer)) {
                deadTulpa = onlinePlayer;
            }
        }
        if (boundTulpa == null) {
            boundTulpa = deadTulpa;
        }

        if (boundTulpa == null) {
            serverPlayer.displayClientMessage(
                Component.translatable("message.tulpaaddon.letter.no_bound_tulpa").withStyle(ChatFormatting.RED),
                true
            );
            return InteractionResultHolder.success(stack);
        }

        // 检查距离（双方都在线且靠近，死亡状态下不受距离限制）
        if (!GameUtils.isPlayerSpectator(boundTulpa) && serverPlayer.distanceToSqr(boundTulpa) > 9.0D) {
            serverPlayer.displayClientMessage(
                Component.translatable("message.tulpaaddon.letter.too_far").withStyle(ChatFormatting.RED),
                true
            );
            return InteractionResultHolder.success(stack);
        }

        // 发送S2C包，让客户端打开选角界面
        ServerPlayNetworking.send(serverPlayer, new OpenTulpaRoleSelectS2CPacket());

        // 不在此处消耗信件：改为在收到 TulpaRoleSelectC2SPacket 且成功变身后消耗

        TulpaAddon.LOGGER.info("[Tulpa] {} opened role-select via Mystic Letter for bound tulpa {}",
            serverPlayer.getName().getString(), boundTulpa.getName().getString());

        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.tulpaaddon.mystic_letter.tooltip1"));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
