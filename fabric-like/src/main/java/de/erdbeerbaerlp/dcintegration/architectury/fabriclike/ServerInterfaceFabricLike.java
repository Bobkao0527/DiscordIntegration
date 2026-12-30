package de.erdbeerbaerlp.dcintegration.architectury.fabriclike;

import de.erdbeerbaerlp.dcintegration.common.util.MinecraftPermission;
import me.drex.vanish.api.VanishAPI;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static de.erdbeerbaerlp.dcintegration.architectury.DiscordIntegrationMod.server;

/**
 * MC 26.4.1 Fabric 權限與隱身相容層。
 * 因 fabric-permissions-api 0.7.x 尚依賴已移除之 SharedSuggestionProvider，
 * 改以執行期反射安全嘗試呼叫外部權限 API，未安裝或不相容時退回原生權限／OP 判定。
 */
public class ServerInterfaceFabricLike {
    private static boolean permissionsApiResolved = false;
    private static Method checkUuidMethod = null;
    private static Method checkEntityMethod = null;

    private static void initPermissionsApi() {
        if (permissionsApiResolved) {
            return;
        }
        permissionsApiResolved = true;
        if (!FabricLoaderImpl.INSTANCE.isModLoaded("fabric-permissions-api-v0")) {
            return;
        }
        try {
            Class<?> permsClass = Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            checkUuidMethod = permsClass.getMethod("check", UUID.class, String.class, boolean.class);
            checkEntityMethod = permsClass.getMethod("check", Entity.class, String.class, boolean.class);
        } catch (Throwable ignored) {
            checkUuidMethod = null;
            checkEntityMethod = null;
        }
    }

    public static boolean playerHasPermissionsX(UUID player, String... permissions) {
        initPermissionsApi();
        for (String permission : permissions) {
            for (final MinecraftPermission perm : MinecraftPermission.values()) {
                if (perm.getAsString().equals(permission)) {
                    if (checkUuidMethod != null) {
                        try {
                            @SuppressWarnings("unchecked")
                            CompletableFuture<Boolean> future = (CompletableFuture<Boolean>) checkUuidMethod.invoke(
                                    null, player, perm.getAsString(), perm.getDefaultValue()
                            );
                            if (Boolean.TRUE.equals(future.join())) {
                                return true;
                            }
                            continue;
                        } catch (Throwable ignored) {
                            checkUuidMethod = null;
                        }
                    }
                    if (perm.getDefaultValue()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean playerHasPermissionsX(Player player, String... permissions) {
        initPermissionsApi();
        for (String permission : permissions) {
            for (MinecraftPermission value : MinecraftPermission.values()) {
                if (value.getAsString().equals(permission)) {
                    if (checkEntityMethod != null) {
                        try {
                            Object res = checkEntityMethod.invoke(null, player, value.getAsString(), value.getDefaultValue());
                            if (Boolean.TRUE.equals(res)) {
                                return true;
                            }
                            continue;
                        } catch (Throwable ignored) {
                            checkEntityMethod = null;
                        }
                    }
                    if (value.getDefaultValue() || player.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.OWNERS))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean checkVanish(UUID player) {
        if (FabricLoaderImpl.INSTANCE.isModLoaded("melius-vanish")) {
            return VanishAPI.isVanished(server, player);
        }
        return false;
    }
}
