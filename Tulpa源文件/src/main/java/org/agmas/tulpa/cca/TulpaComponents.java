package org.agmas.tulpa.cca;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.agmas.tulpa.TulpaAddon;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;

public class TulpaComponents implements EntityComponentInitializer {
    public static final ComponentKey<TulpaPlayerComponent> TULPA_PLAYER_KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(TulpaAddon.MOD_ID, "tulpa_player"), TulpaPlayerComponent.class);

    public static final ComponentKey<DevilPlayerComponent> DEVIL_PLAYER_KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(TulpaAddon.MOD_ID, "devil_player"), DevilPlayerComponent.class);

    public static TulpaPlayerComponent getTulpaComponent(Player player) {
        return player == null ? null : TULPA_PLAYER_KEY.get(player);
    }

    public static DevilPlayerComponent getDevilComponent(Player player) {
        return player == null ? null : DEVIL_PLAYER_KEY.get(player);
    }

    @Override
    public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
        registry.beginRegistration(Player.class, TULPA_PLAYER_KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(TulpaPlayerComponent::new);
        registry.beginRegistration(Player.class, DEVIL_PLAYER_KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(DevilPlayerComponent::new);
    }
}
