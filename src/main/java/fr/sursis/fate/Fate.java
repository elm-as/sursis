package fr.sursis.fate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Le destin du joueur face à la Mort.
 *
 * @param ending           la fin obtenue (NONE tant que le contrat court)
 * @param collectorDefeats nombre de fois où le joueur a vaincu le Recouvreur (trois victoires valent une convocation)
 * @param shifts           pour un huissier : nombre de services effectués (un par mort)
 */
public record Fate(Ending ending, int collectorDefeats, int shifts) {
    public static final Fate NONE = new Fate(Ending.NONE, 0, 0);

    public static final MapCodec<Fate> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ending.CODEC.optionalFieldOf("ending", Ending.NONE).forGetter(Fate::ending),
            Codec.INT.optionalFieldOf("collector_defeats", 0).forGetter(Fate::collectorDefeats),
            Codec.INT.optionalFieldOf("shifts", 0).forGetter(Fate::shifts)
    ).apply(i, Fate::new));

    public Fate withEnding(Ending newEnding) {
        return new Fate(newEnding, collectorDefeats, shifts);
    }

    public Fate withCollectorDefeat() {
        return new Fate(ending, collectorDefeats + 1, shifts);
    }

    public Fate withShift() {
        return new Fate(ending, collectorDefeats, shifts + 1);
    }
}
