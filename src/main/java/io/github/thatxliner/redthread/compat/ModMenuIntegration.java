package io.github.thatxliner.redthread.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

/** Mod Menu's entrypoint. Only Mod Menu loads this class, so it never runs without Mod Menu. */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        if (!FabricLoader.getInstance().isModLoaded("cloth-config")) {
            // Mod Menu's own default: no settings button. Edit config/redthread.json instead.
            return parent -> null;
        }
        // ClothSettingsScreen, and with it every Cloth Config class, is first loaded here.
        return ClothSettingsScreen::create;
    }
}
