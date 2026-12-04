package fr.sursis.registry;

import fr.sursis.Sursis;
import fr.sursis.bailiff.BailiffEntity;
import fr.sursis.block.PaymentUrnBlock;
import fr.sursis.collector.CollectorEntity;
import fr.sursis.death.DeathEntity;
import fr.sursis.fate.Fate;
import fr.sursis.item.SealBreakerItem;
import fr.sursis.debt.SoulDebt;
import fr.sursis.guichet.ClerkEntity;
import fr.sursis.guichet.FugitiveSoulEntity;
import fr.sursis.guichet.GuichetState;
import fr.sursis.item.LedgerItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class SursisRegistry {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Sursis.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Sursis.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Sursis.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(Sursis.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Sursis.MODID);

    // Données : la dette du joueur, sauvegardée, conservée à la mort et synchronisée avec son client uniquement.
    public static final Supplier<AttachmentType<SoulDebt>> SOUL_DEBT = ATTACHMENTS.register("soul_debt", () ->
            AttachmentType.builder(() -> SoulDebt.NONE)
                    .serialize(SoulDebt.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, SoulDebt.STREAM_CODEC)
                    .build());

    // Données : ce que le Guichet sait du joueur (retour, convocation, service en cours). Synchronisé pour le HUD.
    public static final Supplier<AttachmentType<GuichetState>> GUICHET_STATE = ATTACHMENTS.register("guichet_state", () ->
            AttachmentType.builder(() -> GuichetState.EMPTY)
                    .serialize(GuichetState.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.fromCodec(GuichetState.CODEC.codec()))
                    .build());

    // Données : la fin obtenue par le joueur et sa progression vers la Mort. Synchronisé pour le HUD.
    public static final Supplier<AttachmentType<Fate>> FATE = ATTACHMENTS.register("fate", () ->
            AttachmentType.builder(() -> Fate.NONE)
                    .serialize(Fate.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.fromCodec(Fate.CODEC.codec()))
                    .build());

    // Entités
    public static final DeferredHolder<EntityType<?>, EntityType<BailiffEntity>> BAILIFF = ENTITIES.registerEntityType("bailiff",
            BailiffEntity::new, MobCategory.MISC, b -> b.sized(0.6f, 1.99f).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<ClerkEntity>> CLERK = ENTITIES.registerEntityType("clerk",
            ClerkEntity::new, MobCategory.MISC, b -> b.sized(0.6f, 1.99f).clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<FugitiveSoulEntity>> FUGITIVE_SOUL = ENTITIES.registerEntityType("fugitive_soul",
            FugitiveSoulEntity::new, MobCategory.MISC, b -> b.sized(0.6f, 1.99f).clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<CollectorEntity>> COLLECTOR = ENTITIES.registerEntityType("collector",
            CollectorEntity::new, MobCategory.MISC, b -> b.sized(0.8f, 2.6f).clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<DeathEntity>> DEATH = ENTITIES.registerEntityType("death",
            DeathEntity::new, MobCategory.MISC, b -> b.sized(0.9f, 3.0f).fireImmune().clientTrackingRange(12));

    // Blocs
    public static final DeferredBlock<PaymentUrnBlock> PAYMENT_URN = BLOCKS.registerBlock("payment_urn", PaymentUrnBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(3.0f, 1200.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().noOcclusion());

    // Items
    public static final DeferredItem<Item> SOUL_SHARD = ITEMS.registerSimpleItem("soul_shard", p -> p.rarity(Rarity.UNCOMMON));
    public static final DeferredItem<LedgerItem> LEDGER = ITEMS.registerItem("ledger", LedgerItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<SealBreakerItem> SEAL_BREAKER = ITEMS.registerItem("seal_breaker", SealBreakerItem::new, p -> p.rarity(Rarity.RARE));
    public static final DeferredItem<Item> CONVOCATION = ITEMS.registerSimpleItem("convocation", p -> p.rarity(Rarity.EPIC).stacksTo(1).fireResistant());
    public static final DeferredItem<BlockItem> PAYMENT_URN_ITEM = ITEMS.registerSimpleBlockItem("payment_urn", PAYMENT_URN);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("sursis", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.sursis"))
            .icon(() -> SOUL_SHARD.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(SOUL_SHARD.get());
                out.accept(LEDGER.get());
                out.accept(SEAL_BREAKER.get());
                out.accept(CONVOCATION.get());
                out.accept(PAYMENT_URN_ITEM.get());
            }).build());

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
        ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(SursisRegistry::registerAttributes);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BAILIFF.get(), BailiffEntity.createAttributes().build());
        event.put(CLERK.get(), ClerkEntity.createAttributes().build());
        event.put(FUGITIVE_SOUL.get(), FugitiveSoulEntity.createAttributes().build());
        event.put(COLLECTOR.get(), CollectorEntity.createAttributes().build());
        event.put(DEATH.get(), DeathEntity.createAttributes().build());
    }

    private SursisRegistry() {}
}
