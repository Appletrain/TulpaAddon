package org.agmas.tulpa.init;

import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.tulpa.TulpaAddon;

import java.awt.Color;

/**
 * TulpaAddon 注册的全局修饰词
 */
public class ModModifiers {
    /** 剥壳 - 攻击命中护盾时立即刷新武器冷却 */
    public static final SREModifier PEELER;

    static {
        PEELER = HMLModifiers.registerModifier(new SREModifier(
                TulpaAddon.id("peeler"),
                new Color(176, 141, 87).getRGB(), // 剥壳后的木色/骨色
                null,   // cannotBeAppliedTo — 无限制
                null,   // canOnlyBeAppliedTo — 全局修饰词
                false,  // killerOnly
                false)) // civilianOnly
                .setDefaultEnableChance(1000); // 默认 10%，可在配置中覆盖
    }

    public static void init() {
        // 确保静态块执行注册
    }
}
