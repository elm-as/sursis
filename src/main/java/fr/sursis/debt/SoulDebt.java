package fr.sursis.debt;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Ce que le joueur doit à la Mort.
 *
 * @param amount        nombre d'âmes encore dues
 * @param deadline      tick de jeu (game time) de l'échéance, ou -1 s'il n'y a pas de dette
 * @param deaths        nombre total de prêts contractés (sert au calcul des intérêts)
 * @param reminders     nombre de relances déjà envoyées pour la dette en cours
 * @param pledgedHearts cœurs laissés en gage au Guichet, rendus au remboursement
 * @param credit        note du dossier de crédit, de 0 (exécrable) à 100 (exemplaire)
 * @param lastFreeLoan  tick de jeu du dernier prêt gratuit accordé aux bons payeurs
 */
public record SoulDebt(int amount, long deadline, int deaths, int reminders, int pledgedHearts, int credit, long lastFreeLoan) {
    public static final int DEFAULT_CREDIT = 50;
    public static final SoulDebt NONE = new SoulDebt(0, -1L, 0, 0, 0, DEFAULT_CREDIT, Long.MIN_VALUE / 2);

    public static final MapCodec<SoulDebt> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("amount").forGetter(SoulDebt::amount),
            Codec.LONG.fieldOf("deadline").forGetter(SoulDebt::deadline),
            Codec.INT.fieldOf("deaths").forGetter(SoulDebt::deaths),
            Codec.INT.fieldOf("reminders").forGetter(SoulDebt::reminders),
            Codec.INT.optionalFieldOf("pledged_hearts", 0).forGetter(SoulDebt::pledgedHearts),
            Codec.INT.optionalFieldOf("credit", DEFAULT_CREDIT).forGetter(SoulDebt::credit),
            Codec.LONG.optionalFieldOf("last_free_loan", Long.MIN_VALUE / 2).forGetter(SoulDebt::lastFreeLoan)
    ).apply(i, SoulDebt::new));

    public static final StreamCodec<ByteBuf, SoulDebt> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SoulDebt::amount,
            ByteBufCodecs.VAR_LONG, SoulDebt::deadline,
            ByteBufCodecs.VAR_INT, SoulDebt::deaths,
            ByteBufCodecs.VAR_INT, SoulDebt::reminders,
            ByteBufCodecs.VAR_INT, SoulDebt::pledgedHearts,
            ByteBufCodecs.VAR_INT, SoulDebt::credit,
            ByteBufCodecs.VAR_LONG, SoulDebt::lastFreeLoan,
            SoulDebt::new);

    public boolean inDebt() {
        return amount > 0;
    }

    public boolean isOverdue(long gameTime) {
        return inDebt() && gameTime > deadline;
    }

    /** Nouveau prêt : la dette augmente, l'échéance n'est fixée que s'il n'y en avait pas. */
    public SoulDebt borrow(int cost, long newDeadline) {
        return new SoulDebt(amount + cost, inDebt() ? deadline : newDeadline, deaths + 1, reminders, pledgedHearts, credit, lastFreeLoan);
    }

    /** Amende (outrage à agent…) : comme un prêt, mais sans compter une mort de plus. */
    public SoulDebt penalize(int penalty, long newDeadline) {
        return new SoulDebt(amount + penalty, inDebt() ? deadline : newDeadline, deaths, reminders, pledgedHearts, credit, lastFreeLoan);
    }

    /** Paiement partiel ou total. Une dette soldée remet l'échéance, les relances et les gages à zéro. */
    public SoulDebt pay(int souls) {
        int left = Math.max(0, amount - souls);
        return left == 0 ? cleared() : new SoulDebt(left, deadline, deaths, reminders, pledgedHearts, credit, lastFreeLoan);
    }

    /** Dossier soldé : on ne garde que l'historique des morts. */
    public SoulDebt cleared() {
        return new SoulDebt(0, -1L, deaths, 0, 0, credit, lastFreeLoan);
    }

    /** Relance : pénalité sur le montant et délai de grâce. */
    public SoulDebt remind(int penalty, long newDeadline) {
        return new SoulDebt(amount + penalty, newDeadline, deaths, reminders + 1, pledgedHearts, credit, lastFreeLoan);
    }

    /** Un cœur mis en gage repousse l'échéance. */
    public SoulDebt pledgeHeart(long extraTicks) {
        return new SoulDebt(amount, deadline + extraTicks, deaths, reminders, pledgedHearts + 1, credit, lastFreeLoan);
    }

    public SoulDebt withAmount(int newAmount) {
        return new SoulDebt(newAmount, deadline, deaths, reminders, pledgedHearts, credit, lastFreeLoan);
    }

    public SoulDebt withDeadline(long newDeadline) {
        return new SoulDebt(amount, newDeadline, deaths, reminders, pledgedHearts, credit, lastFreeLoan);
    }

    /** Ajuste la note de crédit, bornée entre 0 et 100. */
    public SoulDebt adjustCredit(int delta) {
        return new SoulDebt(amount, deadline, deaths, reminders, pledgedHearts, Math.clamp(credit + delta, 0, 100), lastFreeLoan);
    }

    public SoulDebt withLastFreeLoan(long time) {
        return new SoulDebt(amount, deadline, deaths, reminders, pledgedHearts, credit, time);
    }

    public CreditGrade grade() {
        return CreditGrade.of(credit);
    }
}
