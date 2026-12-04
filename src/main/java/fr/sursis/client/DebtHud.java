package fr.sursis.client;

import fr.sursis.bailiff.BailiffEntity;
import fr.sursis.debt.DebtManager;
import fr.sursis.debt.SoulDebt;
import fr.sursis.fate.Ending;
import fr.sursis.guichet.GuichetState;
import net.minecraft.core.GlobalPos;
import fr.sursis.registry.SursisRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Le panneau de dette, en haut à gauche (le haut à droite est réservé aux effets de potion) :
 * âmes dues, compte à rebours, éclats en poche avec barre de progression, relances, alerte huissiers.
 */
public final class DebtHud {
    private static final int MARGIN = 4;
    private static final int PADDING = 4;
    private static final int LINE = 10;
    private static final int BAR_HEIGHT = 3;

    private static final int PURPLE = 0xFFB57EDC;
    private static final int GREY = 0xFFAAAAAA;
    private static final int RED = 0xFFFF5555;
    private static final int DARK_RED = 0xFFAA0000;
    private static final int CYAN = 0xFF5FE3EF;
    private static final int GREEN = 0xFF55FF55;

    /** Le nombre d'huissiers proches est recalculé deux fois par seconde, pas à chaque image. */
    private static long lastScan = -1;
    private static int nearbyBailiffs;

    private record Line(Component text, int color) {}

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        // F1 masque l'interface : le panneau de dette aussi.
        if (player == null || mc.gui.hud.isHidden()) return;

        SoulDebt debt = player.getData(SursisRegistry.SOUL_DEBT);
        long now = player.level().getGameTime();
        scanBailiffs(player, now);
        GuichetState guichet = player.getData(SursisRegistry.GUICHET_STATE);
        boolean quest = guichet.hasQuest();
        Ending ending = player.getData(SursisRegistry.FATE).ending();
        if (!debt.inDebt() && nearbyBailiffs == 0 && !quest) return;

        boolean blink = (now / 10) % 2 == 0;
        int carried = countShards(player);
        List<Line> lines = new ArrayList<>();
        if (ending.isFinal()) lines.add(new Line(ending.title(), ending.color));
        int barAfter = lines.size() + 2; // la barre suit la ligne des éclats en poche

        if (debt.inDebt()) {
            long left = debt.deadline() - now;
            lines.add(new Line(Component.translatable("sursis.hud.amount", debt.amount()), PURPLE));
            if (left <= 0) {
                lines.add(new Line(Component.translatable("sursis.hud.overdue"), blink ? RED : DARK_RED));
            } else {
                int color = left < DebtManager.TICKS_PER_DAY ? (blink ? RED : DARK_RED) : GREY;
                lines.add(new Line(Component.translatable("sursis.hud.deadline", DebtManager.formatTime(left)), color));
            }
            lines.add(new Line(Component.translatable("sursis.hud.carried", carried), carried >= debt.amount() ? GREEN : CYAN));
            if (debt.reminders() > 0) {
                lines.add(new Line(Component.translatable("sursis.hud.reminders", debt.reminders()), RED));
            }
        }
        if (!ending.isFinal()) {
            lines.add(new Line(Component.translatable("sursis.hud.credit", debt.grade().label(), debt.credit()), debt.grade().color));
        }
        if (debt.pledgedHearts() > 0) {
            lines.add(new Line(Component.translatable("sursis.hud.hearts", debt.pledgedHearts()), 0xFFFF7799));
        }
        if (quest) {
            lines.add(new Line(questLine(player, guichet.questTarget().get()), 0xFFFFCC44));
        }
        if (nearbyBailiffs > 0) {
            lines.add(new Line(Component.translatable("sursis.hud.bailiffs", nearbyBailiffs), blink ? RED : 0xFFFFAA00));
        }

        Font font = mc.font;
        int width = 0;
        for (Line line : lines) width = Math.max(width, font.width(line.text()));
        width = Math.max(width, 70);

        boolean bar = debt.inDebt();
        int height = lines.size() * LINE + (bar ? BAR_HEIGHT + 3 : 0) + PADDING * 2 - 2;
        int left = MARGIN;
        int right = left + width + PADDING * 2;
        int top = MARGIN;

        // Fond semi-transparent avec un liseré violet à gauche.
        graphics.fill(left, top, right, top + height, 0x90100818);
        graphics.fill(left, top, left + 1, top + height, PURPLE);

        int y = top + PADDING;
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            graphics.text(font, line.text(), left + PADDING + 1, y, line.color(), true);
            y += LINE;
            // La barre se place juste après la ligne des éclats en poche (3e ligne).
            if (bar && i == barAfter) {
                drawBar(graphics, left + PADDING + 1, y - 1, right - PADDING, carried, debt.amount());
                y += BAR_HEIGHT + 3;
            }
        }
    }

    /** Distance et direction de la cachette de l'âme fugitive, par rapport au regard du joueur. */
    private static Component questLine(LocalPlayer player, GlobalPos target) {
        if (player.level().dimension() != target.dimension()) return Component.translatable("sursis.hud.quest_elsewhere");
        double dx = target.pos().getX() + 0.5 - player.getX();
        double dz = target.pos().getZ() + 0.5 - player.getZ();
        int distance = (int) Math.sqrt(dx * dx + dz * dz);
        // Angle de la cible dans le repère de Minecraft (0° = sud), moins l'orientation du joueur.
        double angle = Math.toDegrees(Math.atan2(-dx, dz)) - player.getYRot();
        int sector = Math.floorMod((int) Math.round(angle / 45.0), 8);
        return Component.translatable("sursis.hud.quest_distance", ARROWS[sector], distance);
    }

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private static void drawBar(GuiGraphicsExtractor graphics, int x0, int y, int x1, int carried, int due) {
        graphics.fill(x0, y, x1, y + BAR_HEIGHT, 0xFF2A2A33);
        float ratio = Math.min(1f, carried / (float) Math.max(1, due));
        int filled = x0 + Math.round((x1 - x0) * ratio);
        if (filled > x0) graphics.fill(x0, y, filled, y + BAR_HEIGHT, ratio >= 1f ? GREEN : CYAN);
    }

    private static int countShards(LocalPlayer player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.is(SursisRegistry.SOUL_SHARD.get())) count += stack.getCount();
        }
        return count;
    }

    private static void scanBailiffs(LocalPlayer player, long now) {
        if (now - lastScan < 10 && now >= lastScan) return;
        lastScan = now;
        nearbyBailiffs = player.level().getEntitiesOfClass(BailiffEntity.class, player.getBoundingBox().inflate(32.0)).size();
    }

    private DebtHud() {}
}
