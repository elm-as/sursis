package fr.sursis.bailiff;

import fr.sursis.Sursis;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Un conteneur scellé ne s'ouvre pas, ne se casse pas et résiste aux explosions. */
@EventBusSubscriber(modid = Sursis.MODID)
public final class SealEvents {

    @SubscribeEvent
    static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !SealData.get(level).isSealed(event.getPos())) return;
        // Le Sceau du Recouvreur est justement fait pour ça.
        if (event.getItemStack().is(SursisRegistry.SEAL_BREAKER.get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (event.getEntity() instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("sursis.seal.locked").withStyle(ChatFormatting.DARK_RED));
        }
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level && SealData.get(level).isSealed(event.getPos())) {
            event.setCanceled(true);
            if (event.getPlayer() instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.translatable("sursis.seal.locked").withStyle(ChatFormatting.DARK_RED));
            }
        }
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SealData seals = SealData.get(level);
            event.getAffectedBlocks().removeIf(seals::isSealed);
        }
    }

    /** Des flammes d'âme dansent sur les scellés, pour qu'on les repère de loin. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 30 != 0) return;
        Map<BlockPos, UUID> all = SealData.get(level).all();
        if (all.isEmpty()) return;
        List<BlockPos> gone = new ArrayList<>();
        for (BlockPos pos : all.keySet()) {
            if (!level.isLoaded(pos)) continue;
            if (level.getBlockEntity(pos) == null) {
                gone.add(pos); // conteneur disparu (remplacé par une commande, par exemple)
                continue;
            }
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.0);
        }
        gone.forEach(SealData.get(level)::unseal);
    }

    private SealEvents() {}
}
