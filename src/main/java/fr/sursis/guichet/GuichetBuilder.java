package fr.sursis.guichet;

import fr.sursis.Sursis;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import com.mojang.serialization.Codec;

/**
 * Construit le bureau du Guichet des Trépassés, une seule fois, autour de (0, 64, 0).
 * Le joueur arrive au sud, le Greffier se tient derrière le comptoir au nord.
 */
public final class GuichetBuilder {
    public static final int FLOOR_Y = 63;
    /** Où le joueur apparaît, face au comptoir. */
    public static final BlockPos ARRIVAL = new BlockPos(0, FLOOR_Y + 1, 6);
    /** Où se tient le Greffier. */
    public static final BlockPos CLERK_POS = new BlockPos(0, FLOOR_Y + 1, -4);

    private static final int HALF_X = 7;
    private static final int MIN_Z = -9;
    private static final int MAX_Z = 9;
    private static final int HEIGHT = 7;

    /** Marqueur sauvegardé : le bureau a déjà été construit. */
    public static class Built extends SavedData {
        static final SavedDataType<Built> TYPE = new SavedDataType<>(
                Identifier.fromNamespaceAndPath(Sursis.MODID, "guichet_built"), Built::new, com.mojang.serialization.MapCodec.unitCodec(Built::new));
    }

    public static void ensureBuilt(ServerLevel level) {
        var storage = level.getDataStorage();
        if (storage.get(Built.TYPE) == null) {
            build(level);
            spawnClerk(level);
            Built marker = new Built();
            storage.set(Built.TYPE, marker);
            marker.setDirty();
        }
    }

    /**
     * Le Greffier est toujours à son poste : un remplaçant est nommé s'il a disparu, et les doublons sont renvoyés.
     * À n'appeler que lorsqu'un joueur est sur place depuis un moment (les entités du chunk sont alors chargées).
     */
    public static void checkClerk(ServerLevel level) {
        var clerks = level.getEntitiesOfClass(ClerkEntity.class, new net.minecraft.world.phys.AABB(CLERK_POS).inflate(24));
        if (clerks.isEmpty()) {
            spawnClerk(level);
            return;
        }
        for (int i = 1; i < clerks.size(); i++) clerks.get(i).discard();
        ClerkEntity clerk = clerks.get(0);
        if (clerk.blockPosition().distManhattan(CLERK_POS) > 1) {
            clerk.snapTo(CLERK_POS.getX() + 0.5, CLERK_POS.getY(), CLERK_POS.getZ() + 0.5, 0f, 0f);
        }
    }

    private static void spawnClerk(ServerLevel level) {
        ClerkEntity clerk = SursisRegistry.CLERK.get().create(level, EntitySpawnReason.EVENT);
        if (clerk == null) return;
        clerk.snapTo(CLERK_POS.getX() + 0.5, CLERK_POS.getY(), CLERK_POS.getZ() + 0.5, 0f, 0f);
        clerk.setYHeadRot(0f);
        level.addFreshEntity(clerk);
    }

    private static void build(ServerLevel level) {
        BlockState floorA = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState floorB = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState pillar = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState ceiling = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        for (int x = -HALF_X - 1; x <= HALF_X + 1; x++) {
            for (int z = MIN_Z - 1; z <= MAX_Z + 1; z++) {
                boolean edge = x == -HALF_X - 1 || x == HALF_X + 1 || z == MIN_Z - 1 || z == MAX_Z + 1;
                boolean corner = (x == -HALF_X - 1 || x == HALF_X + 1) && (z == MIN_Z - 1 || z == MAX_Z + 1);
                set(level, x, FLOOR_Y - 1, z, Blocks.BEDROCK.defaultBlockState());
                set(level, x, FLOOR_Y, z, edge ? wall : ((x + z) % 2 == 0 ? floorA : floorB));
                for (int y = FLOOR_Y + 1; y < FLOOR_Y + HEIGHT; y++) {
                    set(level, x, y, z, corner ? pillar : edge ? wall : air);
                }
                set(level, x, FLOOR_Y + HEIGHT, z, edge ? wall : ceiling);
                set(level, x, FLOOR_Y + HEIGHT + 1, z, Blocks.BEDROCK.defaultBlockState());
            }
        }

        int y = FLOOR_Y + 1;
        // Le comptoir, d'un mur à l'autre, avec un registre posé dessus.
        BlockState counter = Blocks.DARK_OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH);
        for (int x = -HALF_X; x <= HALF_X; x++) {
            set(level, x, y, -3, counter);
        }
        set(level, -2, y + 1, -3, Blocks.CANDLE.defaultBlockState());
        set(level, 2, y + 1, -3, Blocks.CANDLE.defaultBlockState());
        set(level, 3, y, -5, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, Direction.SOUTH));

        // Les archives : rayonnages et tonneaux contre le mur du fond.
        for (int x = -HALF_X; x <= HALF_X; x++) {
            for (int dy = 0; dy < 4; dy++) {
                BlockState shelf = (x + dy) % 3 == 0 ? Blocks.CHISELED_BOOKSHELF.defaultBlockState() : Blocks.BOOKSHELF.defaultBlockState();
                set(level, x, y + dy, MIN_Z, shelf);
            }
        }
        for (int x : new int[]{-HALF_X, -HALF_X + 1, HALF_X - 1, HALF_X}) {
            set(level, x, y, -7, Blocks.BARREL.defaultBlockState());
            set(level, x, y + 1, -7, Blocks.BARREL.defaultBlockState());
        }

        // La salle d'attente : bancs le long des murs.
        BlockState benchEast = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        BlockState benchWest = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
        for (int z = 1; z <= 7; z += 2) {
            set(level, -HALF_X, y, z, benchWest);
            set(level, HALF_X, y, z, benchEast);
        }

        // Éclairage : lanternes d'âmes suspendues et feux de camp des âmes dans les coins.
        BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (int x : new int[]{-4, 0, 4}) {
            for (int z : new int[]{-6, 0, 6}) {
                set(level, x, FLOOR_Y + HEIGHT - 1, z, lantern);
            }
        }
        set(level, -HALF_X, y, MAX_Z, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        set(level, HALF_X, y, MAX_Z, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        set(level, -HALF_X, y, -1, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        set(level, HALF_X, y, -1, Blocks.SOUL_CAMPFIRE.defaultBlockState());
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }

    private GuichetBuilder() {}
}
