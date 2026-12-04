package fr.sursis.bailiff;

import fr.sursis.SursisConfig;
import fr.sursis.auction.AuctionHouse;
import fr.sursis.debt.DebtManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * L'Huissier : un squelette en costume envoyé par le Guichet.
 * Il n'attaque jamais. Il pose des scellés, saisit ce qui a de la valeur, puis repart.
 * Il n'est pas sauvegardé avec le monde : s'il est déchargé, sa visite est terminée.
 */
public class BailiffEntity extends PathfinderMob {
    /** Durée maximale d'une visite : 3 minutes. */
    private static final int MAX_LIFETIME = 20 * 60 * 3;

    private @Nullable UUID debtor;
    private int seized;
    private int lifetime;
    private int leavingIn = -1;

    /** Événement envoyé aux clients : l'huissier salue avant de partir. */
    private static final byte EVENT_BOW = 102; // hors des codes vanilla (1 à 70)
    private static final int BOW_DURATION = 30;
    private int bowTicks;

    public BailiffEntity(EntityType<? extends BailiffEntity> type, Level level) {
        super(type, level);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SursisRegistry.LEDGER.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SeizeGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    public void assignTo(ServerPlayer player) {
        this.debtor = player.getUUID();
    }

    public @Nullable UUID debtor() {
        return debtor;
    }

    public @Nullable ServerPlayer debtorPlayer() {
        if (debtor == null || !(level() instanceof ServerLevel serverLevel)) return null;
        return serverLevel.getServer().getPlayerList().getPlayer(debtor);
    }

    public boolean isDone() {
        return leavingIn >= 0 || seized >= SursisConfig.SEIZURES_PER_VISIT.getAsInt();
    }

    /** Enregistre une saisie : l'objet part directement au Guichet. */
    public void recordSeizure(ItemStack stack) {
        if (debtor == null || !(level() instanceof ServerLevel serverLevel)) return;
        ServerPlayer owner = debtorPlayer();
        AuctionHouse.get(serverLevel.getServer()).add(debtor, owner != null ? owner.getName().getString() : "?", stack);
        seized++;
        fr.sursis.fate.FateManager.servantCommission(serverLevel.getServer(), debtor);
        playSound(SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.7f);
        serverLevel.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.5, getZ(), 8, 0.3, 0.3, 0.3, 0.01);

        ServerPlayer player = debtorPlayer();
        if (player != null) {
            player.sendSystemMessage(Component.translatable("sursis.bailiff.seized", stack.getCount(), stack.getHoverName())
                    .withStyle(ChatFormatting.RED));
        }
        if (isDone()) leave(40);
    }

    /** Repart dans un nuage d'âmes après un court délai. */
    public void leave(int delay) {
        if (leavingIn < 0) {
            leavingIn = delay;
            if (delay > 0 && level() instanceof ServerLevel serverLevel) serverLevel.broadcastEntityEvent(this, EVENT_BOW);
        }
        getNavigation().stop();
    }

    /** Côté client : avancement de la révérence (0 au repos). */
    public float bowProgress(float partialTicks) {
        if (bowTicks <= 0) return 0f;
        return Math.min(1f, (BOW_DURATION - bowTicks + partialTicks) / BOW_DURATION);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_BOW) bowTicks = BOW_DURATION;
        else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (bowTicks > 0) bowTicks--;
        if (!(level() instanceof ServerLevel serverLevel)) return;

        // Rechargé depuis la sauvegarde ou débiteur parti : la visite s'arrête là.
        ServerPlayer player = debtorPlayer();
        if (player == null) {
            vanish(serverLevel);
            return;
        }
        // Dette soldée (ou inexistante) : l'huissier referme son registre, salue et s'en va.
        if (tickCount % 20 == 0 && leavingIn < 0 && !DebtManager.get(player).inDebt()) {
            player.sendSystemMessage(Component.translatable("sursis.bailiff.case_closed").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            playSound(SoundEvents.BOOK_PUT, 1.0f, 0.8f);
            leave(40);
        }
        if (++lifetime > MAX_LIFETIME) leave(0);
        if (leavingIn >= 0 && leavingIn-- == 0) vanish(serverLevel);
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 20, 0.3, 0.6, 0.3, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0, getZ(), 10, 0.3, 0.6, 0.3, 0.01);
        playSound(SoundEvents.SOUL_ESCAPE.value(), 1.0f, 0.6f);
        discard();
    }

    /** Pot-de-vin : un objet de valeur fait repartir tous les huissiers de la visite. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (leavingIn >= 0 || ItemValue.of(stack.copyWithCount(1)) < ItemValue.BRIBE_WORTH) {
            return super.mobInteract(player, hand);
        }
        if (level() instanceof ServerLevel serverLevel) {
            stack.shrink(1);
            player.sendSystemMessage(Component.translatable("sursis.bailiff.bribed").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            if (player instanceof ServerPlayer briber) DebtManager.adjustCredit(briber, DebtManager.CREDIT_BRIBE);
            serverLevel.getEntitiesOfClass(BailiffEntity.class, getBoundingBox().inflate(48.0),
                    b -> debtor != null && debtor.equals(b.debtor())).forEach(b -> b.leave(30));
        }
        return InteractionResult.SUCCESS;
    }

    /** Outrage à agent : tuer un huissier coûte cher. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (source.getEntity() instanceof ServerPlayer killer) {
            DebtManager.addPenalty(killer, SursisConfig.OUTRAGE_PENALTY.getAsInt(), "sursis.bailiff.outrage");
            DebtManager.adjustCredit(killer, DebtManager.CREDIT_OUTRAGE);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
