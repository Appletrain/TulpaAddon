package org.agmas.tulpa.logic;

import io.wifi.starrailexpress.api.SRERole;
import org.agmas.harpymodloader.SREDisableManager;

import java.util.Set;

/**
 * 图帕转化禁止角色黑名单与模式过滤。
 * 双端共同引用：客户端在选择界面隐藏，服务端在 transform 时二次拦截。
 */
public final class TulpaTransformBlacklist {
    private TulpaTransformBlacklist() {}

    /** 按角色 identifier 的 path 匹配，避免命名空间差异 */
    public static final Set<String> BLOCKED_ROLE_PATHS = Set.of(
            "tulpa",
            "super_loose_end",
            // Train double-kghua（西部牛仔）拉进来的两个决斗者角色
            "killer_duelist",
            "neutral_duelist"
    );

    public static boolean isBlocked(String path) {
        return path != null && BLOCKED_ROLE_PATHS.contains(path);
    }

     /**
      * 是否属于谋杀模式之外的角色。两道门与 SRE 官方建池逻辑一致：
      * 1. 角色自带「我属于别的模式」标记（鹅鸭杀等其他模式）
      * 2. 角色带有修机/逃脱模式标记 {@code inner.repair_gamemode}
      * 原版基础角色（平民/杀手/警长等）不满足任一门，返回 false 予以保留。
      */
    public static boolean isOtherMode(SRERole role) {
        if (role == null) return true;
        if (role.isOtherModeRole()) return true;
        return role.isFlag("inner.repair_gamemode");
    }

    /**
     * 占多个名额的职业与已被禁用的职业：图帕不能变成。
     */
    public static boolean isRestricted(SRERole role) {
        if (role == null) return true;
        if (role.getOccupiedRoleCount() > 1) return true;
        return SREDisableManager.isRoleDisabled(role);
    }
}
