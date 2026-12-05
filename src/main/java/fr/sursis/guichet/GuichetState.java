package fr.sursis.guichet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;

import java.util.Optional;

/**
 * Ce que le Guichet sait du joueur, en dehors de la dette elle-même.
 *
 * @param returnPos   où renvoyer le joueur quand il quitte le Guichet
 * @param summonDue   le joueur doit être convoqué au Guichet au prochain tick (après une mort)
 * @param questTarget lieu où se cache l'âme fugitive du service en cours
 * @param questSpawned l'âme fugitive est déjà apparue à cet endroit
 * @param queueUntil   tick de jeu jusqu'auquel le joueur fait la queue au Guichet (mauvais dossier)
 * @param contractPending le contrat de prêt n'est pas encore signé : impossible de quitter le Guichet
 */
public record GuichetState(Optional<GlobalPos> returnPos, boolean summonDue, Optional<GlobalPos> questTarget, boolean questSpawned, long queueUntil,
                           boolean contractPending) {
    public static final GuichetState EMPTY = new GuichetState(Optional.empty(), false, Optional.empty(), false, 0L, false);

    public static final MapCodec<GuichetState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GlobalPos.CODEC.optionalFieldOf("return").forGetter(GuichetState::returnPos),
            Codec.BOOL.optionalFieldOf("summon_due", false).forGetter(GuichetState::summonDue),
            GlobalPos.CODEC.optionalFieldOf("quest_target").forGetter(GuichetState::questTarget),
            Codec.BOOL.optionalFieldOf("quest_spawned", false).forGetter(GuichetState::questSpawned),
            Codec.LONG.optionalFieldOf("queue_until", 0L).forGetter(GuichetState::queueUntil),
            Codec.BOOL.optionalFieldOf("contract_pending", false).forGetter(GuichetState::contractPending)
    ).apply(i, GuichetState::new));

    public boolean hasQuest() {
        return questTarget.isPresent();
    }

    public GuichetState withReturn(Optional<GlobalPos> pos) {
        return new GuichetState(pos, summonDue, questTarget, questSpawned, queueUntil, contractPending);
    }

    public GuichetState withSummonDue(boolean due) {
        return new GuichetState(returnPos, due, questTarget, questSpawned, queueUntil, contractPending);
    }

    public GuichetState withQuest(Optional<GlobalPos> target, boolean spawned) {
        return new GuichetState(returnPos, summonDue, target, spawned, queueUntil, contractPending);
    }

    public GuichetState withContractPending(boolean pending) {
        return new GuichetState(returnPos, summonDue, questTarget, questSpawned, queueUntil, pending);
    }

    public GuichetState withQueueUntil(long time) {
        return new GuichetState(returnPos, summonDue, questTarget, questSpawned, time, contractPending);
    }
}
