package fr.sursis.auction;

import fr.sursis.Sursis;
import fr.sursis.debt.CreditGrade;
import fr.sursis.debt.DebtManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.ItemBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Le catalogue de la Salle des ventes, présenté au comptoir du Guichet. */
public final class AuctionDesk {
    public static final Identifier ACTION_PAGE = id("auction/page");
    public static final Identifier ACTION_BUY = id("auction/buy");
    public static final Identifier ACTION_BACK = id("auction/back");
    private static final int PER_PAGE = 5;

    /** Prix d'un lot pour ce joueur : mention du dossier, et double pour les biens d'autrui. */
    public static int priceFor(ServerPlayer buyer, AuctionHouse.Lot lot) {
        CreditGrade grade = DebtManager.get(buyer).grade();
        double price = lot.basePrice() * grade.auctionFactor;
        if (!lot.owner().equals(buyer.getUUID())) price *= 2;
        return Math.max(1, (int) Math.round(price));
    }

    public static void open(ServerPlayer player, int page) {
        List<AuctionHouse.Lot> lots = AuctionHouse.get(player.level().getServer()).lots();
        int pages = Math.max(1, (lots.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.clamp(page, 0, pages - 1);

        List<DialogBody> body = new ArrayList<>();
        List<ActionButton> buttons = new ArrayList<>();
        body.add(new PlainMessage(Component.translatable("sursis.auction.intro", countShards(player)).withStyle(ChatFormatting.ITALIC), 260));

        if (lots.isEmpty()) {
            body.add(new PlainMessage(Component.translatable("sursis.auction.empty"), 260));
        }
        for (AuctionHouse.Lot lot : lots.subList(page * PER_PAGE, Math.min(lots.size(), (page + 1) * PER_PAGE))) {
            int price = priceFor(player, lot);
            boolean own = lot.owner().equals(player.getUUID());
            Component desc = Component.translatable(own ? "sursis.auction.lot.own" : "sursis.auction.lot.other",
                    lot.id(), lot.stack().getHoverName(), lot.ownerName(), price);
            ItemStack stack = lot.stack();
            body.add(new ItemBody(new ItemStackTemplate(stack.getItem(), stack.getCount(), stack.getComponentsPatch()),
                    Optional.of(new PlainMessage(desc, 220)), true, true, 16, 16));
            buttons.add(button(Component.translatable("sursis.auction.buy", lot.id(), price), ACTION_BUY, IntTag.valueOf(lot.id())));
        }
        if (page > 0) buttons.add(button(Component.translatable("sursis.auction.prev"), ACTION_PAGE, IntTag.valueOf(page - 1)));
        if (page < pages - 1) buttons.add(button(Component.translatable("sursis.auction.next"), ACTION_PAGE, IntTag.valueOf(page + 1)));
        buttons.add(button(Component.translatable("sursis.auction.back"), ACTION_BACK, null));

        CommonDialogData common = new CommonDialogData(
                Component.translatable("sursis.auction.title", page + 1, pages), Optional.empty(), true, false,
                DialogAction.CLOSE, body, List.of());
        player.openDialog(Holder.direct(new MultiActionDialog(common, buttons, Optional.empty(), 1)));
    }

    /** Achat d'un lot. Renvoie la page à rouvrir. */
    public static void buy(ServerPlayer player, int lotId) {
        AuctionHouse house = AuctionHouse.get(player.level().getServer());
        Optional<AuctionHouse.Lot> found = house.find(lotId);
        if (found.isEmpty()) {
            player.sendSystemMessage(Component.translatable("sursis.auction.gone").withStyle(ChatFormatting.GRAY));
            return;
        }
        AuctionHouse.Lot lot = found.get();
        int price = priceFor(player, lot);
        if (countShards(player) < price) {
            player.sendSystemMessage(Component.translatable("sursis.auction.too_poor", price).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        removeShards(player, price);
        house.remove(lot);
        ItemStack stack = lot.stack().copy();
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.8f);
        player.sendSystemMessage(Component.translatable("sursis.auction.bought", lot.stack().getHoverName(), price).withStyle(ChatFormatting.GREEN));

        // L'ancien propriétaire est prévenu si quelqu'un d'autre rachète son bien.
        if (!lot.owner().equals(player.getUUID())) {
            ServerPlayer owner = player.level().getServer().getPlayerList().getPlayer(lot.owner());
            if (owner != null) {
                owner.sendSystemMessage(Component.translatable("sursis.auction.sold_to_other", lot.stack().getHoverName(), player.getName())
                        .withStyle(ChatFormatting.RED));
            }
        }
    }

    public static int countShards(ServerPlayer player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.is(SursisRegistry.SOUL_SHARD.get())) count += stack.getCount();
        }
        return count;
    }

    public static void removeShards(ServerPlayer player, int amount) {
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (amount <= 0) break;
            if (stack.is(SursisRegistry.SOUL_SHARD.get())) {
                int take = Math.min(amount, stack.getCount());
                stack.shrink(take);
                amount -= take;
            }
        }
        player.getInventory().setChanged();
    }

    private static ActionButton button(Component label, Identifier action, @Nullable Tag payload) {
        return new ActionButton(new CommonButtonData(label, Optional.empty(), 220),
                Optional.of(new StaticAction(new ClickEvent.Custom(action, Optional.ofNullable(payload)))));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Sursis.MODID, path);
    }

    private AuctionDesk() {}
}
