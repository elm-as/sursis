package fr.sursis.item;

import fr.sursis.bailiff.SealData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Le Sceau du Recouvreur : lève un scellé posé par les huissiers. Usage unique. */
public class SealBreakerItem extends Item {
    public SealBreakerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = context.getClickedPos();
        SealData seals = SealData.get(level);
        if (!seals.isSealed(pos)) return InteractionResult.PASS;

        seals.unseal(pos);
        context.getItemInHand().shrink(1);
        level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0f, 1.2f);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.02);
        if (context.getPlayer() instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("sursis.seal.broken").withStyle(ChatFormatting.GREEN));
        }
        return InteractionResult.SUCCESS;
    }
}
