package fr.sursis.guichet;

import fr.sursis.Sursis;
import fr.sursis.SursisConfig;
import fr.sursis.auction.AuctionDesk;
import fr.sursis.death.DeathFight;
import fr.sursis.debt.CreditGrade;
import fr.sursis.debt.DebtManager;
import fr.sursis.fate.Ending;
import fr.sursis.fate.FateManager;
import fr.sursis.debt.SoulDebt;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Le Guichet des Trépassés : convocation, retour, et tout ce qui se négocie au comptoir. */
public final class GuichetManager {
    public static final ResourceKey<Level> GUICHET = ResourceKey.create(Registries.DIMENSION, id("guichet"));

    private static final Identifier ACTION_SIGN = id("desk/sign");
    private static final Identifier ACTION_HEART = id("desk/pledge_heart");
    private static final Identifier ACTION_MEMORIES = id("desk/sell_memories");
    private static final Identifier ACTION_SERVICE = id("desk/service");
    private static final Identifier ACTION_AUCTION = id("desk/auction");
    private static final Identifier ACTION_ABANDON = id("desk/abandon");
    private static final Identifier ACTION_FINAL = id("desk/final");
    public static final Identifier ACTION_BACK = id("desk/back");
    private static final Identifier ACTION_REDEEM = id("final/redeem");
    private static final Identifier ACTION_REDEEM_CONFIRM = id("final/redeem_confirm");
    private static final Identifier ACTION_SERVITUDE = id("final/servitude");
    private static final Identifier ACTION_SERVITUDE_CONFIRM = id("final/servitude_confirm");
    private static final String WARRANT_TAG = "sursis_warrant";
    private static final int GREETING_VARIANTS = 3;
    /** Prime en éclats pour un service rendu sans dette à réduire (huissiers, bons payeurs). */
    public static final int SERVICE_BOUNTY = 6;
    private static final Identifier HEART_MODIFIER = id("pledged_hearts");

    // ---------------------------------------------------------------- Allers et retours

    public static boolean isInGuichet(ServerPlayer player) {
        return player.level().dimension() == GUICHET;
    }

    public static GuichetState state(ServerPlayer player) {
        return player.getData(SursisRegistry.GUICHET_STATE);
    }

    public static void setState(ServerPlayer player, GuichetState state) {
        player.setData(SursisRegistry.GUICHET_STATE, state);
        player.syncData(SursisRegistry.GUICHET_STATE.get());
    }

    /** Convoque le joueur au Guichet, en notant où le renvoyer ensuite. */
    public static void summon(ServerPlayer player) {
        summon(player, false);
    }

    /** @param afterDeath convocation automatique après une mort : un huissier y doit alors son service. */
    public static void summon(ServerPlayer player, boolean afterDeath) {
        if (isInGuichet(player)) return;
        ServerLevel guichet = player.level().getServer().getLevel(GUICHET);
        if (guichet == null) {
            Sursis.LOGGER.error("La dimension du Guichet est introuvable ({})", GUICHET);
            return;
        }
        GuichetBuilder.ensureBuilt(guichet);
        fr.sursis.death.DeathOffice.ensureBuilt(guichet);
        int queue = DebtManager.get(player).grade().queueSeconds;
        Ending ending = FateManager.ending(player);
        if (ending == Ending.SERVANT) queue = afterDeath ? SursisConfig.SERVANT_SHIFT_SECONDS.getAsInt() : 0;
        else if (ending.isFinal()) queue = 0;
        setState(player, state(player)
                .withReturn(Optional.of(GlobalPos.of(player.level().dimension(), player.blockPosition())))
                .withQueueUntil(DebtManager.now(player) + queue * 20L));

        BlockPos arrival = GuichetBuilder.ARRIVAL;
        player.teleport(new TeleportTransition(guichet, Vec3.atBottomCenterOf(arrival), Vec3.ZERO, 180f, 0f, TeleportTransition.DO_NOTHING));
        guichet.playSound(null, arrival, SoundEvents.SOUL_ESCAPE.value(), SoundSource.AMBIENT, 1.0f, 0.5f);
        // Après une mort à crédit : scène d'arrivée, puis contrat de prêt à signer avant de pouvoir repartir.
        if (afterDeath && ending == Ending.NONE && DebtManager.get(player).inDebt()) {
            ArrivalScene.start(player, DebtManager.get(player).deaths() <= 1);
            return;
        }
        player.sendSystemMessage(Component.translatable(afterDeath && ending == Ending.SERVANT ? "sursis.guichet.arrival_shift" : "sursis.guichet.arrival")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }

    /** Renvoie le joueur là d'où il vient (ou au point d'apparition du monde). */
    public static void sendBack(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        GlobalPos target = state(player).returnPos().orElse(server.getRespawnData().globalPos());
        ServerLevel level = server.getLevel(target.dimension());
        if (level == null) {
            target = server.getRespawnData().globalPos();
            level = server.overworld();
        }
        setState(player, state(player).withReturn(Optional.empty()));
        player.closeContainer();
        player.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(target.pos()), Vec3.ZERO, player.getYRot(), 0f, TeleportTransition.DO_NOTHING));
        level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
    }

    // ---------------------------------------------------------------- Le comptoir

    /** Ouvre le formulaire du Greffier. Le contenu dépend du dossier et de la fin obtenue. */
    public static void openDesk(ServerPlayer player) {
        if (!isInGuichet(player)) return;
        // Le Greffier n'a pas fini de parler, ou le contrat de prêt attend une signature.
        if (ArrivalScene.isPlaying(player)) {
            player.sendSystemMessage(Component.translatable("sursis.arrival.wait").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        if (state(player).contractPending()) {
            ArrivalScene.openContract(player, DebtManager.get(player).deaths() <= 1);
            return;
        }
        SoulDebt debt = DebtManager.get(player);
        GuichetState state = state(player);
        Ending ending = FateManager.ending(player);

        // Mauvais dossier : il faut d'abord faire la queue. Un huissier, lui, termine son service.
        long wait = state.queueUntil() - DebtManager.now(player);
        if (wait > 0) {
            long seconds = (wait + 19) / 20;
            if (ending == Ending.SERVANT) {
                player.sendSystemMessage(Component.translatable("sursis.desk.shift", seconds).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            } else {
                int ticket = 40 + Math.floorMod(player.getUUID().hashCode(), 60);
                player.sendSystemMessage(Component.translatable("sursis.desk.queue", ticket, seconds).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
            return;
        }

        // Avis de recherche perdu : le Greffier en délivre un duplicata.
        if (state.hasQuest() && !hasWarrant(player)) {
            giveWarrant(player, state.questTarget().get());
            player.sendSystemMessage(Component.translatable("sursis.desk.warrant_copy").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }

        List<DialogBody> body = new ArrayList<>();
        body.add(Forms.text(greeting(player, debt, ending).withStyle(ChatFormatting.ITALIC)));
        if (ending.isFinal()) {
            body.add(Forms.text(Component.translatable("sursis.desk.title_line", ending.title().withStyle(ending.format))));
        }
        if (debt.inDebt()) {
            long left = debt.deadline() - DebtManager.now(player);
            body.add(Forms.text(Component.translatable("sursis.desk.status", debt.amount(),
                    left > 0 ? DebtManager.formatTime(left) : Component.translatable("sursis.desk.overdue"))));
        } else if (ending == Ending.NONE) {
            body.add(Forms.text(Component.translatable("sursis.desk.no_debt")));
        }
        if (ending == Ending.NONE) body.add(Forms.text(Component.translatable("sursis.desk.credit", debt.grade().label(), debt.credit())));
        if (debt.pledgedHearts() > 0) body.add(Forms.text(Component.translatable("sursis.desk.hearts", debt.pledgedHearts())));
        if (state.hasQuest()) body.add(Forms.text(Component.translatable("sursis.desk.quest_active")));

        List<ActionButton> buttons = new ArrayList<>();
        if (ending == Ending.NONE) {
            buttons.add(Forms.button(Component.translatable("sursis.desk.heart"),
                    Component.translatable("sursis.desk.heart.tip", SursisConfig.HEART_EXTENSION_DAYS.getAsInt(), SursisConfig.MAX_PLEDGED_HEARTS.getAsInt()), ACTION_HEART));
            buttons.add(Forms.button(Component.translatable("sursis.desk.memories"),
                    Component.translatable("sursis.desk.memories.tip", SursisConfig.MEMORY_LEVELS.getAsInt(), SursisConfig.MEMORY_DISCOUNT_PERCENT.getAsInt()), ACTION_MEMORIES));
        }
        if (ending == Ending.NONE || ending == Ending.SERVANT) {
            buttons.add(state.hasQuest()
                    ? Forms.button(Component.translatable("sursis.desk.abandon"), Component.translatable("sursis.desk.abandon.tip"), ACTION_ABANDON)
                    : Forms.button(Component.translatable("sursis.desk.service"), ending == Ending.SERVANT
                            ? Component.translatable("sursis.desk.service.tip_servant", SERVICE_BOUNTY)
                            : Component.translatable("sursis.desk.service.tip", SursisConfig.SERVICE_DISCOUNT_PERCENT.getAsInt()), ACTION_SERVICE));
        }
        buttons.add(Forms.button(Component.translatable("sursis.desk.auction"), Component.translatable("sursis.desk.auction.tip"), ACTION_AUCTION));
        buttons.add(Forms.button(Component.translatable("sursis.desk.help"), Component.translatable("sursis.desk.help.tip"), HelpDesk.ACTION_LIST));
        if (ending != Ending.REAPER) {
            buttons.add(Forms.button(Component.translatable("sursis.desk.final").withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable("sursis.desk.final.tip"), ACTION_FINAL));
        }
        buttons.add(Forms.button(ending == Ending.NONE
                        ? Component.translatable("sursis.desk.sign").withStyle(ChatFormatting.DARK_PURPLE)
                        : Component.translatable("sursis.desk.leave").withStyle(ChatFormatting.DARK_PURPLE),
                Component.translatable(ending == Ending.NONE ? "sursis.desk.sign.tip" : "sursis.desk.leave.tip"), ACTION_SIGN));

        Forms.menu(player, Component.translatable("sursis.desk.title"), body, buttons, 2);
    }

    /** Le Greffier ne dit jamais tout à fait la même chose : son humeur dépend du dossier. */
    private static MutableComponent greeting(ServerPlayer player, SoulDebt debt, Ending ending) {
        String mood = switch (ending) {
            case REAPER -> "reaper";
            case SERVANT -> "servant";
            case REDEEMED -> "redeemed";
            default -> {
                if (debt.isOverdue(DebtManager.now(player))) yield "overdue";
                if (debt.grade() == CreditGrade.EXEMPLARY) yield "exemplary";
                if (debt.grade() == CreditGrade.BAD || debt.grade() == CreditGrade.EXECRABLE) yield "bad";
                yield debt.inDebt() ? "debt" : "clean";
            }
        };
        int variant = 1 + player.getRandom().nextInt(GREETING_VARIANTS);
        return Component.translatable("sursis.desk.greeting." + mood + "." + variant, player.getDisplayName());
    }

    /** Les affaires définitives : Quittance finale, contrat perpétuel, audience chez la Mort. */
    public static void openFinal(ServerPlayer player) {
        Ending ending = FateManager.ending(player);
        SoulDebt debt = DebtManager.get(player);
        List<DialogBody> body = new ArrayList<>();
        body.add(Forms.text(Component.translatable("sursis.final.intro").withStyle(ChatFormatting.ITALIC)));

        List<ActionButton> buttons = new ArrayList<>();
        if (ending == Ending.NONE) {
            int cost = SursisConfig.FINAL_RELEASE_COST.getAsInt();
            body.add(Forms.text(Component.translatable("sursis.final.redeem.desc", cost, CreditGrade.GOOD.label())));
            body.add(Forms.text(Component.translatable("sursis.final.servitude.desc", SursisConfig.SERVITUDE_MIN_DEBT.getAsInt(), CreditGrade.EXECRABLE.label())));
            buttons.add(Forms.button(Component.translatable("sursis.final.redeem").withStyle(ChatFormatting.GREEN),
                    Component.translatable("sursis.final.redeem.tip", cost, AuctionDesk.countShards(player)), ACTION_REDEEM));
            buttons.add(Forms.button(Component.translatable("sursis.final.servitude").withStyle(ChatFormatting.GOLD),
                    Component.translatable("sursis.final.servitude.tip", debt.amount()), ACTION_SERVITUDE));
        }
        body.add(Forms.text(Component.translatable("sursis.final.audience.desc", SursisConfig.CONVOCATION_DEFEATS.getAsInt(),
                FateManager.get(player).collectorDefeats())));
        buttons.add(Forms.button(Component.translatable("sursis.final.audience").withStyle(ChatFormatting.DARK_PURPLE),
                Component.translatable("sursis.final.audience.tip"), DeathFight.ACTION_AUDIENCE));
        if (DeathFight.isOngoing(player.level().getServer())) {
            buttons.add(Forms.button(Component.translatable("sursis.final.join").withStyle(ChatFormatting.RED),
                    Component.translatable("sursis.final.join.tip"), DeathFight.ACTION_JOIN));
        }
        buttons.add(Forms.button(Component.translatable("sursis.form.back"), null, ACTION_BACK));
        Forms.menu(player, Component.translatable("sursis.final.title"), body, buttons, 1);
    }

    /** Réponse aux boutons des formulaires. Renvoie false si l'action n'est pas la nôtre. */
    public static boolean handleAction(ServerPlayer player, Identifier action, @Nullable Tag payload) {
        if (!action.getNamespace().equals(Sursis.MODID)) return false;
        String path = action.getPath();
        // La caution solidaire marche aussi depuis une urne, hors du Guichet.
        if (path.startsWith("help/")) {
            HelpDesk.handle(player, action, payload);
            return true;
        }
        boolean contract = path.startsWith("contract/");
        boolean desk = path.startsWith("desk/") || path.startsWith("final/");
        boolean auction = path.startsWith("auction/");
        boolean death = path.startsWith("death/");
        if (!contract && !desk && !auction && !death) return false;
        if (!isInGuichet(player)) return true; // un clic hors du Guichet est ignoré

        if (contract) {
            ArrivalScene.sign(player);
            return true;
        }
        // Contrat pas encore signé : toute autre démarche ramène au contrat.
        if (state(player).contractPending()) {
            ArrivalScene.openContract(player, DebtManager.get(player).deaths() <= 1);
            return true;
        }

        if (death) {
            DeathFight.handle(player, action);
            return true;
        }
        if (auction) {
            int value = payload instanceof NumericTag n ? n.intValue() : 0;
            if (action.equals(AuctionDesk.ACTION_BACK)) openDesk(player);
            else if (action.equals(AuctionDesk.ACTION_PAGE)) AuctionDesk.open(player, value);
            else if (action.equals(AuctionDesk.ACTION_BUY)) {
                AuctionDesk.buy(player, value);
                AuctionDesk.open(player, 0);
            }
            return true;
        }

        if (action.equals(ACTION_AUCTION)) AuctionDesk.open(player, 0);
        else if (action.equals(ACTION_FINAL)) openFinal(player);
        else if (action.equals(ACTION_BACK)) openDesk(player);
        else if (action.equals(ACTION_REDEEM)) askRedeem(player);
        else if (action.equals(ACTION_REDEEM_CONFIRM)) redeem(player);
        else if (action.equals(ACTION_SERVITUDE)) askServitude(player);
        else if (action.equals(ACTION_SERVITUDE_CONFIRM)) servitude(player);
        else if (action.equals(ACTION_SIGN)) {
            Ending ending = FateManager.ending(player);
            player.sendSystemMessage(Component.translatable(ending == Ending.NONE ? "sursis.desk.signed" : "sursis.desk.left." + ending.serializedName())
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            sendBack(player);
        } else {
            boolean reopen;
            if (action.equals(ACTION_HEART)) reopen = pledgeHeart(player);
            else if (action.equals(ACTION_MEMORIES)) reopen = sellMemories(player);
            else if (action.equals(ACTION_SERVICE)) reopen = takeService(player);
            else if (action.equals(ACTION_ABANDON)) reopen = abandonService(player);
            else return true;
            if (reopen) openDesk(player);
        }
        return true;
    }

    // ---------------------------------------------------------------- Les fins négociées au comptoir

    private static void askRedeem(ServerPlayer player) {
        if (FateManager.ending(player).isFinal()) return;
        SoulDebt debt = DebtManager.get(player);
        int cost = SursisConfig.FINAL_RELEASE_COST.getAsInt();
        if (debt.inDebt()) { refuse(player, "sursis.final.refuse.debt"); openFinal(player); return; }
        if (debt.credit() < CreditGrade.GOOD.minScore()) { refuse(player, "sursis.final.refuse.grade"); openFinal(player); return; }
        if (AuctionDesk.countShards(player) < cost) { refuse(player, "sursis.final.refuse.shards"); openFinal(player); return; }
        Forms.confirm(player, Component.translatable("sursis.final.redeem"),
                List.of(Forms.text(Component.translatable("sursis.final.redeem.confirm", cost))),
                Forms.button(Component.translatable("sursis.final.redeem.yes").withStyle(ChatFormatting.GREEN), null, ACTION_REDEEM_CONFIRM),
                Forms.button(Component.translatable("sursis.form.back"), null, ACTION_FINAL));
    }

    private static void redeem(ServerPlayer player) {
        // Les conditions sont revérifiées : le formulaire a pu rester ouvert pendant que la situation changeait.
        SoulDebt debt = DebtManager.get(player);
        int cost = SursisConfig.FINAL_RELEASE_COST.getAsInt();
        if (FateManager.ending(player).isFinal() || debt.inDebt() || debt.credit() < CreditGrade.GOOD.minScore()
                || AuctionDesk.countShards(player) < cost) {
            refuse(player, "sursis.final.refuse.changed");
            return;
        }
        AuctionDesk.removeShards(player, cost);
        stamp(player);
        FateManager.redeem(player);
        sendBack(player);
    }

    private static void askServitude(ServerPlayer player) {
        if (FateManager.ending(player).isFinal()) return;
        SoulDebt debt = DebtManager.get(player);
        if (debt.amount() < SursisConfig.SERVITUDE_MIN_DEBT.getAsInt() || debt.grade() != CreditGrade.EXECRABLE) {
            refuse(player, "sursis.final.refuse.servitude");
            openFinal(player);
            return;
        }
        Forms.confirm(player, Component.translatable("sursis.final.servitude"),
                List.of(Forms.text(Component.translatable("sursis.final.servitude.confirm", debt.amount()))),
                Forms.button(Component.translatable("sursis.final.servitude.yes").withStyle(ChatFormatting.GOLD), null, ACTION_SERVITUDE_CONFIRM),
                Forms.button(Component.translatable("sursis.form.back"), null, ACTION_FINAL));
    }

    private static void servitude(ServerPlayer player) {
        SoulDebt debt = DebtManager.get(player);
        if (FateManager.ending(player).isFinal() || debt.amount() < SursisConfig.SERVITUDE_MIN_DEBT.getAsInt()
                || debt.grade() != CreditGrade.EXECRABLE) {
            refuse(player, "sursis.final.refuse.changed");
            return;
        }
        stamp(player);
        FateManager.enslave(player);
        openDesk(player);
    }

    // ---------------------------------------------------------------- Les services du comptoir

    private static boolean pledgeHeart(ServerPlayer player) {
        SoulDebt debt = DebtManager.get(player);
        if (!debt.inDebt()) return refuse(player, "sursis.desk.refuse.no_debt");
        if (debt.pledgedHearts() >= SursisConfig.MAX_PLEDGED_HEARTS.getAsInt()) return refuse(player, "sursis.desk.refuse.max_hearts");

        SoulDebt updated = debt.pledgeHeart(SursisConfig.HEART_EXTENSION_DAYS.getAsInt() * DebtManager.TICKS_PER_DAY);
        DebtManager.set(player, updated);
        applyHeartPledge(player);
        DebtManager.adjustCredit(player, DebtManager.CREDIT_HEART);
        stamp(player);
        player.sendSystemMessage(Component.translatable("sursis.desk.heart.done", DebtManager.formatTime(updated.deadline() - DebtManager.now(player)))
                .withStyle(ChatFormatting.DARK_RED));
        return true;
    }

    private static boolean sellMemories(ServerPlayer player) {
        SoulDebt debt = DebtManager.get(player);
        int levels = SursisConfig.MEMORY_LEVELS.getAsInt();
        if (!debt.inDebt()) return refuse(player, "sursis.desk.refuse.no_debt");
        if (player.experienceLevel < levels) return refuse(player, "sursis.desk.refuse.no_memories");

        player.giveExperienceLevels(-levels);
        int cut = Math.max(1, debt.amount() * SursisConfig.MEMORY_DISCOUNT_PERCENT.getAsInt() / 100);
        stamp(player);
        player.sendSystemMessage(Component.translatable("sursis.desk.memories.done", levels, cut).withStyle(ChatFormatting.AQUA));
        DebtManager.forgive(player, cut);
        return true;
    }

    private static boolean takeService(ServerPlayer player) {
        SoulDebt debt = DebtManager.get(player);
        GuichetState state = state(player);
        // Un huissier travaille pour le Guichet : il peut prendre un service sans avoir de dette.
        if (!debt.inDebt() && FateManager.ending(player) != Ending.SERVANT) return refuse(player, "sursis.desk.refuse.no_debt");
        if (state.hasQuest()) return refuse(player, "sursis.desk.refuse.quest_active");

        // L'âme se cache dans la dimension d'où vient le joueur, à bonne distance.
        GlobalPos origin = state.returnPos().orElse(player.level().getServer().getRespawnData().globalPos());
        ServerLevel level = player.level().getServer().getLevel(origin.dimension());
        if (level == null || level.dimension() == GUICHET) level = player.level().getServer().overworld();
        double angle = level.getRandom().nextDouble() * Math.PI * 2;
        int min = SursisConfig.SERVICE_MIN_DISTANCE.getAsInt();
        int dist = min + level.getRandom().nextInt(Math.max(1, SursisConfig.SERVICE_MAX_DISTANCE.getAsInt() - min));
        BlockPos target = new BlockPos(origin.pos().getX() + (int) (Math.cos(angle) * dist), origin.pos().getY(), origin.pos().getZ() + (int) (Math.sin(angle) * dist));
        GlobalPos where = GlobalPos.of(level.dimension(), target);

        setState(player, state.withQuest(Optional.of(where), false));
        giveWarrant(player, where);
        stamp(player);
        player.sendSystemMessage(Component.translatable("sursis.desk.service.done", dist).withStyle(ChatFormatting.GOLD));
        return true;
    }

    private static boolean abandonService(ServerPlayer player) {
        if (!state(player).hasQuest()) return true;
        setState(player, state(player).withQuest(Optional.empty(), false));
        removeWarrants(player);
        stamp(player);
        player.sendSystemMessage(Component.translatable("sursis.desk.abandon.done").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (FateManager.ending(player) == Ending.NONE) DebtManager.adjustCredit(player, DebtManager.CREDIT_ABANDON);
        return true;
    }

    // ---------------------------------------------------------------- L'avis de recherche

    /** L'avis de recherche : une boussole qui pointe vers la cachette de l'âme fugitive, marquée pour être reconnue. */
    public static void giveWarrant(ServerPlayer player, GlobalPos where) {
        ItemStack warrant = new ItemStack(Items.COMPASS);
        warrant.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(where), false));
        warrant.set(DataComponents.CUSTOM_NAME, Component.translatable("sursis.warrant.name").withStyle(ChatFormatting.GOLD));
        warrant.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable("sursis.warrant.lore1").withStyle(ChatFormatting.GRAY),
                Component.translatable("sursis.warrant.lore2").withStyle(ChatFormatting.DARK_GRAY))));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(WARRANT_TAG, true);
        warrant.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        FateManager.give(player, warrant);
    }

    public static boolean isWarrant(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return stack.is(Items.COMPASS) && data != null && data.contains(WARRANT_TAG);
    }

    private static boolean hasWarrant(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isWarrant(inventory.getItem(i))) return true;
        }
        return isWarrant(player.containerMenu.getCarried());
    }

    /** Le service est terminé (ou abandonné) : l'avis de recherche est repris. */
    public static void removeWarrants(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isWarrant(inventory.getItem(i))) inventory.setItem(i, ItemStack.EMPTY);
        }
        if (isWarrant(player.containerMenu.getCarried())) player.containerMenu.setCarried(ItemStack.EMPTY);
        inventory.setChanged();
    }

    // ---------------------------------------------------------------- Le service : l'âme fugitive

    /** Fait apparaître l'âme fugitive quand son chasseur approche de la cachette. */
    public static void tickQuest(ServerPlayer player) {
        GuichetState state = state(player);
        if (state.questSpawned() || state.questTarget().isEmpty()) return;
        GlobalPos target = state.questTarget().get();
        if (player.level().dimension() != target.dimension()) return;
        double dx = player.getX() - target.pos().getX();
        double dz = player.getZ() - target.pos().getZ();
        if (dx * dx + dz * dz > 48 * 48) return;

        ServerLevel level = player.level();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.pos().getX(), target.pos().getZ());
        // Sous terre (ou dans le Nether), on reste à la hauteur du joueur pour ne pas la placer sur le plafond.
        if (level.dimensionType().hasCeiling() || Math.abs(y - player.getY()) > 30) y = player.getBlockY();
        FugitiveSoulEntity soul = SursisRegistry.FUGITIVE_SOUL.get().create(level, EntitySpawnReason.EVENT);
        if (soul == null) return;
        soul.snapTo(target.pos().getX() + 0.5, y, target.pos().getZ() + 0.5, 0f, 0f);
        soul.setHunter(player.getUUID());
        level.addFreshEntity(soul);
        setState(player, state.withQuest(state.questTarget(), true));
        player.sendSystemMessage(Component.translatable("sursis.quest.spotted").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }

    /** L'âme fugitive est capturée : remise sur la dette du chasseur (ou prime, s'il ne doit rien). */
    public static void completeService(MinecraftServer server, UUID hunter, @Nullable ServerPlayer player) {
        if (player == null) return; // chasseur hors ligne : la remise est perdue, mais la quête reste ouverte
        if (!state(player).hasQuest()) return; // service abandonné entre-temps
        setState(player, state(player).withQuest(Optional.empty(), false));
        removeWarrants(player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 0.7f);
        if (FateManager.ending(player) == Ending.NONE) DebtManager.adjustCredit(player, DebtManager.CREDIT_SERVICE);
        SoulDebt debt = DebtManager.get(player);
        if (!debt.inDebt()) {
            FateManager.give(player, new ItemStack(SursisRegistry.SOUL_SHARD.get(), SERVICE_BOUNTY));
            player.sendSystemMessage(Component.translatable("sursis.quest.done_no_debt", SERVICE_BOUNTY).withStyle(ChatFormatting.GOLD));
            return;
        }
        int cut = Math.max(1, debt.amount() * SursisConfig.SERVICE_DISCOUNT_PERCENT.getAsInt() / 100);
        player.sendSystemMessage(Component.translatable("sursis.quest.done", cut).withStyle(ChatFormatting.GOLD));
        DebtManager.forgive(player, cut);
    }

    /** L'âme fugitive est morte sans être capturée par un joueur : elle se reforme dans sa cachette. */
    public static void soulEscaped(@Nullable ServerPlayer player) {
        if (player == null || !state(player).hasQuest()) return;
        setState(player, state(player).withQuest(state(player).questTarget(), false));
        player.sendSystemMessage(Component.translatable("sursis.quest.escaped").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }

    // ---------------------------------------------------------------- Les cœurs en gage

    /** Applique (ou retire) le malus de vie correspondant aux cœurs laissés en gage. */
    public static void applyHeartPledge(ServerPlayer player) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) return;
        int hearts = DebtManager.get(player).pledgedHearts();
        maxHealth.removeModifier(HEART_MODIFIER);
        if (hearts > 0) {
            maxHealth.addPermanentModifier(new AttributeModifier(HEART_MODIFIER, -2.0 * hearts, AttributeModifier.Operation.ADD_VALUE));
        }
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    // ---------------------------------------------------------------- Outils

    private static boolean refuse(ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        return true;
    }

    /** Chaque formalité se conclut par un coup de tampon du Greffier. */
    /** Le Greffier tamponne, pour une action qui ne passe pas par ce fichier (contrat de prêt). */
    public static void stampNear(ServerPlayer player) {
        stamp(player);
    }

    private static void stamp(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 1.0f, 0.6f);
        for (ClerkEntity clerk : player.level().getEntitiesOfClass(ClerkEntity.class, player.getBoundingBox().inflate(16))) clerk.stamp();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Sursis.MODID, path);
    }

    private GuichetManager() {}
}
