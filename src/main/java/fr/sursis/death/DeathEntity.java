package fr.sursis.death;

import fr.sursis.SursisConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * La Mort en personne. Trois phases :
 * 1. la faux (balayages en cercle, téléportations dans le dos) ;
 * 2. les huissiers spectraux en renfort ;
 * 3. le sablier, qui ronge les cœurs de ses adversaires tant que le combat dure.
 * Ses points de vie augmentent avec le nombre d'adversaires présents dans l'arène.
 */
public class DeathEntity extends PathfinderMob {
    public static final Identifier COMPANY_MODIFIER = DeathFight.id("death_company");
    private static final Identifier FURY_MODIFIER = DeathFight.id("death_fury");

    private static final int SWEEP_INTERVAL = 80;
    private static final int TELEPORT_INTERVAL = 140;
    private static final int SUMMON_INTERVAL = 300;
    private static final int HOURGLASS_INTERVAL = 200;
    private static final int IDLE_LIMIT = 200;
    private static final double SWEEP_RADIUS = 4.5;

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(),
            Component.translatable("entity.sursis.death"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_20);

    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(DeathEntity.class, EntityDataSerializers.INT);
    /** Événement envoyé aux clients : la Mort lève les bras pour une incantation. */
    private static final byte EVENT_CAST = 100; // hors des codes vanilla (1 à 70)
    private static final int CAST_DURATION = 24;

    private int castTicks;
    private int peakParticipants = 1;
    private int idleTicks;
    private int sweepCooldown = SWEEP_INTERVAL;
    private int teleportCooldown = TELEPORT_INTERVAL;
    private int summonCooldown = 60;
    private int hourglassCooldown = HOURGLASS_INTERVAL;

    public DeathEntity(EntityType<? extends DeathEntity> type, Level level) {
        super(type, level);
        xpReward = 250;
        setPersistenceRequired();
        bossBar.setDarkenScreen(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, true));
    }

    /** Points de vie de départ, réglés par la configuration. */
    public void prepare() {
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(SursisConfig.DEATH_HEALTH.getAsInt());
        setHealth(getMaxHealth());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, 1);
    }

    public int phase() {
        return entityData.get(DATA_PHASE);
    }

    /** Outil de développement (visite guidée) : impose une phase sans passer par le combat. */
    public void forcePhase(int phase) {
        entityData.set(DATA_PHASE, Math.clamp(phase, 1, 3));
    }

    /** Côté client : avancement de l'incantation en cours (0 au repos). */
    public float castProgress(float partialTicks) {
        if (castTicks <= 0) return 0f;
        return Math.min(1f, (CAST_DURATION - castTicks + partialTicks) / CAST_DURATION);
    }

    private void cast(ServerLevel level) {
        level.broadcastEntityEvent(this, EVENT_CAST);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_CAST) castTicks = CAST_DURATION;
        else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (castTicks > 0) castTicks--;
        if (level().isClientSide() && tickCount % 3 == 0) {
            // Une traînée d'âmes s'échappe du bas de la robe.
            level().addParticle(ParticleTypes.SOUL, getRandomX(0.6), getY() + 0.2, getRandomZ(0.6), 0, 0.02, 0);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        List<ServerPlayer> foes = DeathFight.participants(level);
        bossBar.setProgress(getHealth() / getMaxHealth());
        updateBossBar(foes);

        // Les phases suivent les points de vie, même si personne n'est là pour l'entendre.
        updatePhase(level, foes);

        // Plus personne dans l'arène : la Mort retourne à ses dossiers.
        if (foes.isEmpty()) {
            setTarget(null);
            if (++idleTicks > IDLE_LIMIT) DeathFight.dismiss(level, this);
            return;
        }
        idleTicks = 0;
        scaleWithCompany(foes.size());

        if (!(getTarget() instanceof ServerPlayer target) || !foes.contains(target) || !target.isAlive()) {
            ServerPlayer nearest = null;
            for (ServerPlayer foe : foes) {
                if (nearest == null || distanceToSqr(foe) < distanceToSqr(nearest)) nearest = foe;
            }
            setTarget(nearest);
        }
        if (!(getTarget() instanceof ServerPlayer target)) return;

        if (--sweepCooldown <= 0) {
            sweepCooldown = phase() == 3 ? SWEEP_INTERVAL * 3 / 4 : SWEEP_INTERVAL;
            sweep(level, foes);
        }
        if (--teleportCooldown <= 0 && distanceTo(target) > 8) {
            teleportCooldown = TELEPORT_INTERVAL;
            blinkBehind(level, target);
        }
        int phase = phase();
        if (phase >= 2 && --summonCooldown <= 0) {
            summonCooldown = SUMMON_INTERVAL;
            summonBailiffs(level, foes.size());
        }
        if (phase == 3 && --hourglassCooldown <= 0) {
            hourglassCooldown = HOURGLASS_INTERVAL;
            cast(level);
            for (ServerPlayer foe : foes) DeathFight.drainHourglass(foe);
            level.playSound(null, blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.5f, 0.5f);
        }
    }

    private void updateBossBar(List<ServerPlayer> foes) {
        for (ServerPlayer watcher : new ArrayList<>(bossBar.getPlayers())) {
            if (!foes.contains(watcher)) bossBar.removePlayer(watcher);
        }
        for (ServerPlayer foe : foes) bossBar.addPlayer(foe);
    }

    /** Chaque nouvel adversaire ajoute des points de vie (soignés d'autant). Jamais de retour en arrière. */
    private void scaleWithCompany(int count) {
        if (count <= peakParticipants) return;
        double extra = (count - peakParticipants) * (double) SursisConfig.DEATH_HEALTH_PER_PLAYER.getAsInt();
        peakParticipants = count;
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        health.removeModifier(COMPANY_MODIFIER);
        health.addPermanentModifier(new AttributeModifier(COMPANY_MODIFIER,
                (peakParticipants - 1) * (double) SursisConfig.DEATH_HEALTH_PER_PLAYER.getAsInt(), AttributeModifier.Operation.ADD_VALUE));
        heal((float) extra);
    }

    private void updatePhase(ServerLevel level, List<ServerPlayer> foes) {
        float ratio = getHealth() / getMaxHealth();
        int wanted = ratio > 2f / 3f ? 1 : ratio > 1f / 3f ? 2 : 3;
        int phase = phase();
        if (wanted <= phase) return;
        phase = wanted;
        entityData.set(DATA_PHASE, phase);
        cast(level);
        DeathFight.speak(foes, "sursis.death.phase" + phase);
        level.playSound(null, blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 1.5f, 0.5f);
        level.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY() + 1.5, getZ(), 60, 1.0, 1.5, 1.0, 0.05);
        if (phase == 2) bossBar.setColor(BossEvent.BossBarColor.PURPLE);
        if (phase == 3) {
            bossBar.setColor(BossEvent.BossBarColor.RED);
            AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && !speed.hasModifier(FURY_MODIFIER)) {
                speed.addPermanentModifier(new AttributeModifier(FURY_MODIFIER, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
    }

    /** Coup de faux circulaire : tous les adversaires trop proches sont blessés et repoussés. */
    private void sweep(ServerLevel level, List<ServerPlayer> foes) {
        boolean anyone = false;
        for (ServerPlayer foe : foes) {
            if (distanceTo(foe) <= SWEEP_RADIUS) {
                anyone = true;
                break;
            }
        }
        if (!anyone) return;
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + Math.cos(angle) * 3, getY() + 1.0, getZ() + Math.sin(angle) * 3, 1, 0, 0, 0, 0);
        }
        level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5f, 0.6f);
        float damage = 7.0f + phase() * 2.0f;
        for (ServerPlayer foe : foes) {
            if (distanceTo(foe) > SWEEP_RADIUS) continue;
            foe.hurtServer(level, damageSources().mobAttack(this), damage);
            Vec3 away = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
            foe.push(away.x * 1.2, 0.4, away.z * 1.2);
            foe.hurtMarked = true;
        }
    }

    /** Disparaît et réapparaît dans le dos de sa cible. */
    private void blinkBehind(ServerLevel level, ServerPlayer target) {
        Vec3 look = target.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 dest = target.position().subtract(look.scale(2.5));
        BlockPos pos = DeathOffice.clampInside(BlockPos.containing(dest));
        level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.5, getZ(), 30, 0.5, 1.0, 0.5, 0.02);
        teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.5, getZ(), 30, 0.5, 1.0, 0.5, 0.02);
        level.playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 0.4f);
        target.sendOverlayMessage(Component.translatable("sursis.death.behind").withStyle(ChatFormatting.DARK_PURPLE));
    }

    /** Les huissiers spectraux : des Vex au service de la Mort, deux par adversaire au maximum. */
    private void summonBailiffs(ServerLevel level, int foes) {
        int alive = level.getEntitiesOfClass(Vex.class, getBoundingBox().inflate(40), v -> v.getOwner() == this).size();
        int count = Math.min(foes, Math.max(0, Math.min(6, foes * 2) - alive));
        for (int i = 0; i < count; i++) {
            Vex vex = net.minecraft.world.entity.EntityTypes.VEX.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (vex == null) continue;
            BlockPos pos = blockPosition().offset(getRandom().nextInt(5) - 2, 2, getRandom().nextInt(5) - 2);
            vex.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
            vex.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
            vex.setOwner(this);
            vex.setBoundOrigin(DeathOffice.CENTER);
            vex.setLimitedLife(20 * 40);
            vex.setCustomName(Component.translatable("entity.sursis.spectral_bailiff"));
            level.addFreshEntity(vex);
            level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
        }
        if (count > 0) cast(level);
        if (count > 0) level.playSound(null, blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.2f, 0.6f);
    }

    /** La Mort ne craint que les coups de ses adversaires : ni chute, ni lave, ni ses propres huissiers. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
        if (!(source.getEntity() instanceof Player)) return false;
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) DeathFight.victory(level, this);
    }

    @Override
    public void remove(RemovalReason reason) {
        bossBar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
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

    /** Le combat n'est jamais sauvegardé : après un redémarrage, il faut redemander audience. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
