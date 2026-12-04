package fr.sursis.bailiff;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.sursis.Sursis;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Les scellés posés par les huissiers dans une dimension : position du conteneur → débiteur concerné. */
public class SealData extends SavedData {
    private record Seal(BlockPos pos, UUID owner) {
        static final Codec<Seal> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Seal::pos),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Seal::owner)
        ).apply(i, Seal::new));
    }

    private static final Codec<SealData> CODEC = Seal.CODEC.listOf().xmap(SealData::new, SealData::toList);

    public static final SavedDataType<SealData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Sursis.MODID, "seals"), SealData::new, CODEC);

    private final Map<BlockPos, UUID> seals = new HashMap<>();

    public SealData() {}

    private SealData(List<Seal> list) {
        list.forEach(s -> seals.put(s.pos(), s.owner()));
    }

    private List<Seal> toList() {
        List<Seal> list = new ArrayList<>();
        seals.forEach((pos, owner) -> list.add(new Seal(pos, owner)));
        return list;
    }

    public static SealData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isSealed(BlockPos pos) {
        return seals.containsKey(pos);
    }

    public void seal(BlockPos pos, UUID owner) {
        seals.put(pos.immutable(), owner);
        setDirty();
    }

    public void unseal(BlockPos pos) {
        if (seals.remove(pos) != null) setDirty();
    }

    /** Retire tous les scellés d'un débiteur. Renvoie le nombre de scellés levés. */
    public int unsealAll(UUID owner) {
        int before = seals.size();
        seals.values().removeIf(owner::equals);
        int removed = before - seals.size();
        if (removed > 0) setDirty();
        return removed;
    }

    public Map<BlockPos, UUID> all() {
        return seals;
    }
}
