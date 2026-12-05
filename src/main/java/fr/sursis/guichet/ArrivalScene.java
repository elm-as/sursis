package fr.sursis.guichet;

import fr.sursis.debt.DebtManager;
import fr.sursis.debt.SoulDebt;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * L'arrivée au Guichet après une mort : écran noir, titre, le Greffier explique la situation,
 * puis le contrat de prêt s'ouvre. Tant qu'il n'est pas signé, impossible de bouger ni de repartir.
 */
public final class ArrivalScene {
    public static final Identifier ACTION_SIGN_CONTRACT = Forms.id("contract/sign");
    private static final Identifier FREEZE = Forms.id("arrival_freeze");

    /** Un moment de la scène : au tick {@code at}, le Greffier dit {@code line} (ou rien). */
    private record Beat(int at, String line, boolean stamp) {}

    private static final List<Beat> FIRST = List.of(
            new Beat(70, "sursis.arrival.first.1", false),
            new Beat(130, "sursis.arrival.first.2", false),
            new Beat(200, "sursis.arrival.first.3", false),
            new Beat(270, "sursis.arrival.first.4", false),
            new Beat(340, "sursis.arrival.first.5", true));
    private static final int FIRST_END = 380;

    private static final List<Beat> AGAIN = List.of(
            new Beat(60, "sursis.arrival.again.1", true));
    private static final int AGAIN_END = 100;

    /** Reprise après une déconnexion : on rouvre simplement le contrat. */
    private static final int RESUME_END = 40;

    private record Scene(List<Beat> beats, int end, boolean first) {}

    private static final Map<UUID, Scene> SCENES = new HashMap<>();
    private static final Map<UUID, Integer> TICKS = new HashMap<>();

    /** Lance la scène d'arrivée pour un joueur qui vient de contracter un prêt. */
    public static void start(ServerPlayer player, boolean first) {
        GuichetManager.setState(player, GuichetManager.state(player).withContractPending(true));
        begin(player, first ? new Scene(FIRST, FIRST_END, true) : new Scene(AGAIN, AGAIN_END, false));

        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false, false));
        player.connection.send(new ClientboundSetTitlesAnimationPacket(20, first ? 70 : 50, 20));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("sursis.arrival.title").withStyle(ChatFormatting.DARK_RED)));
        SoulDebt debt = DebtManager.get(player);
        player.connection.send(new ClientboundSetSubtitleTextPacket(first
                ? Component.translatable("sursis.arrival.subtitle.first").withStyle(ChatFormatting.GRAY)
                : Component.translatable("sursis.arrival.subtitle.again", debt.deaths(), debt.amount()).withStyle(ChatFormatting.GRAY)));
        sound(player, SoundEvents.SOUL_ESCAPE.value(), 0.5f);
    }

    /** Le joueur s'est reconnecté sans avoir signé : on lui remet le contrat sous le nez. */
    public static void resume(ServerPlayer player) {
        begin(player, new Scene(List.of(), RESUME_END, false));
    }

    private static void begin(ServerPlayer player, Scene scene) {
        SCENES.put(player.getUUID(), scene);
        TICKS.put(player.getUUID(), 0);
        freeze(player, true);
    }

    public static boolean isPlaying(ServerPlayer player) {
        return SCENES.containsKey(player.getUUID());
    }

    public static void tick(ServerPlayer player) {
        Scene scene = SCENES.get(player.getUUID());
        if (scene == null) return;
        if (!GuichetManager.isInGuichet(player)) {
            stop(player);
            return;
        }
        int t = TICKS.merge(player.getUUID(), 1, Integer::sum);
        for (Beat beat : scene.beats()) {
            if (beat.at() != t) continue;
            SoulDebt debt = DebtManager.get(player);
            say(player, Component.translatable(beat.line(), player.getDisplayName(), debt.amount(),
                    DebtManager.formatTime(Math.max(0, debt.deadline() - DebtManager.now(player)))));
            if (beat.stamp()) GuichetManager.stampNear(player);
        }
        if (t >= scene.end()) {
            stop(player);
            openContract(player, scene.first());
        }
    }

    public static void stop(ServerPlayer player) {
        SCENES.remove(player.getUUID());
        TICKS.remove(player.getUUID());
        freeze(player, false);
    }

    // ---------------------------------------------------------------- Le contrat

    /** Le contrat de prêt. Il ne se ferme qu'en signant. */
    public static void openContract(ServerPlayer player, boolean detailed) {
        SoulDebt debt = DebtManager.get(player);
        Component left = DebtManager.formatTime(Math.max(0, debt.deadline() - DebtManager.now(player)));
        List<DialogBody> body = new ArrayList<>();
        body.add(Forms.text(Component.translatable("sursis.contract.header", debt.deaths()).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)));
        body.add(Forms.text(Component.translatable("sursis.contract.terms", debt.amount(), left)));
        if (detailed) {
            body.add(Forms.text(Component.translatable("sursis.contract.pay").withStyle(ChatFormatting.AQUA)));
            body.add(Forms.text(Component.translatable("sursis.contract.late").withStyle(ChatFormatting.RED)));
            body.add(Forms.text(Component.translatable("sursis.contract.record").withStyle(ChatFormatting.GRAY)));
            body.add(Forms.text(Component.translatable("sursis.contract.desk").withStyle(ChatFormatting.GRAY)));
        } else {
            body.add(Forms.text(Component.translatable("sursis.contract.reminder").withStyle(ChatFormatting.GRAY)));
        }
        Forms.mandatory(player, Component.translatable("sursis.contract.title"), body,
                Forms.button(Component.translatable("sursis.contract.sign").withStyle(ChatFormatting.DARK_PURPLE),
                        Component.translatable("sursis.contract.sign.tip"), ACTION_SIGN_CONTRACT));
    }

    /** Le joueur signe : il peut maintenant traiter avec le Greffier, et repartir. */
    public static void sign(ServerPlayer player) {
        if (!GuichetManager.state(player).contractPending()) return;
        GuichetManager.setState(player, GuichetManager.state(player).withContractPending(false));
        GuichetManager.stampNear(player);
        sound(player, SoundEvents.BOOK_PUT, 0.8f);
        player.sendSystemMessage(Component.translatable("sursis.contract.signed").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        GuichetManager.openDesk(player);
    }

    // ---------------------------------------------------------------- Outils

    private static void say(ServerPlayer player, Component line) {
        MutableComponent text = Component.translatable("sursis.arrival.clerk").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" ").append(line).withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
        player.sendSystemMessage(text);
        sound(player, SoundEvents.BOOK_PAGE_TURN, 1.0f);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.NEUTRAL, 1.0f, pitch);
    }

    /** Immobilise le joueur (il peut encore regarder autour de lui). Le modificateur n'est jamais sauvegardé. */
    private static void freeze(ServerPlayer player, boolean on) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        var jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (speed == null || jump == null) return;
        speed.removeModifier(FREEZE);
        jump.removeModifier(FREEZE);
        if (on) {
            AttributeModifier stop = new AttributeModifier(FREEZE, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            speed.addTransientModifier(stop);
            jump.addTransientModifier(stop);
        }
    }

    private ArrivalScene() {}
}
