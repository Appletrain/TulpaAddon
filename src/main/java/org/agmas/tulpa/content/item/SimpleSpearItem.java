
package org.agmas.tulpa.content.item;

import io.wifi.starrailexpress.api.ChargeableItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

/**
 * 简易长矛 - 商店通用武器
 * 右键蓄力，松开时若已蓄满则出手（与原版刀一致的releaseUsing判定模式）
 */
public class SimpleSpearItem extends Item implements ChargeableItem {
    /** 客户端侧发包钩子（由 TulpaAddonClient 注册，避免公共物品类直接引用客户端类） */
    public static volatile IntConsumer clientStabSender = null;
    /** 蓄力所需tick数（0.35秒） */
    private static final int MAX_CHARGE_TICKS = 7;
    /** 客户端射线长度。服务端校验用 distanceTo 判 <=5 格，而客户端射线从眼睛出发、
     *  打到的是膨胀 0.3 的包围盒（半径合计约 0.6），故取 4.5 可让命中目标几乎必然通过服务端校验 */
    private static final double CLIENT_REACH = 4.5d;

    public SimpleSpearItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // 拉弓音效：起手（与原版刀同样用 LivingEntity.playSound）
        player.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.0f, 1.2f);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingUseDuration) {
        // 只在客户端播，避免双端重复
        if (!level.isClientSide()) {
            return;
        }
        int used = this.getUseDuration(stack, user) - remainingUseDuration;
        // 拉弓音效：中段与满蓄
        if (used == 3) {
            user.playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.0f, 1.2f);
        } else if (used == MAX_CHARGE_TICKS) {
            user.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.0f, 1.2f);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingUseDuration) {
        if (user.isSpectator()) {
            return;
        }
        // 蓄力未满（剩余时间太多）则不出矛；满 7 tick（与音效/HUD一致）即可出手
        if (remainingUseDuration > this.getUseDuration(stack, user) - MAX_CHARGE_TICKS) {
            return;
        }
        // 只在客户端执行射线与发包
        if (!(user instanceof Player player) || !level.isClientSide()) {
            return;
        }
        EntityHitResult hit = raycastEntity(level, player, CLIENT_REACH);
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            IntConsumer sender = clientStabSender;
            if (sender != null) {
                sender.accept(target.getId());
            }
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    /**
     * 从玩家眼睛位置沿视线方向发射射线，检测最近的实体
     */
    private EntityHitResult raycastEntity(Level level, Player player, double distance) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 endPos = eyePos.add(player.getLookAngle().scale(distance));
        ClipContext ctx = new ClipContext(eyePos, endPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
        HitResult blockHit = level.clip(ctx);

        double maxDistSq = distance * distance;
        if (blockHit.getType() != HitResult.Type.MISS) {
            maxDistSq = Math.min(maxDistSq, eyePos.distanceToSqr(blockHit.getLocation()));
        }

        AABB bb = new AABB(eyePos, endPos).inflate(2.0d);
        Predicate<Entity> filter = (entity) -> entity instanceof LivingEntity && entity.isAlive() && entity != player;
        List<Entity> entities = level.getEntities(player, bb, filter);

        Entity closest = null;
        for (Entity entity : entities) {
            AABB entityBb = entity.getBoundingBox().inflate(0.3d);
            Vec3 intersection = entityBb.clip(eyePos, endPos).orElse(null);
            if (intersection == null) continue;
            double distSq = eyePos.distanceToSqr(intersection);
            if (distSq < maxDistSq) {
                maxDistSq = distSq;
                closest = entity;
            }
        }
        return closest != null ? new EntityHitResult(closest) : null;
    }

    // ==================== ChargeableItem（蓄力UI） ====================

    @Override
    public int getMaxChargeTime(ItemStack stack, Player player) {
        return MAX_CHARGE_TICKS;
    }

    @Override
    public float getChargePercentage(ItemStack stack, Player player, int ticksUsingItem) {
        return Math.min((float) ticksUsingItem / MAX_CHARGE_TICKS, 1f);
    }

    @Override
    public float getMaxStamina(ItemStack stack, Player player) {
        return MAX_CHARGE_TICKS;
    }

    @Override
    public boolean hasSpecialVisualEffects(ItemStack stack, Player player) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.tulpaaddon.simple_spear.tooltip1"));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
