package fr.sursis.fate;

import fr.sursis.Sursis;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = Sursis.MODID)
public final class FateEvents {

    /** Le titre obtenu s'affiche à côté du nom dans la liste des joueurs : « Alex [Faucheur] ». */
    @SubscribeEvent
    static void onTabListName(PlayerEvent.TabListNameFormat event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Ending ending = FateManager.ending(player);
        if (!ending.isFinal()) return;
        Component base = event.getDisplayName() != null ? event.getDisplayName() : player.getName();
        event.setDisplayName(Component.empty().append(base).append(" ")
                .append(Component.literal("[").append(ending.title()).append("]").withStyle(ending.format)));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.syncData(SursisRegistry.FATE.get());
            player.refreshTabListName();
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) player.syncData(SursisRegistry.FATE.get());
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) player.syncData(SursisRegistry.FATE.get());
    }

    private FateEvents() {}
}
