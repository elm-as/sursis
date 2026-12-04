package fr.sursis.fate;

import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/** Les trois façons d'en finir avec la Mort, plus l'état de départ. */
public enum Ending {
    /** Le contrat court toujours. */
    NONE(ChatFormatting.GRAY, 0xFFAAAAAA),
    /** Rachat : la Quittance finale est payée, les morts redeviennent ordinaires. */
    REDEEMED(ChatFormatting.GREEN, 0xFF7CF29A),
    /** Usurpation : la Mort a été vaincue, le joueur a pris sa place. */
    REAPER(ChatFormatting.DARK_PURPLE, 0xFFC77DFF),
    /** Servitude : contrat perpétuel signé, le joueur travaille pour le Guichet. */
    SERVANT(ChatFormatting.GOLD, 0xFFFFB347);

    public static final Codec<Ending> CODEC = Codec.STRING.xmap(Ending::byName, Ending::serializedName);

    public final ChatFormatting format;
    public final int color;

    Ending(ChatFormatting format, int color) {
        this.format = format;
        this.color = color;
    }

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Ending byName(String name) {
        for (Ending ending : values()) {
            if (ending.serializedName().equals(name)) return ending;
        }
        return NONE;
    }

    /** Le titre affiché dans le registre, la liste des joueurs et le HUD (« Affranchi », « Faucheur »…). */
    public MutableComponent title() {
        return Component.translatable("sursis.ending." + serializedName());
    }

    public boolean isFinal() {
        return this != NONE;
    }

    /** Le joueur ne contracte plus de prêt à sa mort. */
    public boolean noMoreLoans() {
        return this != NONE;
    }
}
