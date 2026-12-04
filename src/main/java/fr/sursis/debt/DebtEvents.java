package fr.sursis.debt;

import fr.sursis.Sursis;
import fr.sursis.SursisConfig;
import fr.sursis.fate.FateManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Sursis.MODID)
public final class DebtEvents {

    /** Le joueur meurt : la Mort lui accorde un prêt. Les données sont copiées sur le nouveau corps (copyOnDeath). */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !FateManager.onDeath(player)) {
            DebtManager.takeLoan(player);
        }
    }

    /** Les monstres tués par un joueur lâchent parfois un éclat d'âme. */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (!(mob instanceof Enemy) || !(event.getSource().getEntity() instanceof ServerPlayer)) return;
        if (mob.getRandom().nextDouble() >= SursisConfig.SHARD_DROP_CHANCE.getAsDouble()) return;

        ItemStack shard = new ItemStack(SursisRegistry.SOUL_SHARD.get());
        event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), shard));
    }

    /** Vérification de l'échéance une fois par seconde. */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            DebtManager.checkDeadline(player);
        }
    }

    /** Resynchronise le HUD après une réapparition ou un changement de dimension. */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) player.syncData(SursisRegistry.SOUL_DEBT.get());
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) player.syncData(SursisRegistry.SOUL_DEBT.get());
    }

    private DebtEvents() {}
}
