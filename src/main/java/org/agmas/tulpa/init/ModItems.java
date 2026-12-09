package org.agmas.tulpa.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.agmas.tulpa.content.item.DevilContractItem;
import org.agmas.tulpa.content.item.MysticLetterItem;
import org.agmas.tulpa.content.item.SimpleSpearItem;
import org.agmas.tulpa.TulpaAddon;

public class ModItems {
    public static final MysticLetterItem MYSTIC_LETTER = new MysticLetterItem(new Item.Properties().stacksTo(1));
    public static final SimpleSpearItem SIMPLE_SPEAR = new SimpleSpearItem(new Item.Properties().stacksTo(1).durability(60));

    public static final DevilContractItem DEVIL_CONTRACT = new DevilContractItem(new Item.Properties().stacksTo(1));

    public static void init() {
        Registry.register(BuiltInRegistries.ITEM, TulpaAddon.id("mystic_letter"), MYSTIC_LETTER);
        Registry.register(BuiltInRegistries.ITEM, TulpaAddon.id("simple_spear"), SIMPLE_SPEAR);
        Registry.register(BuiltInRegistries.ITEM, TulpaAddon.id("devil_contract"), DEVIL_CONTRACT);
    }
}
