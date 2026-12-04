package fr.sursis.guichet;

import fr.sursis.auction.AuctionDesk;
import fr.sursis.debt.DebtManager;
import fr.sursis.debt.SoulDebt;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * La caution solidaire : payer avec ses propres éclats la dette d'un autre joueur.
 * Accessible au comptoir du Guichet et depuis une Urne de paiement (clic droit accroupi).
 */
public final class HelpDesk {
    public static final Identifier ACTION_LIST = Forms.id("help/list");
    public static final Identifier ACTION_PAY = Forms.id("help/pay");
    private static final int MAX_ENTRIES = 12;

    public static void open(ServerPlayer player) {
        List<ServerPlayer> debtors = player.level().getServer().getPlayerList().getPlayers().stream()
                .filter(p -> p != player && DebtManager.get(p).inDebt())
                .sorted(Comparator.comparingInt((ServerPlayer p) -> DebtManager.get(p).amount()).reversed())
                .limit(MAX_ENTRIES)
                .toList();
        int shards = AuctionDesk.countShards(player);

        List<DialogBody> body = new ArrayList<>();
        body.add(Forms.text(Component.translatable("sursis.help.intro").withStyle(ChatFormatting.ITALIC)));
        body.add(Forms.text(Component.translatable("sursis.help.wallet", shards)));
        if (debtors.isEmpty()) {
            body.add(Forms.text(Component.translatable("sursis.help.nobody").withStyle(ChatFormatting.GRAY)));
            Forms.notice(player, Component.translatable("sursis.help.title"), body, Forms.close(Component.translatable("sursis.form.close")));
            return;
        }
        List<ActionButton> buttons = new ArrayList<>();
        long now = DebtManager.now(player);
        for (ServerPlayer debtor : debtors) {
            SoulDebt debt = DebtManager.get(debtor);
            Component label = Component.translatable("sursis.help.entry", debtor.getDisplayName(), debt.amount())
                    .withStyle(debt.isOverdue(now) ? ChatFormatting.RED : ChatFormatting.WHITE);
            Component tip = Component.translatable("sursis.help.entry.tip", Math.min(shards, debt.amount()), debtor.getDisplayName());
            buttons.add(Forms.button(label, tip, ACTION_PAY, StringTag.valueOf(debtor.getUUID().toString()), 200));
        }
        Forms.menu(player, Component.translatable("sursis.help.title"), body, buttons, 1);
    }

    public static void handle(ServerPlayer player, Identifier action, @Nullable Tag payload) {
        if (action.equals(ACTION_LIST)) {
            open(player);
            return;
        }
        if (!action.equals(ACTION_PAY) || !(payload instanceof StringTag(String value))) return;
        UUID target;
        try {
            target = UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return;
        }
        ServerPlayer debtor = player.level().getServer().getPlayerList().getPlayer(target);
        if (debtor == null) {
            player.sendSystemMessage(Component.translatable("sursis.help.offline").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        int shards = AuctionDesk.countShards(player);
        if (shards <= 0) {
            player.sendSystemMessage(Component.translatable("sursis.help.no_shards").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        int used = DebtManager.payFor(player, debtor, shards);
        if (used > 0) {
            AuctionDesk.removeShards(player, used);
            player.level().playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0f, 1.1f);
        }
        open(player);
    }

    private HelpDesk() {}
}
