package fr.sursis.debt;

import fr.sursis.Sursis;
import fr.sursis.SursisConfig;
import fr.sursis.bailiff.BailiffManager;
import fr.sursis.collector.CollectorManager;
import fr.sursis.fate.FateManager;
import fr.sursis.guichet.GuichetManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Recipe;

import java.util.List;

/** Toute la logique de la dette passe par ici, pour garder les données synchronisées. */
public final class DebtManager {
    public static final long TICKS_PER_DAY = 24_000L;

    /** Variations de la note de crédit. */
    public static final int CREDIT_PAID_ON_TIME = 10;
    public static final int CREDIT_PAID_LATE = 3;
    public static final int CREDIT_REMINDER = -10;
    public static final int CREDIT_OUTRAGE = -5;
    public static final int CREDIT_BRIBE = -3;
    public static final int CREDIT_COLLECTOR_KILLED = -20;
    public static final int CREDIT_SERVICE = 5;
    public static final int CREDIT_HEART = -2;
    public static final int CREDIT_SOLIDARITY = 2;
    public static final int CREDIT_ABANDON = -3;

    public static SoulDebt get(ServerPlayer player) {
        return player.getData(SursisRegistry.SOUL_DEBT);
    }

    public static void set(ServerPlayer player, SoulDebt debt) {
        player.setData(SursisRegistry.SOUL_DEBT, debt);
        player.syncData(SursisRegistry.SOUL_DEBT.get());
    }

    /** Délai accordé pour une nouvelle dette, selon le dossier de crédit. */
    public static long loanDuration(SoulDebt debt) {
        int days = Math.max(1, SursisConfig.DAYS_TO_PAY.getAsInt() + debt.grade().extraDays);
        return days * TICKS_PER_DAY;
    }

    /** Appelé à la mort du joueur : la Mort lui fait signer un nouveau prêt. */
    public static void takeLoan(ServerPlayer player) {
        SoulDebt debt = get(player);
        CreditGrade grade = debt.grade();
        long now = now(player);

        // Les clients exemplaires ont droit à un prêt gratuit par semaine.
        if (grade.freeWeeklyLoan() && now - debt.lastFreeLoan() >= 7 * TICKS_PER_DAY) {
            set(player, debt.withLastFreeLoan(now));
            player.sendSystemMessage(Component.translatable("sursis.death.free").withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC));
            return;
        }

        int base = SursisConfig.BASE_LOAN.getAsInt() + debt.deaths() * SursisConfig.LOAN_INCREASE.getAsInt();
        int cost = Math.max(1, (int) Math.round(base * grade.loanFactor));
        SoulDebt updated = debt.borrow(cost, now + loanDuration(debt));
        set(player, updated);

        player.sendSystemMessage(Component.translatable("sursis.death.loan", cost).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        player.sendSystemMessage(Component.translatable("sursis.death.total", updated.amount(), formatTime(updated.deadline() - now))
                .withStyle(ChatFormatting.GRAY));
        if (updated.deaths() == 1) welcome(player);
    }

    /** Premier prêt : débloque les recettes utiles pour rembourser. Les explications viennent du Greffier, au Guichet. */
    private static void welcome(ServerPlayer player) {
        player.awardRecipesByKey(List.of(recipe("payment_urn"), recipe("ledger")));
        // Sans convocation automatique, le prospectus reste la seule explication.
        if (!SursisConfig.SUMMON_ON_DEATH.getAsBoolean()) {
            player.sendSystemMessage(Component.translatable("sursis.welcome.1").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            player.sendSystemMessage(Component.translatable("sursis.welcome.2").withStyle(ChatFormatting.YELLOW));
            player.sendSystemMessage(Component.translatable("sursis.welcome.3").withStyle(ChatFormatting.YELLOW));
        }
    }

    private static ResourceKey<Recipe<?>> recipe(String name) {
        return ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(Sursis.MODID, name));
    }

    /** Paie avec des éclats. Renvoie le nombre d'éclats réellement utilisés. */
    public static int pay(ServerPlayer player, int available) {
        SoulDebt debt = get(player);
        if (!debt.inDebt() || available <= 0) return 0;

        int used = Math.min(available, debt.amount());
        SoulDebt updated = debt.pay(used);
        if (updated.inDebt()) {
            set(player, updated);
            player.sendSystemMessage(Component.translatable("sursis.pay.partial", used, updated.amount()).withStyle(ChatFormatting.GRAY));
        } else {
            boolean onTime = debt.reminders() == 0 && !debt.isOverdue(now(player));
            settle(player, onTime ? CREDIT_PAID_ON_TIME : CREDIT_PAID_LATE);
        }
        FateManager.reaperCut(player, used);
        return used;
    }

    /**
     * Un joueur rembourse une partie de la dette d'un autre (caution solidaire).
     * Renvoie le nombre d'éclats réellement utilisés.
     */
    public static int payFor(ServerPlayer helper, ServerPlayer debtor, int available) {
        if (helper == debtor) return pay(helper, available);
        SoulDebt debt = get(debtor);
        if (!debt.inDebt() || available <= 0) return 0;

        int used = Math.min(available, debt.amount());
        SoulDebt updated = debt.pay(used);
        helper.sendSystemMessage(Component.translatable("sursis.help.paid", used, debtor.getDisplayName()).withStyle(ChatFormatting.GREEN));
        debtor.sendSystemMessage(Component.translatable("sursis.help.received", helper.getDisplayName(), used).withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC));
        if (updated.inDebt()) {
            set(debtor, updated);
            debtor.sendSystemMessage(Component.translatable("sursis.pay.partial", used, updated.amount()).withStyle(ChatFormatting.GRAY));
        } else {
            // Soldée par un tiers : le dossier n'est pas sali, mais le débiteur n'y gagne rien non plus.
            settle(debtor, 0);
        }
        adjustCredit(helper, CREDIT_SOLIDARITY);
        FateManager.reaperCut(helper, used);
        return used;
    }

    /** Remise accordée par le Guichet (souvenirs, service rendu…). Peut solder la dette. */
    public static void forgive(ServerPlayer player, int souls) {
        SoulDebt debt = get(player);
        if (!debt.inDebt()) return;
        if (souls >= debt.amount()) {
            settle(player, 0);
        } else {
            set(player, debt.withAmount(debt.amount() - souls));
            player.sendSystemMessage(Component.translatable("sursis.forgive", souls, debt.amount() - souls).withStyle(ChatFormatting.GRAY));
        }
    }

    /** Dette soldée : dossier remis à zéro, scellés levés, cœurs restitués, Recouvreur rappelé. */
    public static void settle(ServerPlayer player, int creditBonus) {
        set(player, get(player).cleared());
        player.sendSystemMessage(Component.translatable("sursis.pay.cleared").withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC));
        if (creditBonus != 0) adjustCredit(player, creditBonus);
        BailiffManager.release(player);
        GuichetManager.applyHeartPledge(player);
    }

    /** Fait évoluer le dossier de crédit et prévient le joueur. */
    public static void adjustCredit(ServerPlayer player, int delta) {
        SoulDebt before = get(player);
        SoulDebt after = before.adjustCredit(delta);
        if (after.credit() == before.credit()) return;
        set(player, after);
        String sign = delta > 0 ? "+" + delta : String.valueOf(delta);
        player.sendSystemMessage(Component.translatable("sursis.credit.changed", sign, after.grade().label(), after.credit())
                .withStyle(delta > 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (after.grade() != before.grade()) {
            player.sendSystemMessage(Component.translatable("sursis.credit.new_grade", after.grade().label())
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
    }

    /** Vérifie l'échéance. Appelé régulièrement pour chaque joueur. */
    public static void checkDeadline(ServerPlayer player) {
        // Au Guichet, les relances attendent : on ne dérange pas un client au comptoir.
        if (GuichetManager.isInGuichet(player)) return;
        if (FateManager.debtFrozen(player)) return;
        SoulDebt debt = get(player);
        long now = now(player);
        if (!debt.isOverdue(now)) return;

        int penalty = Math.max(1, debt.amount() * SursisConfig.REMINDER_PENALTY_PERCENT.getAsInt() / 100);
        SoulDebt updated = debt.remind(penalty, now + SursisConfig.GRACE_DAYS.getAsInt() * TICKS_PER_DAY);
        set(player, updated);

        player.sendSystemMessage(Component.translatable("sursis.reminder", updated.reminders(), penalty, updated.amount())
                .withStyle(ChatFormatting.RED));
        adjustCredit(player, CREDIT_REMINDER);

        int firstVisit = SursisConfig.BAILIFFS_FROM_REMINDER.getAsInt();
        if (updated.reminders() >= firstVisit) {
            // 2 huissiers la première fois, un de plus à chaque relance, 4 au maximum.
            BailiffManager.dispatch(player, Math.min(4, 2 + updated.reminders() - firstVisit));
        }
        if (updated.reminders() >= SursisConfig.COLLECTOR_FROM_REMINDER.getAsInt()) {
            CollectorManager.dispatch(player);
        }
    }

    /** Amende ajoutée à la dette, avec un message expliquant pourquoi. */
    public static void addPenalty(ServerPlayer player, int penalty, String reasonKey) {
        if (penalty <= 0) return;
        // Un Faucheur ou un huissier ne doit plus rien au Guichet : on lui fait seulement les gros yeux.
        if (FateManager.debtFrozen(player)) {
            player.sendSystemMessage(Component.translatable("sursis.penalty.frozen").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        SoulDebt debt = get(player);
        SoulDebt updated = debt.penalize(penalty, now(player) + loanDuration(debt));
        set(player, updated);
        player.sendSystemMessage(Component.translatable(reasonKey, penalty, updated.amount()).withStyle(ChatFormatting.DARK_RED));
    }

    public static long now(ServerPlayer player) {
        return player.level().getGameTime();
    }

    /** « 2 j 4 h » à partir d'un nombre de ticks (1 h Minecraft = 1000 ticks). */
    public static Component formatTime(long ticks) {
        long hours = Math.max(0, ticks) / 1000L;
        return Component.translatable("sursis.time", hours / 24, hours % 24);
    }

    private DebtManager() {}
}
