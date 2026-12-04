package fr.sursis.bailiff;

import fr.sursis.registry.SursisRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

/** Estime la « valeur » d'un objet aux yeux d'un huissier. Les huissiers ne saisissent pas la terre. */
public final class ItemValue {
    /** En dessous de ce score, l'objet ne vaut pas le déplacement. */
    public static final int MIN_WORTH = 8;
    /** Valeur minimale d'un objet offert en pot-de-vin. */
    public static final int BRIBE_WORTH = 20;

    public static int of(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.is(SursisRegistry.SOUL_SHARD.get()) || stack.is(SursisRegistry.LEDGER.get())) return 0;

        int value = 0;
        if (stack.is(Items.NETHERITE_BLOCK) || stack.is(Items.NETHER_STAR) || stack.is(Items.ELYTRA)) value = 100;
        else if (stack.is(Items.DIAMOND_BLOCK) || stack.is(Items.EMERALD_BLOCK) || stack.is(Items.TOTEM_OF_UNDYING)) value = 60;
        else if (stack.is(Items.NETHERITE_INGOT) || stack.is(Items.NETHERITE_SCRAP) || stack.is(Items.ANCIENT_DEBRIS)) value = 50;
        else if (stack.is(Items.DIAMOND) || stack.is(Items.GOLD_BLOCK) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)) value = 30;
        else if (stack.is(Items.EMERALD) || stack.is(Items.IRON_BLOCK) || stack.is(Items.GOLDEN_APPLE)) value = 20;
        else if (stack.is(Items.GOLD_INGOT) || stack.is(Items.LAPIS_BLOCK) || stack.is(Items.REDSTONE_BLOCK)) value = 12;
        else if (stack.is(Items.IRON_INGOT)) value = 8;
        else {
            String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            if (path.contains("netherite")) value = 70;
            else if (path.contains("diamond")) value = 40;
            else if (path.contains("golden") || path.contains("gold")) value = 10;
            else if (path.contains("iron")) value = 6;
        }

        Rarity rarity = stack.getRarity();
        if (rarity == Rarity.EPIC) value += 40;
        else if (rarity == Rarity.RARE) value += 20;
        else if (rarity == Rarity.UNCOMMON) value += 8;
        if (stack.isEnchanted()) value += 15;

        // Une pile vaut un peu plus qu'un objet seul, sans que 64 lingots écrasent une épée enchantée.
        return value + Math.min(stack.getCount(), 16) * value / 16;
    }

    /** Index de l'emplacement le plus précieux d'un conteneur, ou -1 si rien ne vaut le coup. */
    public static int bestSlot(Container container) {
        int best = -1;
        int bestValue = MIN_WORTH - 1;
        for (int i = 0; i < container.getContainerSize(); i++) {
            int v = of(container.getItem(i));
            if (v > bestValue) {
                bestValue = v;
                best = i;
            }
        }
        return best;
    }

    /** Même chose pour une liste (les poches d'un joueur, sans l'armure portée). */
    public static int bestIndex(java.util.List<ItemStack> items) {
        int best = -1;
        int bestValue = MIN_WORTH - 1;
        for (int i = 0; i < items.size(); i++) {
            int v = of(items.get(i));
            if (v > bestValue) {
                bestValue = v;
                best = i;
            }
        }
        return best;
    }

    private ItemValue() {}
}
