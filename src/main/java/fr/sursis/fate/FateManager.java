package fr.sursis.fate;

import fr.sursis.SursisConfig;
import fr.sursis.bailiff.BailiffManager;
import fr.sursis.debt.DebtManager;
import fr.sursis.guichet.GuichetManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/** Les fins du mod et tout ce qui en découle, en particulier en multijoueur. */
public final class FateManager {

    public static Fate get(ServerPlayer player) {
        return player.getData(SursisRegistry.FATE);
    }

    public static Ending ending(ServerPlayer player) {
        return get(player).ending();
    }

    public static void set(ServerPlayer player, Fate fate) {
        player.setData(SursisRegistry.FATE, fate);
        player.syncData(SursisRegistry.FATE.get());
        player.refreshTabListName();
    }

    // ---------------------------------------------------------------- Les trois fins

    /** Rachat : la Quittance finale est payée. Les conditions sont vérifiées au comptoir. */
    public static void redeem(ServerPlayer player) {
        set(player, get(player).withEnding(Ending.REDEEMED));
        player.sendSystemMessage(Component.translatable("sursis.ending.redeemed.done").withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC));
        celebrate(player, "sursis.ending.redeemed.broadcast");
    }

    /** Servitude : la dette est gelée (effacée du registre) en échange d'un service éternel. */
    public static void enslave(ServerPlayer player) {
        wipeDebt(player);
        set(player, get(player).withEnding(Ending.SERVANT));
        player.sendSystemMessage(Component.translatable("sursis.ending.servant.done").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        celebrate(player, "sursis.ending.servant.broadcast");
    }

    /** Usurpation : la Mort est vaincue. Un affranchi garde son titre, mais profite quand même de la victoire. */
    public static void crown(ServerPlayer player) {
        wipeDebt(player);
        if (ending(player) == Ending.REDEEMED || ending(player) == Ending.REAPER) {
            player.sendSystemMessage(Component.translatable("sursis.ending.reaper.witness").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            return;
        }
        set(player, get(player).withEnding(Ending.REAPER));
        player.sendSystemMessage(Component.translatable("sursis.ending.reaper.done").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        celebrate(player, "sursis.ending.reaper.broadcast");
    }

    /** Efface la dette sans toucher à la note de crédit : scellés levés, cœurs rendus. */
    private static void wipeDebt(ServerPlayer player) {
        DebtManager.set(player, DebtManager.get(player).cleared());
        BailiffManager.release(player);
        GuichetManager.applyHeartPledge(player);
    }

    private static void celebrate(ServerPlayer player, String broadcastKey) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 0.8f);
        broadcast(player.level().getServer(), Component.translatable(broadcastKey, player.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    // ---------------------------------------------------------------- Effets des fins

    /**
     * Appelé à la mort du joueur. Renvoie true si la Mort ne lui accorde pas de prêt
     * (sa fin l'en dispense), false s'il faut signer comme d'habitude.
     */
    public static boolean onDeath(ServerPlayer player) {
        Ending ending = ending(player);
        switch (ending) {
            case REDEEMED -> player.sendSystemMessage(Component.translatable("sursis.ending.redeemed.death").withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC));
            case REAPER -> player.sendSystemMessage(Component.translatable("sursis.ending.reaper.death").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
            case SERVANT -> {
                Fate fate = get(player).withShift();
                set(player, fate);
                player.sendSystemMessage(Component.translatable("sursis.ending.servant.death", fate.shifts()).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Doit-on convoquer ce joueur au Guichet après sa mort ? Les affranchis et les Faucheurs n'y sont plus tenus. */
    public static boolean summonedOnDeath(ServerPlayer player) {
        Ending ending = ending(player);
        return ending == Ending.NONE || ending == Ending.SERVANT;
    }

    /** Les Faucheurs et les huissiers ne reçoivent ni relances ni amendes : leur dette n'existe plus. */
    public static boolean debtFrozen(ServerPlayer player) {
        Ending ending = ending(player);
        return ending == Ending.REAPER || ending == Ending.SERVANT;
    }

    /** Un joueur a remboursé : les Faucheurs en ligne touchent leur part, prélevée par la Mort (pas sur le payeur). */
    public static void reaperCut(ServerPlayer payer, int used) {
        int percent = SursisConfig.REAPER_SHARE_PERCENT.getAsInt();
        if (percent <= 0 || used <= 0) return;
        List<ServerPlayer> reapers = online(payer.level().getServer(), Ending.REAPER, payer.getUUID());
        if (reapers.isEmpty()) return;
        int total = used * percent / 100;
        if (total <= 0) return;
        int each = total / reapers.size();
        int extra = total % reapers.size();
        for (int i = 0; i < reapers.size(); i++) {
            int share = each + (i < extra ? 1 : 0);
            if (share <= 0) continue;
            ServerPlayer reaper = reapers.get(i);
            give(reaper, new ItemStack(SursisRegistry.SOUL_SHARD.get(), share));
            reaper.sendSystemMessage(Component.translatable("sursis.ending.reaper.cut", share, payer.getDisplayName()).withStyle(ChatFormatting.DARK_PURPLE));
        }
    }

    /** Une saisie a eu lieu : chaque huissier en ligne (sauf le saisi) touche sa commission. */
    public static void servantCommission(MinecraftServer server, UUID debtor) {
        int commission = SursisConfig.SERVANT_COMMISSION.getAsInt();
        if (commission <= 0) return;
        ServerPlayer debtorPlayer = server.getPlayerList().getPlayer(debtor);
        Component name = debtorPlayer != null ? debtorPlayer.getDisplayName() : Component.literal("?");
        for (ServerPlayer servant : online(server, Ending.SERVANT, debtor)) {
            give(servant, new ItemStack(SursisRegistry.SOUL_SHARD.get(), commission));
            servant.sendSystemMessage(Component.translatable("sursis.ending.servant.commission", commission, name).withStyle(ChatFormatting.GOLD));
        }
    }

    // ---------------------------------------------------------------- La convocation

    /** Le Recouvreur est vaincu : toutes les N victoires, la Mort envoie une convocation. */
    public static void recordCollectorDefeat(ServerPlayer player) {
        Fate fate = get(player).withCollectorDefeat();
        set(player, fate);
        int needed = SursisConfig.CONVOCATION_DEFEATS.getAsInt();
        if (fate.collectorDefeats() % needed == 0) {
            give(player, new ItemStack(SursisRegistry.CONVOCATION.get()));
            player.sendSystemMessage(Component.translatable("sursis.convocation.received").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        } else {
            int left = needed - fate.collectorDefeats() % needed;
            player.sendSystemMessage(Component.translatable("sursis.convocation.progress", left).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        }
    }

    // ---------------------------------------------------------------- Outils

    private static List<ServerPlayer> online(MinecraftServer server, Ending ending, UUID except) {
        return server.getPlayerList().getPlayers().stream()
                .filter(p -> !p.getUUID().equals(except) && ending(p) == ending)
                .toList();
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    private FateManager() {}
}
