package fr.sursis;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import fr.sursis.bailiff.BailiffManager;
import fr.sursis.collector.CollectorManager;
import fr.sursis.debt.DebtManager;
import fr.sursis.debt.SoulDebt;
import fr.sursis.fate.Ending;
import fr.sursis.fate.FateManager;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.world.item.ItemStack;
import fr.sursis.guichet.GuichetManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Commandes de test (opérateurs uniquement) :
 * /sursis dette <n>        fixe la dette à n âmes
 * /sursis echeance         fait expirer l'échéance tout de suite (déclenche une relance)
 * /sursis huissiers [n]    envoie n huissiers
 * /sursis solder           efface la dette, lève les scellés et rend les objets saisis
 * /sursis recouvreur       envoie le Recouvreur (il faut une dette en cours)
 * /sursis credit <note>    fixe la note du dossier de crédit (0 à 100)
 * /sursis guichet          convoque au Guichet des Trépassés
 * /sursis fin <fin>        impose une fin : aucune, affranchi, faucheur ou huissier
 * /sursis convocation      donne une convocation chez la Mort
 */
@EventBusSubscriber(modid = Sursis.MODID)
public final class SursisCommands {

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("sursis")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("dette")
                        .then(Commands.argument("ames", IntegerArgumentType.integer(0))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    int amount = IntegerArgumentType.getInteger(ctx, "ames");
                                    SoulDebt debt = DebtManager.get(player);
                                    long deadline = debt.inDebt() ? debt.deadline() : DebtManager.now(player) + 3 * DebtManager.TICKS_PER_DAY;
                                    DebtManager.set(player, amount == 0 ? debt.cleared() : debt.withAmount(amount).withDeadline(deadline));
                                    ctx.getSource().sendSuccess(() -> Component.literal("Dette fixée à " + amount + " âmes."), false);
                                    return 1;
                                })))
                .then(Commands.literal("echeance")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            SoulDebt debt = DebtManager.get(player);
                            if (!debt.inDebt()) {
                                ctx.getSource().sendFailure(Component.literal("Aucune dette en cours."));
                                return 0;
                            }
                            DebtManager.set(player, debt.withDeadline(DebtManager.now(player) - 1));
                            DebtManager.checkDeadline(player);
                            return 1;
                        }))
                .then(Commands.literal("huissiers")
                        .executes(ctx -> sendBailiffs(ctx.getSource(), 2))
                        .then(Commands.argument("nombre", IntegerArgumentType.integer(1, 10))
                                .executes(ctx -> sendBailiffs(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "nombre")))))
                .then(Commands.literal("solder")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            DebtManager.settle(player, 0);
                            return 1;
                        }))
                .then(Commands.literal("recouvreur")
                        .executes(ctx -> CollectorManager.dispatch(ctx.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("credit")
                        .then(Commands.argument("note", IntegerArgumentType.integer(0, 100))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    int target = IntegerArgumentType.getInteger(ctx, "note");
                                    DebtManager.adjustCredit(player, target - DebtManager.get(player).credit());
                                    return 1;
                                })))
                .then(Commands.literal("fin")
                        .then(Commands.literal("aucune").executes(ctx -> setEnding(ctx.getSource(), Ending.NONE)))
                        .then(Commands.literal("affranchi").executes(ctx -> setEnding(ctx.getSource(), Ending.REDEEMED)))
                        .then(Commands.literal("faucheur").executes(ctx -> setEnding(ctx.getSource(), Ending.REAPER)))
                        .then(Commands.literal("huissier").executes(ctx -> setEnding(ctx.getSource(), Ending.SERVANT))))
                .then(Commands.literal("convocation")
                        .executes(ctx -> {
                            FateManager.give(ctx.getSource().getPlayerOrException(), new ItemStack(SursisRegistry.CONVOCATION.get()));
                            return 1;
                        }))
                .then(Commands.literal("guichet")
                        .executes(ctx -> {
                            GuichetManager.summon(ctx.getSource().getPlayerOrException());
                            return 1;
                        })));
    }

    private static int setEnding(CommandSourceStack source, Ending ending) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        FateManager.set(player, FateManager.get(player).withEnding(ending));
        source.sendSuccess(() -> Component.literal("Fin imposée : ").append(ending.title()), false);
        return 1;
    }

    /** Sans dette, un huissier n'a rien à saisir et repartirait aussitôt : on prévient plutôt que de l'envoyer. */
    private static int sendBailiffs(CommandSourceStack source, int count) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!DebtManager.get(player).inDebt()) {
            source.sendFailure(Component.literal("Aucune dette en cours : les huissiers repartiraient aussitôt. Faites d'abord /sursis dette <n>."));
            return 0;
        }
        return BailiffManager.dispatch(player, count);
    }

    private SursisCommands() {}
}
