package fr.sursis.collector;

import fr.sursis.SursisConfig;
import fr.sursis.bailiff.BailiffManager;
import fr.sursis.debt.DebtManager;
import fr.sursis.fate.FateManager;
import fr.sursis.guichet.GuichetManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Le Recouvreur : le dernier recours du Guichet. Il ne vise que son débiteur, le suit d'une dimension à l'autre,
 * se téléporte près de lui et le ramène à lui avec des chaînes d'âmes.
 */
public class CollectorEntity extends PathfinderMob {
    private static final int TELEPORT_INTERVAL = 200;
    private static final int CHAIN_INTERVAL = 120;
    private static final int MAX_LIFETIME = 20 * 60 * 20; // un jour Minecraft

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(),
            Component.translatable("entity.sursis.collector"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

    /** Événement envoyé aux clients : le Recouvreur lance ses chaînes. */
    private static final byte EVENT_CHAIN = 101; // hors des codes vanilla (1 à 70)
    private static final int CHAIN_ANIM = 16;

    private int chainAnimTicks;
    private @Nullable UUID debtor;
    private int lifetime;
    private int teleportCooldown = TELEPORT_INTERVAL;
    private int chainCooldown = CHAIN_INTERVAL / 2;

    public CollectorEntity(EntityType<? extends CollectorEntity> type, Level level) {
        super(type, level);
        xpReward = 50;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, true));
    }

    public void assignTo(ServerPlayer player) {
        debtor = player.getUUID();
    }

    public @Nullable UUID debtor() {
        return debtor;
    }

    private @Nullable ServerPlayer debtorPlayer() {
        if (debtor == null || !(level() instanceof ServerLevel level)) return null;
        return level.getServer().getPlayerList().getPlayer(debtor);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        bossBar.setProgress(getHealth() / getMaxHealth());

        ServerPlayer player = debtorPlayer();
        if (player == null || ++lifetime > MAX_LIFETIME || !DebtManager.get(player).inDebt()) {
            vanish(level);
            return;
        }
        // Au Guichet, le débiteur est hors d'atteinte : le Recouvreur patiente.
        if (GuichetManager.isInGuichet(player) || player.isSpectator() || player.isCreative()) {
            setTarget(null);
            return;
        }
        // Le débiteur a changé de dimension : le Recouvreur le suit.
        if (player.level() != level) {
            followTo(player);
            return;
        }
        setTarget(player);

        double dist = distanceTo(player);
        if (--teleportCooldown <= 0 && dist > 14) {
            teleportCooldown = TELEPORT_INTERVAL;
            BlockPos pos = BailiffManager.findSpawnPos(level, player.blockPosition(), getRandom());
            level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.2, getZ(), 25, 0.4, 0.8, 0.4, 0.02);
            teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.2, getZ(), 25, 0.4, 0.8, 0.4, 0.02);
            level.playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 0.5f);
        }
        if (--chainCooldown <= 0 && dist > 4 && dist < 18 && hasLineOfSight(player)) {
            chainCooldown = CHAIN_INTERVAL;
            chain(level, player);
        }
    }

    /** Côté client : avancement du lancer de chaînes (0 au repos). */
    public float chainProgress(float partialTicks) {
        if (chainAnimTicks <= 0) return 0f;
        return Math.min(1f, (CHAIN_ANIM - chainAnimTicks + partialTicks) / CHAIN_ANIM);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_CHAIN) chainAnimTicks = CHAIN_ANIM;
        else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (chainAnimTicks > 0) chainAnimTicks--;
    }

    /** Chaînes d'âmes : le débiteur est tiré vers le Recouvreur et ralenti. */
    private void chain(ServerLevel level, ServerPlayer player) {
        level.broadcastEntityEvent(this, EVENT_CHAIN);
        Vec3 from = player.position().add(0, 1, 0);
        Vec3 to = position().add(0, 1.4, 0);
        Vec3 pull = to.subtract(from).normalize();
        int steps = (int) (from.distanceTo(to) * 2);
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.lerp(to, i / (double) steps);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        player.push(pull.x * 1.4, 0.35, pull.z * 1.4);
        player.hurtMarked = true;
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
        level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.2f, 0.6f);
        player.sendOverlayMessage(Component.translatable("sursis.collector.chain").withStyle(ChatFormatting.DARK_PURPLE));
    }

    private void followTo(ServerPlayer player) {
        ServerLevel target = player.level();
        BlockPos pos = BailiffManager.findSpawnPos(target, player.blockPosition(), getRandom());
        teleport(new TeleportTransition(target, Vec3.atBottomCenterOf(pos), Vec3.ZERO, getYRot(), 0f, TeleportTransition.DO_NOTHING));
        player.sendSystemMessage(Component.translatable("sursis.collector.followed").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.2, getZ(), 30, 0.4, 0.8, 0.4, 0.02);
        playSound(SoundEvents.SOUL_ESCAPE.value(), 1.0f, 0.4f);
        discard();
    }

    /** Vaincu : une partie de la dette est effacée, mais le dossier de crédit en prend un coup. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel)) return;
        ServerPlayer player = debtorPlayer();
        if (player == null) return;
        int cut = Math.max(1, DebtManager.get(player).amount() * SursisConfig.COLLECTOR_DISCOUNT_PERCENT.getAsInt() / 100);
        player.sendSystemMessage(Component.translatable("sursis.collector.defeated", cut).withStyle(ChatFormatting.GOLD));
        DebtManager.forgive(player, cut);
        DebtManager.adjustCredit(player, DebtManager.CREDIT_COLLECTOR_KILLED);
        FateManager.recordCollectorDefeat(player);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        spawnAtLocation(level, new ItemStack(SursisRegistry.SOUL_SHARD.get(), 10));
        spawnAtLocation(level, new ItemStack(SursisRegistry.SEAL_BREAKER.get(), 2));
    }

    // ---------------------------------------------------------------- Barre de boss, visible du débiteur seulement

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (player.getUUID().equals(debtor)) bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    /**
     * Nécessaire pour changer de dimension : le jeu recrée l'entité à partir de ces données.
     * Le Recouvreur n'est pas sauvegardé avec le monde pour autant (voir shouldBeSaved).
     */
    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (debtor != null) output.store("debtor", UUIDUtil.CODEC, debtor);
        output.putInt("lifetime", lifetime);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        debtor = input.read("debtor", UUIDUtil.CODEC).orElse(null);
        lifetime = input.getIntOr("lifetime", 0);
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
