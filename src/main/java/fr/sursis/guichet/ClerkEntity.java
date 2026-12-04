package fr.sursis.guichet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Le Greffier du Guichet : immobile, invulnérable, et d'une patience infinie. */
public class ClerkEntity extends PathfinderMob {

    /** Événement envoyé aux clients : le Greffier donne un coup de tampon. */
    private static final byte EVENT_STAMP = 103; // hors des codes vanilla (1 à 70, le 63 fait planter le client)
    private static final int STAMP_DURATION = 12;
    private int stampTicks;

    public ClerkEntity(EntityType<? extends ClerkEntity> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 12.0f, 1.0f));
    }

    /** Un coup de tampon, visible par tous les joueurs présents. */
    public void stamp() {
        if (level() instanceof ServerLevel level) level.broadcastEntityEvent(this, EVENT_STAMP);
    }

    public float stampProgress(float partialTicks) {
        if (stampTicks <= 0) return 0f;
        return Math.min(1f, (STAMP_DURATION - stampTicks + partialTicks) / STAMP_DURATION);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_STAMP) stampTicks = STAMP_DURATION;
        else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (stampTicks > 0) stampTicks--;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            GuichetManager.openDesk(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }
}
