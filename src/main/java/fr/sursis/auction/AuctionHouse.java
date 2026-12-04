package fr.sursis.auction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.sursis.Sursis;
import fr.sursis.bailiff.ItemValue;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * La Salle des ventes du Guichet : tous les objets saisis par les huissiers, rachetables en éclats d'âme.
 * Stockée avec l'Overworld. Lit aussi l'ancien format des saisies (V0.2 et V0.3).
 */
public class AuctionHouse extends SavedData {
    /** Un lot : un objet saisi, son ancien propriétaire et son numéro. */
    public record Lot(int id, UUID owner, String ownerName, ItemStack stack) {
        static final Codec<Lot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("id").forGetter(Lot::id),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Lot::owner),
                Codec.STRING.optionalFieldOf("owner_name", "?").forGetter(Lot::ownerName),
                ItemStack.CODEC.fieldOf("item").forGetter(Lot::stack)
        ).apply(i, Lot::new));

        /** Prix de base en âmes, avant la mention du dossier de crédit. */
        public int basePrice() {
            return Math.max(1, ItemValue.of(stack) / 5);
        }
    }

    private static final Codec<AuctionHouse> CURRENT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("next_id").forGetter(h -> h.nextId),
            Lot.CODEC.listOf().fieldOf("lots").forGetter(h -> h.lots)
    ).apply(i, AuctionHouse::new));

    /** Ancien format : propriétaire → objets saisis. */
    private static final Codec<AuctionHouse> LEGACY = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.CODEC.listOf())
            .xmap(AuctionHouse::fromLegacy, h -> Map.of());

    private static final Codec<AuctionHouse> CODEC = Codec.withAlternative(CURRENT, LEGACY);

    public static final SavedDataType<AuctionHouse> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Sursis.MODID, "seizures"), AuctionHouse::new, CODEC);

    private int nextId = 1;
    private final List<Lot> lots = new ArrayList<>();

    public AuctionHouse() {}

    private AuctionHouse(int nextId, List<Lot> lots) {
        this.nextId = nextId;
        this.lots.addAll(lots);
    }

    private static AuctionHouse fromLegacy(Map<UUID, List<ItemStack>> legacy) {
        AuctionHouse house = new AuctionHouse();
        legacy.forEach((owner, items) -> items.forEach(stack -> house.lots.add(new Lot(house.nextId++, owner, "?", stack))));
        house.setDirty();
        return house;
    }

    public static AuctionHouse get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void add(UUID owner, String ownerName, ItemStack stack) {
        lots.add(new Lot(nextId++, owner, ownerName, stack.copy()));
        setDirty();
    }

    public List<Lot> lots() {
        return lots;
    }

    public Optional<Lot> find(int id) {
        return lots.stream().filter(l -> l.id() == id).findFirst();
    }

    public void remove(Lot lot) {
        if (lots.remove(lot)) setDirty();
    }

    public long countOwnedBy(UUID owner) {
        return lots.stream().filter(l -> l.owner().equals(owner)).count();
    }
}
