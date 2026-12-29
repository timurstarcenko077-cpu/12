package dev.wrench;

import dev.wrench.core.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WrenchClient implements ClientModInitializer {
    public static final String MOD_ID = "wrench";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
    }
}
