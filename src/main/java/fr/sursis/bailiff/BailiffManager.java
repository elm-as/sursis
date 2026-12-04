package fr.sursis.bailiff;

import fr.sursis.auction.AuctionHouse;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;


/** Envoi des huissiers et levée des sanctions une fois la dette soldée. */
public final class BailiffManager {

    /** Fait apparaître des huissiers autour du débiteur. Renvoie le nombre réellement arrivés. */
    public static int dispatch(ServerPlayer player, int count) {
        ServerLevel level = player.level();
        int arrived = 0;
        for (int i = 0; i < count; i++) {
            BlockPos pos = findSpawnPos(level, player.blockPosition(), level.getRandom());
            BailiffEntity bailiff = SursisRegistry.BAILIFF.get().create(level, EntitySpawnReason.EVENT);
            if (bailiff == null) continue;
            bailiff.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360f, 0f);
            bailiff.assignTo(player);
            level.addFreshEntity(bailiff);
            level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 15, 0.3, 0.6, 0.3, 0.02);
            arrived++;
        }
        if (arrived > 0) {
            level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.0f, 0.5f);
            player.sendSystemMessage(Component.translatable("sursis.bailiff.arrived", arrived).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        }
        return arrived;
    }

    /** Dette soldée : scellés levés dans toutes les dimensions. Les objets saisis restent en vente au Guichet. */
    public static void release(ServerPlayer player) {
        int seals = 0;
        for (ServerLevel level : player.level().getServer().getAllLevels()) {
            seals += SealData.get(level).unsealAll(player.getUUID());
        }
        long lots = AuctionHouse.get(player.level().getServer()).countOwnedBy(player.getUUID());
        if (seals > 0 || lots > 0) {
            player.sendSystemMessage(Component.translatable("sursis.bailiff.released", seals, lots).withStyle(ChatFormatting.GREEN));
        }
    }

    /** Un endroit libre à 5-10 blocs du joueur, à peu près à sa hauteur (marche aussi sous terre). */
    public static BlockPos findSpawnPos(ServerLevel level, BlockPos center, RandomSource random) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int dist = 5 + random.nextInt(6);
            int x = center.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * dist);
            for (int dy = 4; dy >= -6; dy--) {
                BlockPos pos = new BlockPos(x, center.getY() + dy, z);
                if (isStandable(level, pos)) return pos;
            }
        }
        return center;
    }

    private static boolean isStandable(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    private BailiffManager() {}
}
