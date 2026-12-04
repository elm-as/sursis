package fr.sursis.bailiff;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * Le travail de l'huissier : trouver un conteneur qui contient quelque chose de valeur,
 * y poser un scellé et saisir le meilleur objet. Sans conteneur intéressant, il fouille les poches du débiteur.
 */
public class SeizeGoal extends Goal {
    private static final double CONTAINER_RANGE = 20.0;
    private static final double PLAYER_RANGE = 32.0;
    private static final double REACH_SQR = 2.5 * 2.5;

    private final BailiffEntity bailiff;
    private @Nullable BlockPos container;
    private int searchCooldown;
    private int actionCooldown;
    private int repathCooldown;

    public SeizeGoal(BailiffEntity bailiff) {
        this.bailiff = bailiff;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return !bailiff.isDone() && bailiff.debtorPlayer() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        container = null;
        bailiff.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!(bailiff.level() instanceof ServerLevel level)) return;
        if (actionCooldown > 0) {
            actionCooldown--;
            return;
        }
        if (container == null || --searchCooldown <= 0) {
            container = findContainer(level);
            searchCooldown = 20;
        }

        if (container != null) {
            workOnContainer(level, container);
        } else {
            ServerPlayer player = bailiff.debtorPlayer();
            if (player != null && player.level() == level && bailiff.distanceTo(player) < PLAYER_RANGE) {
                workOnPlayer(player);
            }
        }
    }

    private void workOnContainer(ServerLevel level, BlockPos pos) {
        bailiff.getLookControl().setLookAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        if (bailiff.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > REACH_SQR) {
            moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof Container inv)) {
            container = null;
            return;
        }
        int slot = ItemValue.bestSlot(inv);
        if (slot >= 0) {
            SealData.get(level).seal(pos, bailiff.debtor());
            ItemStack taken = inv.removeItemNoUpdate(slot);
            inv.setChanged();
            bailiff.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            bailiff.recordSeizure(taken);
        }
        container = null;
        actionCooldown = 30;
    }

    private void workOnPlayer(ServerPlayer player) {
        bailiff.getLookControl().setLookAt(player);
        if (bailiff.distanceToSqr(player) > REACH_SQR) {
            if (--repathCooldown <= 0) {
                bailiff.getNavigation().moveTo(player, 1.1);
                repathCooldown = 10;
            }
            return;
        }
        List<ItemStack> pockets = player.getInventory().getNonEquipmentItems();
        int index = ItemValue.bestIndex(pockets);
        if (index >= 0) {
            ItemStack taken = pockets.get(index);
            pockets.set(index, ItemStack.EMPTY);
            player.getInventory().setChanged();
            bailiff.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            bailiff.recordSeizure(taken);
        } else {
            // Rien à saisir : l'huissier note la misère du débiteur et s'en va.
            bailiff.leave(40);
        }
        actionCooldown = 30;
    }

    private void moveTo(double x, double y, double z) {
        if (--repathCooldown <= 0) {
            bailiff.getNavigation().moveTo(x, y, z, 1.0);
            repathCooldown = 10;
        }
    }

    /** Le conteneur le plus proche qui contient un objet de valeur. */
    private @Nullable BlockPos findContainer(ServerLevel level) {
        BlockPos origin = bailiff.blockPosition();
        int cx = SectionPos.blockToSectionCoord(origin.getX());
        int cz = SectionPos.blockToSectionCoord(origin.getZ());
        BlockPos best = null;
        double bestDist = CONTAINER_RANGE * CONTAINER_RANGE;

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (!level.hasChunk(cx + dx, cz + dz)) continue;
                LevelChunk chunk = level.getChunk(cx + dx, cz + dz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof Container inv)) continue;
                    BlockPos pos = be.getBlockPos();
                    if (Math.abs(pos.getY() - origin.getY()) > 8) continue;
                    double dist = pos.distSqr(origin);
                    if (dist < bestDist && ItemValue.bestSlot(inv) >= 0) {
                        best = pos;
                        bestDist = dist;
                    }
                }
            }
        }
        return best;
    }
}
