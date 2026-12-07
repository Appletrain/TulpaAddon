package org.agmas.tulpa.cca;


import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.util.CollisionRuntimeCache;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.agmas.tulpa.init.ModRoles;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.UUID;

public class TulpaPlayerComponent implements ServerTickingComponent, RoleComponent {
    private final Player player;
    private SREGameWorldComponent gameWorldComponent = null;

    // 绑定关系
    private UUID boundPlayerUuid = null;
    private boolean transformed = false;
    private String transformedRoleId = null;

    // 隐身：照风精灵链，挂原版 INVISIBILITY 效果并周期续期。
    // 两条判定链的口不同：
    //   服务端 EntityMixinForInvisible 判 isInvisible()（状态位）
    //   客户端 InvisiblePlayer 判 hasEffect(INVISIBILITY) || isInvisible()（任一）
    // 原版 updateInvisibilityStatus() 每 tick 会把效果同步进状态位，
    // 但它与组件 tick 的先后不保证，所以状态位由本组件显式跟随效果，不依赖同步时机。
    private static final int INVIS_DURATION = 600;
    private static final int INVIS_RENEW_THRESHOLD = 21;
    private static final int INVIS_CHECK_INTERVAL = 20;
    private boolean invisEffectApplied = false;

    public TulpaPlayerComponent(Player player) {
        this.player = player;
    }

    public UUID getBoundPlayerUuid() {
        return boundPlayerUuid;
    }

    public void setBoundPlayerUuid(UUID uuid) {
        this.boundPlayerUuid = uuid;
        sync();
    }

    public boolean isBound() {
        return boundPlayerUuid != null;
    }

    public boolean isTransformed() {
        return transformed;
    }

    public void setTransformed(boolean transformed) {
        this.transformed = transformed;
        if (this.player.level() != null && !this.player.level().isClientSide()) {
            CollisionRuntimeCache.invalidateEntity(this.player);
        }
        sync();
    }

    public String getTransformedRoleId() {
        return transformedRoleId;
    }

    public void setTransformedRoleId(String roleId) {
        this.transformedRoleId = roleId;
        sync();
    }

    public void sync() {
        if (this.player.level() != null && !this.player.level().isClientSide()) {
            TulpaComponents.TULPA_PLAYER_KEY.sync(this.player);
        }
    }

    @Override
    public Player getPlayer() {
        return this.player;
    }

    private void cleanupInvisibilityIfApplied() {
        if (invisEffectApplied && player instanceof ServerPlayer sp) {
            sp.removeEffect(MobEffects.INVISIBILITY);
            invisEffectApplied = false;
            if (!sp.hasEffect(MobEffects.INVISIBILITY) && sp.isInvisible()) {
                sp.setInvisible(false);
            }
        }
        invisEffectApplied = false;
    }

    @Override
    public void init() {
        boundPlayerUuid = null;
        transformed = false;
        transformedRoleId = null;
        cleanupInvisibilityIfApplied();
        sync();
    }

    @Override
    public void clear() {
        boundPlayerUuid = null;
        transformed = false;
        transformedRoleId = null;
        cleanupInvisibilityIfApplied();
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer recipient) {
        return recipient == this.player;
    }

    @Override
    public void serverTick() {
        if (!(player instanceof ServerPlayer sp)) return;
        if (gameWorldComponent == null) {
            gameWorldComponent = SREGameWorldComponent.KEY.getNullable(sp.serverLevel());
        }
        if (gameWorldComponent == null || !gameWorldComponent.isRunning()) return;

        // 只对真正的图帕角色生效（按 identifier 比较，避免实例差异导致判定失效）
        SRERole role = gameWorldComponent.getRole(sp);
        boolean isTulpa = role != null && ModRoles.TULPA_ID.equals(role.identifier());

        if (!isTulpa) {
            // 不再是图帕：只收我们自己挂过的东西，别人的效果不动
            if (invisEffectApplied) {
                sp.removeEffect(MobEffects.INVISIBILITY);
                invisEffectApplied = false;
            }
            if (!sp.hasEffect(MobEffects.INVISIBILITY) && sp.isInvisible()) {
                sp.setInvisible(false);
            }
            return;
        }

        boolean wantInvisible = !isBound() && !isTransformed();

        if (sp.level().getGameTime() % INVIS_CHECK_INTERVAL == 0) {
            MobEffectInstance cur = sp.getEffect(MobEffects.INVISIBILITY);
            if (wantInvisible) {
                if (cur == null || cur.getDuration() <= INVIS_RENEW_THRESHOLD) {
                    sp.addEffect(new MobEffectInstance(
                            MobEffects.INVISIBILITY, INVIS_DURATION, 0, false, false, false));
                    invisEffectApplied = true;
                }
            } else if (invisEffectApplied) {
                if (cur != null) sp.removeEffect(MobEffects.INVISIBILITY);
                invisEffectApplied = false;
            }
        }

        // 状态位跟随效果表，与原生 updateInvisibilityStatus() 同语义。
        // 注意方向：只能让状态位跟随效果，不能反向无条件 setInvisible(false)。
        // 上一版就是每 tick 无条件清零，把原版同步过来的值又抹掉，
        // 结果服务端 EntityMixinForInvisible 那条链（判 isInvisible()）看不到隐身。
        boolean shouldInvisible = sp.hasEffect(MobEffects.INVISIBILITY);
        if (sp.isInvisible() != shouldInvisible) {
            sp.setInvisible(shouldInvisible);
        }
    }


    @Override
    public void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        if (boundPlayerUuid != null) {
            tag.putUUID("BoundPlayer", boundPlayerUuid);
        }
        tag.putBoolean("Transformed", transformed);
        if (transformedRoleId != null) {
            tag.putString("TransformedRole", transformedRoleId);
        }
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        boundPlayerUuid = tag.hasUUID("BoundPlayer") ? tag.getUUID("BoundPlayer") : null;
        transformed = tag.getBoolean("Transformed");
        transformedRoleId = tag.contains("TransformedRole") ? tag.getString("TransformedRole") : null;
    }

}
