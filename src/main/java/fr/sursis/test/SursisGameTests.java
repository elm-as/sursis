package fr.sursis.test;

import com.mojang.authlib.GameProfile;
import fr.sursis.Sursis;
import fr.sursis.SursisConfig;
import fr.sursis.bailiff.BailiffEntity;
import fr.sursis.bailiff.SealData;
import fr.sursis.collector.CollectorEntity;
import fr.sursis.death.DeathEntity;
import fr.sursis.debt.DebtManager;
import fr.sursis.debt.SoulDebt;
import fr.sursis.fate.Ending;
import fr.sursis.fate.FateManager;
import fr.sursis.guichet.FugitiveSoulEntity;
import fr.sursis.guichet.GuichetManager;
import fr.sursis.guichet.GuichetState;
import fr.sursis.guichet.HelpDesk;
import fr.sursis.registry.SursisRegistry;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Tests automatiques du mod, lancés par runGameTestServer.
 * Chaque test a son propre environnement : les lots s'exécutent l'un après l'autre,
 * ce qui évite qu'un Faucheur créé par un test touche la part d'un remboursement d'un autre test.
 */
public final class SursisGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, Sursis.MODID);
    private static final List<Entry> TESTS = new ArrayList<>();
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private record Entry(String name, int maxTicks, ResourceKey<Consumer<GameTestHelper>> key) {}

    public static void register(IEventBus modBus) {
        test("loan_on_death", 20, SursisGameTests::loanOnDeath);
        test("pay_and_settle", 20, SursisGameTests::payAndSettle);
        test("pay_for_another", 20, SursisGameTests::payForAnother);
        test("reaper_cut", 20, SursisGameTests::reaperCut);
        test("endings_on_death", 20, SursisGameTests::endingsOnDeath);
        test("frozen_debt", 20, SursisGameTests::frozenDebt);
        test("servitude_wipes_debt", 20, SursisGameTests::servitudeWipesDebt);
        test("crown", 20, SursisGameTests::crown);
        test("warrant_removed_on_capture", 40, SursisGameTests::warrantRemovedOnCapture);
        test("soul_escapes", 40, SursisGameTests::soulEscapes);
        test("bailiff_leaves_without_debt", 200, SursisGameTests::bailiffLeavesWithoutDebt);
        test("bailiff_seizes_chest", 600, SursisGameTests::bailiffSeizesChest);
        test("collector_convocation", 40, SursisGameTests::collectorConvocation);
        test("death_phases", 100, SursisGameTests::deathPhases);

        FUNCTIONS.register(modBus);
        modBus.addListener(SursisGameTests::registerInstances);
    }

    private static void test(String name, int maxTicks, Consumer<GameTestHelper> function) {
        FUNCTIONS.register(name, () -> function);
        TESTS.add(new Entry(name, maxTicks, ResourceKey.create(Registries.TEST_FUNCTION, id(name))));
    }

    private static void registerInstances(RegisterGameTestsEvent event) {
        for (Entry entry : TESTS) {
            Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("env/" + entry.name()));
            event.registerTest(id(entry.name()), new FunctionGameTestInstance(entry.key(),
                    new TestData<>(environment, EMPTY_STRUCTURE, entry.maxTicks(), 0, true)));
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Sursis.MODID, path);
    }

    // ---------------------------------------------------------------- Outils

    private static int playerCount;

    /** Un faux joueur en survie (celui de Minecraft est en créatif, et le mod ignore les joueurs en créatif). */
    private static ServerPlayer survivor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "testeur" + (++playerCount));
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        Vec3 pos = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        player.teleportTo(level, pos.x, pos.y, pos.z, java.util.Set.of(), 0f, 0f, true);
        return player;
    }

    private static void leave(ServerPlayer... players) {
        for (ServerPlayer player : players) player.level().getServer().getPlayerList().remove(player);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) throw helper.assertionException(Component.literal(message));
    }

    private static int count(ServerPlayer player, Item item) {
        int total = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) total += inventory.getItem(i).getCount();
        }
        return total;
    }

    private static void setDebt(ServerPlayer player, int amount) {
        SoulDebt debt = DebtManager.get(player);
        DebtManager.set(player, debt.withAmount(amount).withDeadline(DebtManager.now(player) + 3 * DebtManager.TICKS_PER_DAY));
    }

    // ---------------------------------------------------------------- La dette

    private static void loanOnDeath(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        try {
            DebtManager.takeLoan(player);
            SoulDebt debt = DebtManager.get(player);
            check(helper, debt.amount() == SursisConfig.BASE_LOAN.getAsInt(), "Premier prêt : " + debt.amount() + " âmes au lieu de " + SursisConfig.BASE_LOAN.getAsInt());
            check(helper, debt.deaths() == 1, "Le prêt devrait compter une mort");
            check(helper, debt.deadline() > DebtManager.now(player), "L'échéance devrait être dans le futur");
            ResourceKey<Recipe<?>> urn = ResourceKey.create(Registries.RECIPE, id("payment_urn"));
            check(helper, player.getRecipeBook().contains(urn), "La recette de l'Urne devrait être débloquée au premier prêt");
            DebtManager.takeLoan(player);
            int second = SursisConfig.BASE_LOAN.getAsInt() + SursisConfig.LOAN_INCREASE.getAsInt();
            check(helper, DebtManager.get(player).amount() == SursisConfig.BASE_LOAN.getAsInt() + second, "Le second prêt devrait coûter " + second);
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    private static void payAndSettle(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        try {
            setDebt(player, 10);
            int used = DebtManager.pay(player, 15);
            check(helper, used == 10, "Il fallait utiliser 10 éclats, pas " + used);
            check(helper, !DebtManager.get(player).inDebt(), "La dette devrait être soldée");
            check(helper, DebtManager.get(player).credit() == SoulDebt.DEFAULT_CREDIT + DebtManager.CREDIT_PAID_ON_TIME,
                    "Payer à temps devrait améliorer la note");
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    private static void payForAnother(GameTestHelper helper) {
        ServerPlayer helperPlayer = survivor(helper);
        ServerPlayer debtor = survivor(helper);
        try {
            setDebt(debtor, 30);
            helperPlayer.getInventory().add(new ItemStack(SursisRegistry.SOUL_SHARD.get(), 20));
            HelpDesk.handle(helperPlayer, HelpDesk.ACTION_PAY, StringTag.valueOf(debtor.getUUID().toString()));
            check(helper, DebtManager.get(debtor).amount() == 10, "La dette du débiteur devrait passer à 10, elle vaut " + DebtManager.get(debtor).amount());
            check(helper, count(helperPlayer, SursisRegistry.SOUL_SHARD.get()) == 0, "Les 20 éclats du payeur devraient être partis");
            check(helper, DebtManager.get(helperPlayer).credit() == SoulDebt.DEFAULT_CREDIT + DebtManager.CREDIT_SOLIDARITY, "La caution devrait améliorer la note du payeur");
            helper.succeed();
        } finally {
            leave(helperPlayer, debtor);
        }
    }

    // ---------------------------------------------------------------- Les fins

    private static void reaperCut(GameTestHelper helper) {
        ServerPlayer reaper = survivor(helper);
        ServerPlayer payer = survivor(helper);
        try {
            FateManager.set(reaper, FateManager.get(reaper).withEnding(Ending.REAPER));
            setDebt(payer, 50);
            DebtManager.pay(payer, 50);
            int expected = 50 * SursisConfig.REAPER_SHARE_PERCENT.getAsInt() / 100;
            check(helper, count(reaper, SursisRegistry.SOUL_SHARD.get()) == expected, "Le Faucheur devrait toucher " + expected + " éclats");
            helper.succeed();
        } finally {
            leave(reaper, payer);
        }
    }

    private static void endingsOnDeath(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        try {
            check(helper, !FateManager.onDeath(player), "Sans fin, la mort doit donner un prêt");
            FateManager.set(player, FateManager.get(player).withEnding(Ending.REDEEMED));
            check(helper, FateManager.onDeath(player), "Un affranchi ne doit plus contracter de prêt");
            check(helper, !FateManager.summonedOnDeath(player), "Un affranchi ne doit plus être convoqué");
            FateManager.set(player, FateManager.get(player).withEnding(Ending.SERVANT));
            FateManager.onDeath(player);
            FateManager.onDeath(player);
            check(helper, FateManager.get(player).shifts() == 2, "Chaque mort d'un huissier doit compter un service");
            check(helper, FateManager.summonedOnDeath(player), "Un huissier doit être rappelé au bureau");
            check(helper, !DebtManager.get(player).inDebt(), "Aucune dette ne doit apparaître");
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    private static void frozenDebt(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        try {
            FateManager.set(player, FateManager.get(player).withEnding(Ending.SERVANT));
            DebtManager.addPenalty(player, 15, "sursis.bailiff.outrage");
            check(helper, !DebtManager.get(player).inDebt(), "Un huissier ne doit pas recevoir d'amende");
            DebtManager.set(player, DebtManager.get(player).withAmount(20).withDeadline(DebtManager.now(player) - 1));
            DebtManager.checkDeadline(player);
            check(helper, DebtManager.get(player).reminders() == 0, "Un huissier ne doit pas recevoir de relance");
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    private static void servitudeWipesDebt(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        try {
            setDebt(player, 250);
            DebtManager.set(player, DebtManager.get(player).pledgeHeart(0));
            GuichetManager.applyHeartPledge(player);
            check(helper, player.getAttributeValue(Attributes.MAX_HEALTH) == 18.0, "Le cœur en gage devrait retirer 2 points de vie");
            FateManager.enslave(player);
            check(helper, FateManager.ending(player) == Ending.SERVANT, "Le joueur devrait être huissier");
            check(helper, !DebtManager.get(player).inDebt(), "La dette devrait être effacée");
            check(helper, player.getAttributeValue(Attributes.MAX_HEALTH) == 20.0, "Le cœur en gage devrait être rendu");
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    private static void crown(GameTestHelper helper) {
        ServerPlayer winner = survivor(helper);
        ServerPlayer freed = survivor(helper);
        try {
            setDebt(winner, 40);
            FateManager.set(freed, FateManager.get(freed).withEnding(Ending.REDEEMED));
            FateManager.crown(winner);
            FateManager.crown(freed);
            check(helper, FateManager.ending(winner) == Ending.REAPER, "Le vainqueur devrait devenir Faucheur");
            check(helper, !DebtManager.get(winner).inDebt(), "La dette du vainqueur devrait être effacée");
            check(helper, FateManager.ending(freed) == Ending.REDEEMED, "Un affranchi doit garder son titre");
            helper.succeed();
        } finally {
            leave(winner, freed);
        }
    }

    // ---------------------------------------------------------------- L'âme fugitive

    private static ServerPlayer hunter(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        setDebt(player, 40);
        GlobalPos target = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(1, 1, 1)));
        GuichetManager.setState(player, GuichetState.EMPTY.withQuest(Optional.of(target), true));
        GuichetManager.giveWarrant(player, target);
        return player;
    }

    private static void warrantRemovedOnCapture(GameTestHelper helper) {
        ServerPlayer player = hunter(helper);
        check(helper, count(player, Items.COMPASS) == 1, "L'avis de recherche devrait être dans l'inventaire");
        FugitiveSoulEntity soul = helper.spawn(SursisRegistry.FUGITIVE_SOUL.get(), new BlockPos(2, 1, 2));
        soul.setHunter(player.getUUID());
        soul.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000f);
        helper.runAfterDelay(2, () -> {
            try {
                check(helper, count(player, Items.COMPASS) == 0, "La boussole devrait avoir été reprise");
                check(helper, !GuichetManager.state(player).hasQuest(), "Le service devrait être terminé");
                check(helper, DebtManager.get(player).amount() == 20, "La remise de 50 % devrait ramener la dette à 20, elle vaut " + DebtManager.get(player).amount());
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }

    private static void soulEscapes(GameTestHelper helper) {
        ServerPlayer player = hunter(helper);
        FugitiveSoulEntity soul = helper.spawn(SursisRegistry.FUGITIVE_SOUL.get(), new BlockPos(2, 1, 2));
        soul.setHunter(player.getUUID());
        soul.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000f);
        helper.runAfterDelay(2, () -> {
            try {
                check(helper, GuichetManager.state(player).hasQuest(), "Le service doit continuer si l'âme meurt sans capture");
                check(helper, !GuichetManager.state(player).questSpawned(), "L'âme doit pouvoir réapparaître dans sa cachette");
                check(helper, count(player, Items.COMPASS) == 1, "La boussole doit rester");
                check(helper, DebtManager.get(player).amount() == 40, "Aucune remise sans capture");
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }

    // ---------------------------------------------------------------- Les huissiers

    private static void bailiffLeavesWithoutDebt(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        BailiffEntity bailiff = helper.spawn(SursisRegistry.BAILIFF.get(), new BlockPos(2, 1, 2));
        bailiff.assignTo(player);
        helper.succeedWhen(() -> {
            check(helper, bailiff.isRemoved(), "L'huissier devrait repartir quand il n'y a rien à recouvrer");
            leave(player);
        });
    }

    private static void bailiffSeizesChest(GameTestHelper helper) {
        ServerPlayer debtor = survivor(helper);
        ServerPlayer servant = survivor(helper);
        FateManager.set(servant, FateManager.get(servant).withEnding(Ending.SERVANT));
        setDebt(debtor, 30);
        for (int x = -1; x <= 6; x++) {
            for (int z = -1; z <= 6; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        }
        BlockPos chestPos = new BlockPos(5, 1, 5);
        helper.setBlock(chestPos, Blocks.CHEST);
        Container chest = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(chestPos));
        chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
        BailiffEntity bailiff = helper.spawn(SursisRegistry.BAILIFF.get(), new BlockPos(1, 1, 1));
        bailiff.assignTo(debtor);
        helper.succeedWhen(() -> {
            check(helper, SealData.get(helper.getLevel()).isSealed(helper.absolutePos(chestPos)), "Le coffre devrait être scellé");
            check(helper, chest.getItem(0).isEmpty(), "Les diamants devraient être saisis");
            check(helper, count(servant, SursisRegistry.SOUL_SHARD.get()) == SursisConfig.SERVANT_COMMISSION.getAsInt(),
                    "L'huissier joueur devrait toucher sa commission");
            SealData.get(helper.getLevel()).unsealAll(debtor.getUUID());
            leave(debtor, servant);
        });
    }

    // ---------------------------------------------------------------- Le Recouvreur et la Mort

    private static void collectorConvocation(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        setDebt(player, 100);
        FateManager.set(player, new fr.sursis.fate.Fate(Ending.NONE, SursisConfig.CONVOCATION_DEFEATS.getAsInt() - 1, 0));
        CollectorEntity collector = helper.spawn(SursisRegistry.COLLECTOR.get(), new BlockPos(2, 1, 2));
        collector.assignTo(player);
        collector.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10_000f);
        helper.runAfterDelay(2, () -> {
            try {
                check(helper, count(player, SursisRegistry.CONVOCATION.get()) == 1, "La convocation devrait être envoyée");
                int expected = 100 - 100 * SursisConfig.COLLECTOR_DISCOUNT_PERCENT.getAsInt() / 100;
                check(helper, DebtManager.get(player).amount() == expected, "La dette devrait valoir " + expected + ", elle vaut " + DebtManager.get(player).amount());
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }

    private static void deathPhases(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DeathEntity death = helper.spawn(SursisRegistry.DEATH.get(), new BlockPos(2, 1, 2));
        death.prepare();
        float max = death.getMaxHealth();
        check(helper, max == SursisConfig.DEATH_HEALTH.getAsInt(), "La Mort devrait avoir " + SursisConfig.DEATH_HEALTH.getAsInt() + " PV");
        death.hurtServer(level, level.damageSources().inFire(), 50f);
        check(helper, death.getHealth() == max, "Le feu ne doit pas blesser la Mort");
        ServerPlayer player = survivor(helper);
        death.setHealth(max * 0.5f);
        helper.runAfterDelay(20, () -> {
            check(helper, death.phase() == 2, "À mi-vie, la Mort devrait passer en phase 2 (phase " + death.phase() + ")");
            death.setHealth(max * 0.2f);
            helper.runAfterDelay(20, () -> {
                try {
                    check(helper, death.phase() == 3, "À 20 % de vie, la Mort devrait passer en phase 3");
                    death.hurtServer(level, player.damageSources().playerAttack(player), 10f);
                    check(helper, death.getHealth() < max * 0.2f, "Un joueur doit pouvoir blesser la Mort");
                    death.discard();
                    helper.succeed();
                } finally {
                    leave(player);
                }
            });
        });
    }

    private SursisGameTests() {}
}
