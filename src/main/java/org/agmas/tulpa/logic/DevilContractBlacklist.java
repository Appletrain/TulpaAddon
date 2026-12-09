package org.agmas.tulpa.logic;

import io.wifi.starrailexpress.api.SRERole;

import java.util.Set;

/**
 * 恶魔契约禁用角色黑名单。
 *
 * 与 TulpaTransformBlacklist 同一套按 path 匹配的写法，为的是不依赖其他工程：
 * 魔法少女定义在 Legion 工程里，本工程看不到它的类，只能按角色 identifier 的 path 认。
 *
 * 落点两处：DevilContractItem.use 挡一次（正常入口），
 * DevilContractHandler.applyChoice 再挡一次（防伪造包与界面残留）。
 */
public final class DevilContractBlacklist {
    private DevilContractBlacklist() {}

    /** 按角色 identifier 的 path 匹配，避免命名空间差异 */
    public static final Set<String> BLOCKED_ROLE_PATHS = Set.of(
            "fake_girl",    // 魔法少女（Legion 工程）
            "magical_girl"  // 魔法少女（旧 MagicaAddon，防旧包残留）
    );

    public static boolean isBlocked(String path) {
        return path != null && BLOCKED_ROLE_PATHS.contains(path);
    }

    public static boolean isBlocked(SRERole role) {
        return role != null && isBlocked(role.identifier().getPath());
    }
}
