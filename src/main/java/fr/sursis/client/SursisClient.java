package fr.sursis.client;

import fr.sursis.Sursis;
import fr.sursis.client.model.BailiffModel;
import fr.sursis.client.model.ClerkModel;
import fr.sursis.client.model.CollectorModel;
import fr.sursis.client.model.DeathModel;
import fr.sursis.client.model.FugitiveSoulModel;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = Sursis.MODID, dist = Dist.CLIENT)
public class SursisClient {
    private static final Identifier DEBT_HUD = Identifier.fromNamespaceAndPath(Sursis.MODID, "debt_hud");

    public SursisClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(SursisClient::registerLayers);
        modBus.addListener(SursisClient::registerRenderers);
        modBus.addListener(SursisClient::registerLayerDefinitions);
        // Visite guidée de développement (tâche runTour) : captures automatiques des créatures.
        if (Boolean.getBoolean("sursis.tour")) fr.sursis.client.dev.SursisTour.enable();
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SursisRegistry.BAILIFF.get(), BailiffRenderer::new);
        event.registerEntityRenderer(SursisRegistry.CLERK.get(), ClerkRenderer::new);
        event.registerEntityRenderer(SursisRegistry.FUGITIVE_SOUL.get(), FugitiveSoulRenderer::new);
        event.registerEntityRenderer(SursisRegistry.COLLECTOR.get(), CollectorRenderer::new);
        event.registerEntityRenderer(SursisRegistry.DEATH.get(), DeathRenderer::new);
    }

    private static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DeathModel.LAYER, DeathModel::createLayer);
        event.registerLayerDefinition(CollectorModel.LAYER, CollectorModel::createLayer);
        event.registerLayerDefinition(BailiffModel.LAYER, BailiffModel::createLayer);
        event.registerLayerDefinition(ClerkModel.LAYER, ClerkModel::createLayer);
        event.registerLayerDefinition(FugitiveSoulModel.LAYER, FugitiveSoulModel::createLayer);
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(DEBT_HUD, DebtHud::render);
    }
}
