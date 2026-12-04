package fr.sursis;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SursisConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue BASE_LOAN = BUILDER
            .comment("Âmes demandées pour le premier prêt de vie")
            .defineInRange("baseLoan", 10, 1, 10_000);

    public static final ModConfigSpec.IntValue LOAN_INCREASE = BUILDER
            .comment("Âmes ajoutées au prix du prêt pour chaque mort précédente")
            .defineInRange("loanIncrease", 5, 0, 10_000);

    public static final ModConfigSpec.IntValue DAYS_TO_PAY = BUILDER
            .comment("Délai de remboursement, en jours Minecraft")
            .defineInRange("daysToPay", 3, 1, 365);

    public static final ModConfigSpec.IntValue REMINDER_PENALTY_PERCENT = BUILDER
            .comment("Pénalité (en %) ajoutée à chaque relance quand l'échéance est dépassée")
            .defineInRange("reminderPenaltyPercent", 10, 0, 1000);

    public static final ModConfigSpec.IntValue GRACE_DAYS = BUILDER
            .comment("Délai de grâce accordé après chaque relance, en jours Minecraft")
            .defineInRange("graceDays", 1, 1, 365);

    public static final ModConfigSpec.DoubleValue SHARD_DROP_CHANCE = BUILDER
            .comment("Probabilité qu'un monstre tué par un joueur lâche un éclat d'âme")
            .defineInRange("shardDropChance", 0.6, 0.0, 1.0);

    public static final ModConfigSpec.IntValue BAILIFFS_FROM_REMINDER = BUILDER
            .comment("À partir de quelle relance les huissiers sont envoyés")
            .defineInRange("bailiffsFromReminder", 2, 1, 100);

    public static final ModConfigSpec.IntValue SEIZURES_PER_VISIT = BUILDER
            .comment("Nombre d'objets saisis par chaque huissier avant de repartir")
            .defineInRange("seizuresPerVisit", 2, 1, 64);

    public static final ModConfigSpec.IntValue OUTRAGE_PENALTY = BUILDER
            .comment("Âmes ajoutées à la dette pour avoir tué un huissier (outrage à agent)")
            .defineInRange("outragePenalty", 15, 0, 10_000);

    public static final ModConfigSpec.BooleanValue SUMMON_ON_DEATH = BUILDER
            .comment("Envoyer le joueur au Guichet des Trépassés après chaque mort")
            .define("summonOnDeath", true);

    public static final ModConfigSpec.IntValue HEART_EXTENSION_DAYS = BUILDER
            .comment("Jours de délai gagnés en mettant un cœur en gage")
            .defineInRange("heartExtensionDays", 3, 1, 365);

    public static final ModConfigSpec.IntValue MAX_PLEDGED_HEARTS = BUILDER
            .comment("Nombre maximum de cœurs en gage en même temps")
            .defineInRange("maxPledgedHearts", 3, 0, 9);

    public static final ModConfigSpec.IntValue MEMORY_LEVELS = BUILDER
            .comment("Niveaux d'expérience cédés pour un rachat de souvenirs")
            .defineInRange("memoryLevels", 10, 1, 1000);

    public static final ModConfigSpec.IntValue MEMORY_DISCOUNT_PERCENT = BUILDER
            .comment("Remise sur la dette (en %) contre des souvenirs")
            .defineInRange("memoryDiscountPercent", 25, 1, 100);

    public static final ModConfigSpec.IntValue SERVICE_DISCOUNT_PERCENT = BUILDER
            .comment("Remise sur la dette (en %) pour la capture d'une âme fugitive")
            .defineInRange("serviceDiscountPercent", 50, 1, 100);

    public static final ModConfigSpec.IntValue SERVICE_MIN_DISTANCE = BUILDER
            .comment("Distance minimale de la cachette d'une âme fugitive, en blocs")
            .defineInRange("serviceMinDistance", 150, 32, 10_000);

    public static final ModConfigSpec.IntValue SERVICE_MAX_DISTANCE = BUILDER
            .comment("Distance maximale de la cachette d'une âme fugitive, en blocs")
            .defineInRange("serviceMaxDistance", 300, 33, 20_000);

    public static final ModConfigSpec.IntValue COLLECTOR_FROM_REMINDER = BUILDER
            .comment("À partir de quelle relance le Recouvreur est envoyé")
            .defineInRange("collectorFromReminder", 4, 1, 100);

    public static final ModConfigSpec.IntValue COLLECTOR_DISCOUNT_PERCENT = BUILDER
            .comment("Part de la dette effacée (en %) quand le Recouvreur est vaincu")
            .defineInRange("collectorDiscountPercent", 30, 0, 100);

    public static final ModConfigSpec.IntValue FINAL_RELEASE_COST = BUILDER
            .comment("Âmes à verser pour la Quittance finale (fin « Rachat »)")
            .defineInRange("finalReleaseCost", 300, 1, 100_000);

    public static final ModConfigSpec.IntValue SERVITUDE_MIN_DEBT = BUILDER
            .comment("Dette minimale pour pouvoir signer le contrat perpétuel (fin « Servitude »)")
            .defineInRange("servitudeMinDebt", 200, 1, 100_000);

    public static final ModConfigSpec.IntValue SERVANT_SHIFT_SECONDS = BUILDER
            .comment("Durée du service au Guichet imposée à un huissier après chacune de ses morts, en secondes")
            .defineInRange("servantShiftSeconds", 60, 0, 3600);

    public static final ModConfigSpec.IntValue SERVANT_COMMISSION = BUILDER
            .comment("Éclats versés à chaque huissier (fin « Servitude ») en ligne quand un autre joueur subit une saisie")
            .defineInRange("servantCommission", 2, 0, 64);

    public static final ModConfigSpec.IntValue REAPER_SHARE_PERCENT = BUILDER
            .comment("Part (en %) des remboursements des autres joueurs reversée aux Faucheurs (fin « Usurpation ») en ligne")
            .defineInRange("reaperSharePercent", 10, 0, 100);

    public static final ModConfigSpec.IntValue CONVOCATION_DEFEATS = BUILDER
            .comment("Victoires contre le Recouvreur nécessaires pour obtenir une convocation chez la Mort")
            .defineInRange("convocationDefeats", 3, 1, 100);

    public static final ModConfigSpec.IntValue DEATH_HEALTH = BUILDER
            .comment("Points de vie de la Mort pour un seul adversaire")
            .defineInRange("deathHealth", 300, 50, 10_000);

    public static final ModConfigSpec.IntValue DEATH_HEALTH_PER_PLAYER = BUILDER
            .comment("Points de vie ajoutés à la Mort pour chaque adversaire supplémentaire")
            .defineInRange("deathHealthPerPlayer", 150, 0, 10_000);

    static final ModConfigSpec SPEC = BUILDER.build();

    private SursisConfig() {}
}
