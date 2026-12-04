package fr.sursis.collector;

import fr.sursis.bailiff.BailiffManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;

/** Envoi du Recouvreur. Un seul à la fois par débiteur. */
public final class CollectorManager {

    public static boolean dispatch(ServerPlayer player) {
        if (isHunting(player)) return false;
        ServerLevel level = player.level();
        CollectorEntity collector = SursisRegistry.COLLECTOR.get().create(level, EntitySpawnReason.EVENT);
        if (collector == null) return false;
        BlockPos pos = BailiffManager.findSpawnPos(level, player.blockPosition(), level.getRandom());
        collector.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
        collector.assignTo(player);
        level.addFreshEntity(collector);

        level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 40, 0.5, 1.0, 0.5, 0.03);
        level.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6f, 0.7f);
        player.sendSystemMessage(Component.translatable("sursis.collector.arrived").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        return true;
    }

    /** Un Recouvreur est-il déjà aux trousses de ce joueur, dans n'importe quelle dimension ? */
    public static boolean isHunting(ServerPlayer player) {
        for (ServerLevel level : player.level().getServer().getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof CollectorEntity c && c.isAlive() && player.getUUID().equals(c.debtor())) return true;
            }
        }
        return false;
    }

    private CollectorManager() {}
}
