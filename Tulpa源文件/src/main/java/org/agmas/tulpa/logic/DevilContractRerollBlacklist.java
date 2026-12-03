package org.agmas.tulpa.logic;

import io.wifi.starrailexpress.api.SRERole;

import java.util.Set;

/**
 * 恶魔契约「重新随机身份」的排除名单。
 *
 * 与 DevilContractBlacklist 不同：那个是「谁能用契约」，这个是「契约能把人变成谁」。
 * 同一套按 path 匹配的写法，避免依赖其他工程的类。
 *
 * 唯一消费点：DevilContractHandler.tulpa$rerollInFaction 建池时的 predicate。
 */
public final class DevilContractRerollBlacklist {
    private DevilContractRerollBlacklist() {}

    /** 按角色 identifier 的 path 匹配，避免命名空间差异。名单为空 = 不做额外排除。 */
    public static final Set<String> BLOCKED_ROLE_PATHS = Set.of(
            "ma_chen_xu",
            "kira",
            "josuke",
            "tamer",
            "hunter",
            "pilot",
            "shadow_falcon",
            "dio",
            "anderson_employee"
    );

    public static boolean isBlocked(String path) {
        return path != null && BLOCKED_ROLE_PATHS.contains(path);
    }

    public static boolean isBlocked(SRERole role) {
        return role != null && isBlocked(role.identifier().getPath());
    }
}
