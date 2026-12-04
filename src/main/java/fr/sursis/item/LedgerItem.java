package fr.sursis.item;

import fr.sursis.SursisConfig;
import fr.sursis.debt.CreditGrade;
import fr.sursis.debt.DebtManager;
import fr.sursis.debt.SoulDebt;
import fr.sursis.fate.Ending;
import fr.sursis.fate.Fate;
import fr.sursis.fate.FateManager;
import fr.sursis.guichet.Forms;
import fr.sursis.guichet.GuichetManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Le Registre : ouvre la fiche du joueur auprès de la Mort (clic droit),
 * ou le convoque au Guichet (clic droit accroupi).
 */
public class LedgerItem extends Item {
    public LedgerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            if (!GuichetManager.isInGuichet(serverPlayer)) {
                serverPlayer.getCooldowns().addCooldown(player.getItemInHand(hand), 100);
                GuichetManager.summon(serverPlayer);
            }
            return InteractionResult.SUCCESS;
        }
        openRecord(serverPlayer);
        return InteractionResult.SUCCESS;
    }

    /** La fiche complète du dossier, dans un formulaire plutôt qu'une avalanche de messages. */
    public static void openRecord(ServerPlayer player) {
        SoulDebt debt = DebtManager.get(player);
        Fate fate = FateManager.get(player);
        Ending ending = fate.ending();
        List<DialogBody> body = new ArrayList<>();

        if (ending.isFinal()) {
            body.add(Forms.text(Component.translatable("sursis.ledger.title", ending.title().withStyle(ending.format, ChatFormatting.BOLD))));
            body.add(Forms.text(Component.translatable("sursis.ledger.ending." + ending.serializedName()).withStyle(ChatFormatting.ITALIC)));
        }

        if (debt.inDebt()) {
            long left = debt.deadline() - DebtManager.now(player);
            body.add(Forms.text(Component.translatable("sursis.ledger.amount", debt.amount()).withStyle(ChatFormatting.DARK_PURPLE)));
            body.add(Forms.text(left > 0
                    ? Component.translatable("sursis.ledger.deadline", DebtManager.formatTime(left))
                    : Component.translatable("sursis.ledger.overdue").withStyle(ChatFormatting.RED)));
        } else {
            body.add(Forms.text(Component.translatable("sursis.ledger.clear").withStyle(ChatFormatting.DARK_GREEN)));
        }
        body.add(Forms.text(Component.translatable("sursis.ledger.history", debt.deaths(), debt.reminders()).withStyle(ChatFormatting.GRAY)));
        if (debt.pledgedHearts() > 0) {
            body.add(Forms.text(Component.translatable("sursis.ledger.hearts", debt.pledgedHearts()).withStyle(ChatFormatting.DARK_RED)));
        }

        if (ending == Ending.NONE) {
            CreditGrade grade = debt.grade();
            body.add(Forms.text(Component.translatable("sursis.ledger.credit", grade.label(), debt.credit()).withColor(grade.color & 0xFFFFFF)));
            int loanPercent = (int) Math.round(grade.loanFactor * 100);
            int days = Math.max(1, SursisConfig.DAYS_TO_PAY.getAsInt() + grade.extraDays);
            body.add(Forms.text(Component.translatable("sursis.ledger.terms", loanPercent, days, grade.queueSeconds).withStyle(ChatFormatting.GRAY)));
        }
        if (ending == Ending.SERVANT) {
            body.add(Forms.text(Component.translatable("sursis.ledger.shifts", fate.shifts()).withStyle(ChatFormatting.GOLD)));
        }
        if (ending != Ending.REAPER) {
            int needed = SursisConfig.CONVOCATION_DEFEATS.getAsInt();
            body.add(Forms.text(Component.translatable("sursis.ledger.collector", fate.collectorDefeats() % needed, needed)
                    .withStyle(ChatFormatting.DARK_PURPLE)));
        }
        if (GuichetManager.state(player).hasQuest()) {
            body.add(Forms.text(Component.translatable("sursis.ledger.quest").withStyle(ChatFormatting.GOLD)));
        }
        body.add(Forms.text(Component.translatable("sursis.ledger.hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));

        Forms.notice(player, Component.translatable("sursis.ledger.header"), body, Forms.close(Component.translatable("sursis.form.close")));
    }
}
