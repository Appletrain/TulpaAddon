package org.agmas.tulpa;

import com.habitrain.core.api.role.v2.RoleExtensionEntrypoint;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habitrain.core.api.role.v2.definition.RoleDefinition;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.init.ModRoles;

public final class RoleProvider implements RoleExtensionEntrypoint {
    @Override public boolean requiresClient() { return true; }

    @Override
    public void register(RoleExtensionRegistrar registrar) {
        registrar.add(RoleDefinition.fromRole(ModRoles.TULPA));
        registrar.add(RoleDefinition.fromRole(DevilRole.DEVIL));
    }
}
