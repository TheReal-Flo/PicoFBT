package dev.justfeli.picofbt;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PicoFBTMod implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("picofbt");

    @Override
    public void onInitialize() {
        // Initialization logic for common environment
        LOGGER.info("PicoFBT initialized.");
    }
}
