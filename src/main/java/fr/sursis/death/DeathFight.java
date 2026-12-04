package fr.sursis.death;

import fr.sursis.Sursis;
import fr.sursis.debt.DebtManager;
import fr.sursis.fate.Ending;
import fr.sursis.fate.FateManager;
import fr.sursis.guichet.Forms;
import fr.sursis.guichet.GuichetBuilder;
import fr.sursis.guichet.GuichetManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * L'audience chez la Mort : demande au Greffier, combat dans le Bureau, victoire ou renvoi.
 * Un seul combat à la fois ; d'autres joueurs peuvent rejoindre celui qui est en cours.
 */
@EventBusSubscriber(modid = Sursis.MODID)
public final class DeathFight {
    public static final Identifier ACTION_AUDIENCE = id("death/audience");
    public static final Identifier ACTION_JOIN = id("death/join");
    private static final Identifier ACTION_CHALLENGE = id("death/challenge");
    private static final Identifier HOURGLASS_MODIFIER = id("death_hourglass");
    private static final int MAX_HOURGLASS_HEARTS = 5;
    private static final int GRACE_AFTER_VICTORY = 20 * 20;

    /** Après la victoire, les vainqueurs ont un moment pour ramasser le butin avant d'être raccompagnés. */
    private static long graceUntil = Long.MIN_VALUE;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Sursis.MODID, path);
    }

    // ---------------------------------------------------------------- Formulaires

    public static void handle(ServerPlayer player, Identifier action) {
        if (action.equals(ACTION_AUDIENCE)) showAudience(player);
        else if (action.equals(ACTION_CHALLENGE)) challenge(player);
        else if (action.equals(ACTION_JOIN)) join(player);
    }

    /** La Mort reçoit (ou non) le joueur. Son discours dépend de ce qu'elle sait de lui. */
    private static void showAudience(ServerPlayer player) {
        Ending ending = FateManager.ending(player);
        if (ending == Ending.REAPER) return;
        if (isOngoing(player.level().getServer())) {
            join(player);
            return;
        }
        if (!hasConvocation(player)) {
            player.sendSystemMessage(Component.translatable("sursis.audience.no_convocation").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            GuichetManager.openFinal(player);
            return;
        }
        String mood = switch (ending) {
            case SERVANT -> "servant";
            case REDEEMED -> "redeemed";
            default -> DebtManager.get(player).inDebt() ? "debtor" : "clean";
        };
        List<DialogBody> body = new ArrayList<>();
        body.add(Forms.text(Component.translatable("sursis.audience.speech." + mood, player.getDisplayName()).withStyle(ChatFormatting.ITALIC)));
        body.add(Forms.text(Component.translatable("sursis.audience.rules").withStyle(ChatFormatting.GRAY)));
        Forms.confirm(player, Component.translatable("sursis.audience.title"), body,
                Forms.button(Component.translatable("sursis.audience.challenge").withStyle(ChatFormatting.DARK_RED), null, ACTION_CHALLENGE),
                Forms.button(Component.translatable("sursis.audience.decline"), null, GuichetManager.ACTION_BACK));
    }

    /** Le combat commence : la Mort apparaît sur son trône, le challenger entre dans le Bureau. */
    private static void challenge(ServerPlayer player) {
        ServerLevel guichet = player.level();
        if (FateManager.ending(player) == Ending.REAPER || !hasConvocation(player)) return;
        if (isOngoing(guichet.getServer())) {
            join(player);
            return;
        }
        DeathOffice.ensureBuilt(guichet);
        DeathEntity death = SursisRegistry.DEATH.get().create(guichet, EntitySpawnReason.EVENT);
        if (death == null) return;
        death.snapTo(DeathOffice.THRONE.getX() + 0.5, DeathOffice.THRONE.getY(), DeathOffice.THRONE.getZ() + 0.5, 0f, 0f);
        death.prepare();
        guichet.addFreshEntity(death);

        enter(player);
        speak(List.of(player), "sursis.death.intro");
        FateManager.broadcast(guichet.getServer(), Component.translatable("sursis.death.broadcast_start", player.getDisplayName())
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }

    /** Rejoindre un combat déjà engagé (pas besoin de convocation : la porte est ouverte). */
    private static void join(ServerPlayer player) {
        if (FateManager.ending(player) == Ending.REAPER || !isOngoing(player.level().getServer())) return;
        enter(player);
        speak(participants(player.level()), "sursis.death.joined");
    }

    private static void enter(ServerPlayer player) {
        player.closeContainer();
        ServerLevel guichet = player.level();
        player.teleport(new TeleportTransition(guichet, Vec3.atBottomCenterOf(DeathOffice.ENTRY), Vec3.ZERO, 180f, 0f, TeleportTransition.DO_NOTHING));
        guichet.playSound(null, DeathOffice.ENTRY, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0f, 0.4f);
    }

    // ---------------------------------------------------------------- Déroulement

    public static boolean isOngoing(MinecraftServer server) {
        return findDeath(server) != null;
    }

    private static @Nullable DeathEntity findDeath(MinecraftServer server) {
        ServerLevel guichet = server.getLevel(GuichetManager.GUICHET);
        if (guichet == null) return null;
        for (DeathEntity death : guichet.getEntities(SursisRegistry.DEATH.get(), d -> d.isAlive())) return death;
        return null;
    }

    /** Les adversaires de la Mort : joueurs vivants, en survie ou aventure, présents dans le Bureau. */
    public static List<ServerPlayer> participants(ServerLevel guichet) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer player : guichet.players()) {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative() && DeathOffice.isInside(player)) list.add(player);
        }
        return list;
    }

    public static void speak(List<ServerPlayer> players, String key) {
        Component line = Component.translatable("sursis.death.says", Component.translatable(key))
                .withStyle(ChatFormatting.DARK_PURPLE);
        for (ServerPlayer player : players) player.sendSystemMessage(line);
    }

    /** Le sablier ronge un cœur de plus (jusqu'à cinq). Il est rendu à la fin du combat. */
    public static void drainHourglass(ServerPlayer player) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) return;
        AttributeModifier current = maxHealth.getModifier(HOURGLASS_MODIFIER);
        double hearts = current == null ? 0 : -current.amount() / 2.0;
        if (hearts >= MAX_HOURGLASS_HEARTS) return;
        maxHealth.removeModifier(HOURGLASS_MODIFIER);
        maxHealth.addTransientModifier(new AttributeModifier(HOURGLASS_MODIFIER, -2.0 * (hearts + 1), AttributeModifier.Operation.ADD_VALUE));
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        player.sendOverlayMessage(Component.translatable("sursis.death.hourglass", (int) hearts + 1).withStyle(ChatFormatting.RED));
    }

    private static void restoreHourglass(ServerPlayer player) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null && maxHealth.hasModifier(HOURGLASS_MODIFIER)) {
            maxHealth.removeModifier(HOURGLASS_MODIFIER);
            player.sendOverlayMessage(Component.translatable("sursis.death.hourglass_back").withStyle(ChatFormatting.GREEN));
        }
    }

    /** La Mort est vaincue : chaque adversaire présent prend sa part de la victoire. */
    static void victory(ServerLevel level, DeathEntity death) {
        List<ServerPlayer> winners = participants(level);
        speak(winners, "sursis.death.defeated");
        clearVexes(level, death);
        level.playSound(null, death.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.0f, 0.6f);
        graceUntil = level.getGameTime() + GRACE_AFTER_VICTORY;

        boolean convocationTaken = false;
        for (ServerPlayer winner : winners) {
            restoreHourglass(winner);
            // Une seule convocation est rendue à la Mort : celle du premier qui en porte une.
            if (!convocationTaken) convocationTaken = takeConvocation(winner);
            FateManager.crown(winner);
            FateManager.give(winner, new ItemStack(SursisRegistry.SOUL_SHARD.get(), 32));
            FateManager.give(winner, new ItemStack(Items.TOTEM_OF_UNDYING));
        }
    }

    /** Plus personne pour se battre : la Mort retourne à ses dossiers, le combat est perdu. */
    static void dismiss(ServerLevel level, DeathEntity death) {
        clearVexes(level, death);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, death.getX(), death.getY() + 1.5, death.getZ(), 40, 0.6, 1.2, 0.6, 0.02);
        death.discard();
        FateManager.broadcast(level.getServer(), Component.translatable("sursis.death.broadcast_lost").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }

    private static void clearVexes(ServerLevel level, DeathEntity death) {
        for (Vex vex : level.getEntitiesOfClass(Vex.class, new AABB(DeathOffice.CENTER).inflate(40), v -> v.getOwner() == death)) vex.discard();
    }

    // ---------------------------------------------------------------- Convocation

    private static boolean hasConvocation(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(SursisRegistry.CONVOCATION.get())) return true;
        }
        return false;
    }

    private static boolean takeConvocation(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(SursisRegistry.CONVOCATION.get())) {
                inventory.getItem(i).shrink(1);
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- Événements

    /**
     * Toutes les secondes : un joueur resté dans le Bureau sans combat (redémarrage, victoire passée)
     * est raccompagné au Guichet, et le sablier lui est rendu dès qu'il n'est plus dans l'arène.
     */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 7) return;
        boolean inside = GuichetManager.isInGuichet(player) && DeathOffice.isInside(player);
        if (!inside || !isOngoing(player.level().getServer())) restoreHourglass(player);
        if (inside && !isOngoing(player.level().getServer()) && player.level().getGameTime() > graceUntil) {
            player.teleport(new TeleportTransition(player.level(), Vec3.atBottomCenterOf(GuichetBuilder.ARRIVAL), Vec3.ZERO, 180f, 0f,
                    TeleportTransition.DO_NOTHING));
            player.sendSystemMessage(Component.translatable("sursis.death.escorted").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    /** Un adversaire tombe : la Mort ne se prive pas d'un commentaire. */
    @SubscribeEvent
    static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!GuichetManager.isInGuichet(player) || !DeathOffice.isInside(player)) return;
        restoreHourglass(player);
        List<ServerPlayer> others = new ArrayList<>(participants(player.level()));
        others.remove(player);
        others.add(player);
        speak(others, "sursis.death.taunt");
    }

    private DeathFight() {}
}
