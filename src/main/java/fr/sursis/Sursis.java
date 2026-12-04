package fr.sursis;

import com.mojang.logging.LogUtils;
import fr.sursis.registry.SursisRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(Sursis.MODID)
public class Sursis {
    public static final String MODID = "sursis";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Sursis(IEventBus modBus, ModContainer container) {
        SursisRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, SursisConfig.SPEC);
        // Les tests automatiques ne sont enregistrés que lorsqu'ils sont activés (runGameTestServer, /test).
        if (net.neoforged.neoforge.gametest.GameTestHooks.isGametestEnabled()) fr.sursis.test.SursisGameTests.register(modBus);
    }
}
