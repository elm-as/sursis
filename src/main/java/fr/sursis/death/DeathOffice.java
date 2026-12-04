package fr.sursis.death;

import fr.sursis.Sursis;
import fr.sursis.guichet.GuichetBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Le Bureau de la Mort : une salle ronde construite au nord du Guichet, hors de vue.
 * On n'y entre que sur convocation, par le formulaire du Greffier ; une porte scellée
 * dans le mur des archives rappelle qu'elle existe.
 */
public final class DeathOffice {
    private static final int FLOOR_Y = GuichetBuilder.FLOOR_Y;
    public static final BlockPos CENTER = new BlockPos(0, FLOOR_Y + 1, -50);
    private static final int RADIUS = 15;
    private static final int HEIGHT = 14;
    /** Où arrivent les adversaires, au sud de la salle, face au trône. */
    public static final BlockPos ENTRY = new BlockPos(0, FLOOR_Y + 1, CENTER.getZ() + RADIUS - 2);
    /** Où se tient la Mort au début du combat. */
    public static final BlockPos THRONE = new BlockPos(0, FLOOR_Y + 1, CENTER.getZ() - RADIUS + 4);

    /** Marqueur sauvegardé : le bureau a déjà été construit (indépendant du Guichet, pour les mondes existants). */
    public static class Built extends SavedData {
        static final SavedDataType<Built> TYPE = new SavedDataType<>(
                Identifier.fromNamespaceAndPath(Sursis.MODID, "death_office_built_v2"), Built::new, com.mojang.serialization.MapCodec.unitCodec(Built::new));
    }

    public static void ensureBuilt(ServerLevel level) {
        var storage = level.getDataStorage();
        if (storage.get(Built.TYPE) != null) return;
        build(level);
        sealedDoor(level);
        Built marker = new Built();
        storage.set(Built.TYPE, marker);
        marker.setDirty();
    }

    /** Le joueur se trouve-t-il dans la salle ? (On suppose qu'il est déjà dans la dimension du Guichet.) */
    public static boolean isInside(ServerPlayer player) {
        double dx = player.getX() - (CENTER.getX() + 0.5);
        double dz = player.getZ() - (CENTER.getZ() + 0.5);
        return dx * dx + dz * dz <= (RADIUS + 1) * (RADIUS + 1) && player.getY() > FLOOR_Y - 2 && player.getY() < FLOOR_Y + HEIGHT + 2;
    }

    /** Ramène une position à l'intérieur de la salle (pour les téléportations de la Mort). */
    public static BlockPos clampInside(BlockPos pos) {
        double dx = pos.getX() - CENTER.getX();
        double dz = pos.getZ() - CENTER.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double max = RADIUS - 2;
        if (dist > max) {
            dx = dx / dist * max;
            dz = dz / dist * max;
        }
        return new BlockPos(CENTER.getX() + Mth.floor(dx), FLOOR_Y + 1, CENTER.getZ() + Mth.floor(dz));
    }

    private static void build(ServerLevel level) {
        BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
        BlockState wall = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState floorA = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState floorB = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState ring = Blocks.SOUL_SOIL.defaultBlockState();
        BlockState ceiling = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int cx = CENTER.getX();
        int cz = CENTER.getZ();

        for (int x = -RADIUS - 2; x <= RADIUS + 2; x++) {
            for (int z = -RADIUS - 2; z <= RADIUS + 2; z++) {
                double d = Math.sqrt(x * x + z * z);
                boolean inside = d <= RADIUS;
                set(level, cx + x, FLOOR_Y - 1, cz + z, bedrock);
                BlockState floor = !inside ? wall
                        : Math.abs(d - 9) < 0.5 ? ring
                        : (Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0) ? floorB : floorA;
                set(level, cx + x, FLOOR_Y, cz + z, floor);
                for (int y = FLOOR_Y + 1; y < FLOOR_Y + HEIGHT; y++) {
                    set(level, cx + x, y, cz + z, inside ? air : wall);
                }
                set(level, cx + x, FLOOR_Y + HEIGHT, cz + z, inside ? ceiling : wall);
                set(level, cx + x, FLOOR_Y + HEIGHT + 1, cz + z, bedrock);
            }
        }

        // Huit colonnes autour de la salle, coiffées de feux des âmes.
        // Décalées d'un demi-pas : aucune ne bouche l'entrée ni le trône, qui sont sur l'axe nord-sud.
        for (int i = 0; i < 8; i++) {
            double angle = (i + 0.5) * Math.PI / 4;
            int x = cx + (int) Math.round(Math.cos(angle) * (RADIUS - 3));
            int z = cz + (int) Math.round(Math.sin(angle) * (RADIUS - 3));
            for (int y = FLOOR_Y + 1; y < FLOOR_Y + 5; y++) set(level, x, y, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            set(level, x, FLOOR_Y + 5, z, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        }

        // Le trône et le bureau de la Mort, au nord.
        int tz = THRONE.getZ() - 2;
        set(level, cx, FLOOR_Y + 1, tz, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        for (int y = FLOOR_Y + 1; y < FLOOR_Y + 5; y++) {
            set(level, cx - 1, y, tz - 1, Blocks.CRYING_OBSIDIAN.defaultBlockState());
            set(level, cx + 1, y, tz - 1, Blocks.CRYING_OBSIDIAN.defaultBlockState());
            set(level, cx, y, tz - 1, Blocks.OBSIDIAN.defaultBlockState());
        }
        set(level, cx, FLOOR_Y + 5, tz - 1, Blocks.WITHER_SKELETON_SKULL.defaultBlockState());
        for (int x = -3; x <= 3; x++) {
            if (x == 0) continue;
            set(level, cx + x, FLOOR_Y + 1, tz + 1, Blocks.CHISELED_BOOKSHELF.defaultBlockState());
        }

        // Lanternes suspendues.
        BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (int x = -8; x <= 8; x += 8) {
            for (int z = -8; z <= 8; z += 8) set(level, cx + x, FLOOR_Y + HEIGHT - 1, cz + z, lantern);
        }
    }

    /** Une porte scellée au fond des archives du Guichet, derrière le comptoir. */
    private static void sealedDoor(ServerLevel level) {
        int wallZ = -10;
        for (int x = -2; x <= 2; x++) {
            for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 5; y++) {
                boolean frame = Math.abs(x) == 2 || y == FLOOR_Y + 5;
                set(level, x, y, wallZ, frame ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.SCULK.defaultBlockState());
                // Les rayonnages devant la porte sont retirés pour la laisser voir.
                if (Math.abs(x) <= 1 && y <= FLOOR_Y + 4) set(level, x, y, wallZ + 1, Blocks.AIR.defaultBlockState());
            }
        }
        set(level, 0, FLOOR_Y + 3, wallZ, Blocks.WITHER_SKELETON_SKULL.defaultBlockState()
                .setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, 0));
        set(level, -1, FLOOR_Y + 1, wallZ + 1, Blocks.IRON_CHAIN.defaultBlockState());
        set(level, 1, FLOOR_Y + 1, wallZ + 1, Blocks.IRON_CHAIN.defaultBlockState());
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }

    private DeathOffice() {}
}
