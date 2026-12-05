package fr.sursis.guichet;

import fr.sursis.Sursis;
import net.minecraft.core.Holder;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Les formulaires du Guichet, construits avec les dialogues vanilla. Les clics reviennent par CustomClickActionEvent. */
public final class Forms {
    public static final int TEXT_WIDTH = 280;

    public static PlainMessage text(Component component) {
        return new PlainMessage(component, TEXT_WIDTH);
    }

    public static ActionButton button(Component label, @Nullable Component tooltip, Identifier action) {
        return button(label, tooltip, action, null, 150);
    }

    public static ActionButton button(Component label, @Nullable Component tooltip, Identifier action, @Nullable Tag payload, int width) {
        return new ActionButton(new CommonButtonData(label, Optional.ofNullable(tooltip), width),
                Optional.of(new StaticAction(new ClickEvent.Custom(action, Optional.ofNullable(payload)))));
    }

    /** Un bouton qui ferme simplement le formulaire. */
    public static ActionButton close(Component label) {
        return new ActionButton(new CommonButtonData(label, Optional.empty(), 150), Optional.empty());
    }

    private static CommonDialogData common(Component title, List<DialogBody> body) {
        return new CommonDialogData(title, Optional.empty(), true, false, DialogAction.CLOSE, body, List.of());
    }

    public static void menu(ServerPlayer player, Component title, List<DialogBody> body, List<ActionButton> buttons, int columns) {
        show(player, new MultiActionDialog(common(title, body), buttons, Optional.empty(), columns));
    }

    public static void confirm(ServerPlayer player, Component title, List<DialogBody> body, ActionButton yes, ActionButton no) {
        show(player, new ConfirmationDialog(common(title, body), yes, no));
    }

    public static void notice(ServerPlayer player, Component title, List<DialogBody> body, ActionButton ok) {
        show(player, new NoticeDialog(common(title, body), ok));
    }

    /** Un formulaire qu'on ne peut pas fermer avec Échap : il faut cliquer sur le bouton. */
    public static void mandatory(ServerPlayer player, Component title, List<DialogBody> body, ActionButton button) {
        show(player, new NoticeDialog(new CommonDialogData(title, Optional.empty(), false, false, DialogAction.CLOSE, body, List.of()), button));
    }

    private static void show(ServerPlayer player, Dialog dialog) {
        player.openDialog(Holder.direct(dialog));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Sursis.MODID, path);
    }

    private Forms() {}
}
