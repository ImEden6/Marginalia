package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class BookToast implements Toast {

    private static final Identifier BACKGROUND = Constants.id("book/toast");
    private static final int TEXT_X = 30;
    private static final int TEXT_WIDTH = 120;
    private static final int BEFORE_TICK = 100;
    private static final int SHOWN = 3500;

    private Component title;
    private int finished = 1;
    private boolean changed;
    private boolean ticked;
    private long since;
    private Visibility wanted = Visibility.SHOW;

    private BookToast(Component title) {
        this.title = title;
    }

    public static void finished(Component quest) {
        ToastManager toasts = Minecraft.getInstance().getToastManager();
        BookToast showing = toasts.getToast(BookToast.class, NO_TOKEN);
        if (showing == null) {
            toasts.addToast(new BookToast(quest));
        } else {
            showing.finished++;
            showing.title = Component.translatable("marginalia.toast.several", showing.finished);
            showing.changed = true;
        }
    }

    @Override
    public Visibility getWantedVisibility() {
        return wanted;
    }

    @Override
    public void update(ToastManager toasts, long visibleFor) {
        if (changed) {
            changed = false;
            since = visibleFor;
        }
        if (!ticked && visibleFor > BEFORE_TICK) {
            ticked = true;
            BookSounds.pencil();
        }
        wanted = visibleFor - since < SHOWN * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.SHOW : Visibility.HIDE;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long visibleFor) {
        PageCanvas canvas = new PageCanvas(graphics, font, 0, 0);
        canvas.sprite(BACKGROUND, 0, 0, width(), height());
        Marks.box(canvas, 12, 11);
        Marks.tick(canvas, 12, 11, ClientConfig.reducedMotion() ? 1 : Moments.pencilStroke(Math.max(0, visibleFor - BEFORE_TICK)));
        canvas.text(TextBlock.shortened(font, title, TEXT_WIDTH), TEXT_X, 7, Ink.ink().text());
        canvas.text(Component.translatable("marginalia.toast.finished").getVisualOrderText(), TEXT_X, 18, Ink.ink().done());
    }
}
