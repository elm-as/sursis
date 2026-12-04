package fr.sursis.block;

import fr.sursis.debt.DebtManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** L'Urne de paiement : clic droit avec des éclats d'âme pour rembourser la Mort. */
public class PaymentUrnBlock extends Block {
    public PaymentUrnBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(SursisRegistry.SOUL_SHARD.get())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ServerPlayer serverPlayer = (ServerPlayer) player;
        int used = DebtManager.pay(serverPlayer, stack.getCount());
        if (used == 0) {
            serverPlayer.sendOverlayMessage(Component.translatable("sursis.pay.nothing_due"));
            return InteractionResult.SUCCESS;
        }
        stack.shrink(used);

        ServerLevel serverLevel = (ServerLevel) level;
        serverLevel.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1.0f, 0.8f);
        serverLevel.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6 + used, 0.2, 0.3, 0.2, 0.02);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            // Accroupi, main vide : la caution solidaire, pour payer la dette d'un autre joueur.
            if (player.isShiftKeyDown()) fr.sursis.guichet.HelpDesk.open((ServerPlayer) player);
            else ((ServerPlayer) player).sendOverlayMessage(Component.translatable("sursis.urn.hint"));
        }
        return InteractionResult.SUCCESS;
    }
}
