package fr.sursis.guichet;

import fr.sursis.Sursis;
import fr.sursis.SursisConfig;
import fr.sursis.death.DeathFight;
import fr.sursis.death.DeathOffice;
import fr.sursis.fate.FateManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CustomClickActionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Sursis.MODID)
public final class GuichetEvents {

    /** Après une mort, le joueur est convoqué au Guichet (au tick suivant, une fois la réapparition terminée). */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        GuichetManager.applyHeartPledge(player);
        if (!event.isEndConquered() && SursisConfig.SUMMON_ON_DEATH.getAsBoolean() && FateManager.summonedOnDeath(player)) {
            GuichetManager.setState(player, GuichetManager.state(player).withSummonDue(true));
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        GuichetManager.applyHeartPledge(player);
        // Déconnecté avant d'avoir signé : le contrat l'attend toujours.
        if (GuichetManager.isInGuichet(player) && GuichetManager.state(player).contractPending()) ArrivalScene.resume(player);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ArrivalScene.stop(player);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        GuichetState state = GuichetManager.state(player);
        ArrivalScene.tick(player);
        if (state.summonDue()) {
            GuichetManager.setState(player, state.withSummonDue(false));
            GuichetManager.summon(player, true);
        }
        if (player.tickCount % 20 == 0) GuichetManager.tickQuest(player);
        if (player.tickCount % 100 == 40 && GuichetManager.isInGuichet(player)) {
            GuichetBuilder.checkClerk(player.level());
        }
    }

    /** Les boutons du formulaire du Greffier. */
    @SubscribeEvent
    static void onCustomClick(CustomClickActionEvent event) {
        ServerPlayer player = event.getPlayer();
        if (player != null && GuichetManager.handleAction(player, event.getIdentifier(), event.getPayload())) {
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- Le Guichet est un lieu sûr et intouchable

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && GuichetManager.isInGuichet(player)) {
            // Seul le Bureau de la Mort, pendant une audience, est un lieu où l'on peut souffrir.
            if (DeathOffice.isInside(player) && DeathFight.isOngoing(player.level().getServer())) return;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && GuichetManager.isInGuichet(player) && !player.isCreative()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && GuichetManager.isInGuichet(player) && !player.isCreative()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && GuichetManager.isInGuichet(player) && !player.isCreative()) {
            event.setCanceled(true);
        }
    }

    private GuichetEvents() {}
}
