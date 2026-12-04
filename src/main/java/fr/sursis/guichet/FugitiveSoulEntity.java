package fr.sursis.guichet;

import fr.sursis.registry.SursisRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Une âme qui a fui sa dette. Rapide, peureuse, fragile.
 * La capturer (la tuer) accomplit le service rendu au Guichet par son chasseur.
 */
public class FugitiveSoulEntity extends PathfinderMob {
    private @Nullable UUID hunter;

    public FugitiveSoulEntity(EntityType<? extends FugitiveSoulEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 12.0f, 1.0, 1.35));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    public void setHunter(UUID hunter) {
        this.hunter = hunter;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && tickCount % 4 == 0) {
            level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 1, 0.25, 0.4, 0.25, 0.01);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (hunter != null && level() instanceof ServerLevel level) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(hunter);
            // Seule une capture par un joueur compte ; une âme noyée ou brûlée se reforme dans sa cachette.
            if (source.getEntity() instanceof Player) GuichetManager.completeService(level.getServer(), hunter, player);
            else GuichetManager.soulEscaped(player);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if (killedByPlayer) spawnAtLocation(level, new ItemStack(SursisRegistry.SOUL_SHARD.get(), 3));
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (hunter != null) output.store("hunter", UUIDUtil.CODEC, hunter);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        hunter = input.read("hunter", UUIDUtil.CODEC).orElse(null);
    }
}
