package fr.sursis.client.dev;

import fr.sursis.Sursis;
import fr.sursis.bailiff.BailiffEntity;
import fr.sursis.collector.CollectorEntity;
import fr.sursis.death.DeathEntity;
import fr.sursis.debt.DebtManager;
import fr.sursis.death.DeathFight;
import fr.sursis.death.DeathOffice;
import fr.sursis.fate.FateManager;
import fr.sursis.guichet.ArrivalScene;
import fr.sursis.guichet.ClerkEntity;
import fr.sursis.guichet.GuichetManager;
import net.minecraft.world.item.ItemStack;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Visite guidée, réservée au développement (tâche Gradle runTour, propriété -Dsursis.tour=true).
 * Pose chaque créature du mod sur une scène en altitude, la photographie sous plusieurs angles,
 * en action et de nuit, puis ferme le jeu. Les captures arrivent dans run/screenshots.
 */
public final class SursisTour {
    private static final int STAGE_Y = 260;
    private static final BlockPos SUBJECT = new BlockPos(0, STAGE_Y, 0);

    private record Step(int delay, @Nullable Consumer<ServerLevel> server, @Nullable String shot) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static int index = -1;
    private static int countdown = 200; // laisse le monde finir de charger
    private static @Nullable Mob subject;
    private static int walkTicks;
    private static float walkDir = 1f;
    private static volatile boolean showHud;

    public static void enable() {
        Sursis.LOGGER.info("[Visite] Visite guidée activée");
        NeoForge.EVENT_BUS.addListener(SursisTour::onTick);
    }

    // ---------------------------------------------------------------- Le programme

    private static void plan() {
        step(0, SursisTour::setupStage, null);

        subject("bailiff", SursisRegistry.BAILIFF.get(), 2.6, 12f);
        step(3, level -> subject.swing(InteractionHand.MAIN_HAND), "bailiff_stamp");
        step(14, level -> ((BailiffEntity) subject).leave(400), "bailiff_bow");
        walk("bailiff");

        subject("clerk", SursisRegistry.CLERK.get(), 2.4, 14f);
        step(6, level -> ((ClerkEntity) subject).stamp(), "clerk_stamp");

        subject("collector", SursisRegistry.COLLECTOR.get(), 4.2, 0f);
        step(7, level -> level.broadcastEntityEvent(subject, (byte) 101), "collector_chain");
        step(3, level -> subject.swing(InteractionHand.MAIN_HAND), "collector_attack");
        walk("collector");

        subject("fugitive_soul", SursisRegistry.FUGITIVE_SOUL.get(), 2.6, 12f);
        walk("fugitive_soul");

        subject("death", SursisRegistry.DEATH.get(), 5.5, -14f);
        step(3, level -> subject.swing(InteractionHand.MAIN_HAND), "death_attack");
        step(10, level -> level.broadcastEntityEvent(subject, (byte) 100), "death_cast");
        step(10, level -> ((DeathEntity) subject).forcePhase(3), "death_fury");

        // De nuit : les yeux et la lanterne doivent briller.
        step(5, level -> command(level, "time set 18000"), null);
        subject("bailiff", SursisRegistry.BAILIFF.get(), 2.6, 12f, "night_");
        subject("collector", SursisRegistry.COLLECTOR.get(), 4.2, 0f, "night_");
        subject("fugitive_soul", SursisRegistry.FUGITIVE_SOUL.get(), 2.6, 12f, "night_");
        subject("death", SursisRegistry.DEATH.get(), 5.5, -14f, "night_");
        step(5, level -> clear(), null);

        // Le Guichet : arrivée, comptoir, porte scellée, formulaires, puis le Bureau de la Mort.
        step(60, level -> GuichetManager.summon(firstPlayer(level)), "guichet_arrival");

        // Scène d'arrivée après une mort : titre, paroles du Greffier, contrat obligatoire, puis comptoir.
        step(5, level -> {
            showHud = true;
            ArrivalScene.start(firstPlayer(level), true);
        }, null);
        step(40, null, "arrival_title");
        step(200, level -> GuichetManager.openDesk(firstPlayer(level)), "arrival_clerk_talk");
        step(160, null, "arrival_contract");
        step(30, level -> ArrivalScene.sign(firstPlayer(level)), "arrival_desk_after_sign");
        step(5, level -> showHud = false, null);
        step(20, level -> look(level, new BlockPos(0, 64, -1), 180f, 10f), "guichet_desk");
        step(30, level -> GuichetManager.openDesk(firstPlayer(level)), "dialog_desk");
        step(30, level -> fr.sursis.item.LedgerItem.openRecord(firstPlayer(level)), "dialog_ledger");
        step(20, level -> look(level, new BlockPos(0, 64, -6), 180f, 0f), "guichet_door");
        step(30, level -> DeathFight.handle(firstPlayer(level), DeathFight.ACTION_AUDIENCE), "dialog_audience_refused");
        step(30, level -> {
            ServerPlayer player = firstPlayer(level);
            FateManager.give(player, new ItemStack(SursisRegistry.CONVOCATION.get()));
            DeathFight.handle(player, DeathFight.ACTION_AUDIENCE);
        }, "dialog_audience");
        step(60, level -> DeathFight.handle(firstPlayer(level), DeathFight.id("death/challenge")), "office_entry");
        step(20, level -> look(level, DeathOffice.ENTRY.above(3), 180f, 15f), "office_overview");
        step(40, level -> look(level, DeathOffice.CENTER.south(4), 180f, -5f), "office_death");
    }

    /** Place la caméra dans la dimension où se trouve le joueur. */
    private static void look(ServerLevel ignored, BlockPos pos, float yaw, float pitch) {
        ServerPlayer player = firstPlayer(ignored);
        player.teleportTo((ServerLevel) player.level(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, java.util.Set.of(), yaw, pitch, true);
    }

    private static void step(int wait, @Nullable Consumer<ServerLevel> server, @Nullable String shot) {
        STEPS.add(new Step(wait, server, shot));
    }

    private static void subject(String name, EntityType<? extends Mob> type, double distance, float pitch) {
        subject(name, type, distance, pitch, "");
    }

    /** Fait apparaître la créature face à la caméra, puis la photographie de face et de profil. */
    private static void subject(String name, EntityType<? extends Mob> type, double distance, float pitch, String prefix) {
        step(40, level -> {
            clear();
            Mob mob = type.create(level, EntitySpawnReason.COMMAND);
            if (mob == null) return;
            mob.snapTo(SUBJECT.getX() + 0.5, SUBJECT.getY(), SUBJECT.getZ() + 0.5, 0f, 0f);
            mob.setNoAi(true);
            mob.setYHeadRot(0f);
            mob.setYBodyRot(0f);
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            if (mob instanceof BailiffEntity bailiff) bailiff.assignTo(player);
            if (mob instanceof CollectorEntity collector) collector.assignTo(player);
            if (mob instanceof DeathEntity death) death.prepare();
            level.addFreshEntity(mob);
            subject = mob;
            placeCamera(player, distance, pitch);
        }, prefix + name + "_front");
        step(15, level -> sideCamera(level, distance, pitch), prefix.isEmpty() ? name + "_side" : null);
        step(5, level -> placeCamera(firstPlayer(level), distance, pitch), null);
    }

    /** Fait marcher la créature de profil pour voir l'animation de marche. */
    private static void walk(String name) {
        step(25, level -> {
            walkTicks = 40;
            walkDir = 1f;
        }, name + "_walk");
        step(20, level -> walkTicks = 0, null);
    }

    // ---------------------------------------------------------------- Exécution

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        var screen = mc.gui.screen();
        if (mc.player == null || server == null) return;
        mc.options.pauseOnLostFocus = false; // la visite continue même si la fenêtre perd le focus
        if (screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.gui.setScreen(null);
        if (screen != null && !(screen instanceof net.minecraft.client.gui.screens.dialog.DialogScreen<?>)) return;
        // Le programme est préparé ici : au chargement du mod, les créatures ne sont pas encore enregistrées.
        if (STEPS.isEmpty()) plan();
        if (mc.gui.hud.isHidden() == showHud) mc.gui.hud.toggle();

        if (walkTicks > 0 && subject != null) {
            walkTicks--;
            Mob mob = subject;
            server.execute(() -> {
                double x = mob.getX() + 0.1 * walkDir;
                if (Math.abs(x - SUBJECT.getX()) > 2) walkDir = -walkDir;
                mob.setYRot(walkDir > 0 ? -90f : 90f);
                mob.setYBodyRot(mob.getYRot());
                mob.setYHeadRot(mob.getYRot());
                mob.setPos(x, mob.getY(), mob.getZ());
            });
        }

        if (--countdown > 0) return;
        if (index >= 0 && STEPS.get(index).shot() != null) {
            String file = "sursis_" + STEPS.get(index).shot() + ".png";
            Screenshot.grab(mc.gameDirectory, file, mc.gameRenderer.mainRenderTarget(), 1, message -> {});
            Sursis.LOGGER.info("[Visite] Capture {}", file);
        }
        index++;
        if (screen != null) mc.gui.setScreen(null); // ferme le formulaire photographié
        if (index >= STEPS.size()) {
            Sursis.LOGGER.info("[Visite] Terminée");
            NeoForge.EVENT_BUS.unregister(SursisTour.class);
            countdown = Integer.MAX_VALUE;
            mc.stop();
            return;
        }
        Step step = STEPS.get(index);
        countdown = Math.max(1, step.delay());
        if (step.server() != null) {
            ServerLevel level = server.overworld();
            server.execute(() -> step.server().accept(level));
        }
    }

    // ---------------------------------------------------------------- La scène

    private static void setupStage(ServerLevel level) {
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 14; z++) {
                level.setBlockAndUpdate(new BlockPos(x, STAGE_Y - 1, z), (x + z) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState());
            }
        }
        sweepStage(level);
        command(level, "time set 6000");
        level.getServer().setWeatherParameters(6000, 0, false, false);
        ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        // Une dette factice : sans elle, l'huissier repartirait aussitôt.
        DebtManager.set(player, DebtManager.get(player).withAmount(50).withDeadline(DebtManager.now(player) + 30 * DebtManager.TICKS_PER_DAY));
        placeCamera(player, 6.0, 8f);
    }

    private static void placeCamera(ServerPlayer player, double distance, float pitch) {
        player.teleportTo((ServerLevel) player.level(), SUBJECT.getX() + 0.5, STAGE_Y, SUBJECT.getZ() + 0.5 + distance,
                java.util.Set.of(), 180f, pitch, true);
    }

    /** Caméra sur le côté droit de la créature, tournée vers elle. */
    private static void sideCamera(ServerLevel level, double distance, float pitch) {
        firstPlayer(level).teleportTo(level, SUBJECT.getX() + 0.5 + distance, STAGE_Y, SUBJECT.getZ() + 0.5,
                java.util.Set.of(), 90f, pitch, true);
    }

    private static ServerPlayer firstPlayer(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Retire les créatures restées d'un lancement précédent. */
    private static void sweepStage(ServerLevel level) {
        var box = new net.minecraft.world.phys.AABB(SUBJECT).inflate(24);
        for (var mob : level.getEntitiesOfClass(Mob.class, box)) mob.discard();
    }

    private static void command(ServerLevel level, String command) {
        MinecraftServer server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void clear() {
        if (subject != null && subject.level() instanceof ServerLevel level) sweepStage(level);
        subject = null;
    }

    private SursisTour() {}
}
