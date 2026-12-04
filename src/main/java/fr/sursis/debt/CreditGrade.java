package fr.sursis.debt;

import net.minecraft.network.chat.Component;

/**
 * Les mentions du dossier de crédit et leurs conséquences.
 *
 * @param loanFactor    multiplicateur du prix des prêts
 * @param extraDays     jours ajoutés (ou retirés) au délai de remboursement
 * @param queueSeconds  attente imposée au Guichet avant d'être reçu
 * @param auctionFactor multiplicateur des prix à la Salle des ventes
 */
public enum CreditGrade {
    EXEMPLARY("exemplary", 80, 0.75, 1, 0, 0.8, 0xFF55FF55),
    GOOD("good", 60, 0.9, 0, 0, 0.9, 0xFFA8E05F),
    AVERAGE("average", 40, 1.0, 0, 0, 1.0, 0xFFFFFF55),
    BAD("bad", 20, 1.25, -1, 15, 1.15, 0xFFFFAA00),
    EXECRABLE("execrable", 0, 1.5, -1, 40, 1.3, 0xFFFF5555);

    private final String key;
    private final int minScore;
    public final double loanFactor;
    public final int extraDays;
    public final int queueSeconds;
    public final double auctionFactor;
    public final int color;

    CreditGrade(String key, int minScore, double loanFactor, int extraDays, int queueSeconds, double auctionFactor, int color) {
        this.key = key;
        this.minScore = minScore;
        this.loanFactor = loanFactor;
        this.extraDays = extraDays;
        this.queueSeconds = queueSeconds;
        this.auctionFactor = auctionFactor;
        this.color = color;
    }

    public static CreditGrade of(int score) {
        for (CreditGrade grade : values()) {
            if (score >= grade.minScore) return grade;
        }
        return EXECRABLE;
    }

    public int minScore() {
        return minScore;
    }

    public Component label() {
        return Component.translatable("sursis.credit." + key);
    }

    /** Les bons payeurs ont droit à un prêt gratuit par semaine. */
    public boolean freeWeeklyLoan() {
        return this == EXEMPLARY;
    }
}
