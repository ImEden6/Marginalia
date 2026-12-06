package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.core.Widget;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.Consumer;

public class Paper {

    private static final Identifier SHADOW = Constants.id("book/note_shadow");
    private static final Identifier PIN = Constants.id("book/note_pin");
    private static final int TOP = 9;
    private static final int BOTTOM = 7;
    private static final int LINES = 3;
    private static final float LEAN = 0.035F;

    private final Note note;
    private final Widget.Note printed;
    private final String key;
    private final PageRef page;
    private final boolean right;
    private final Spot spot;
    private final int width;
    private final int height;
    private final String colour;
    private final Component words;
    private final TextBlock text;
    private final List<FormattedCharSequence> lines;

    public Paper(Font font, Note note) {
        this.note = note;
        printed = null;
        key = String.valueOf(note.id());
        page = note.page();
        right = note.right();
        width = Note.WIDTH;
        height = Note.HEIGHT;
        spot = note.spot();
        colour = note.colour();
        words = Component.literal(note.text());
        text = null;
        lines = font.split(words, width - 2 * Note.SIDE);
    }

    public Paper(Font font, Widget.Note printed, String key, PageRef page, boolean right, Spot moved, Consumer<String> follow) {
        note = null;
        this.printed = printed;
        this.key = key;
        this.page = page;
        this.right = right;
        width = Math.max(printed.width(), printed.picture().map(picture -> picture.width() + 2 * Note.SIDE).orElse(0));
        words = printed.text().map(TextBlock::styled).orElse(Component.empty());
        text = printed.text().isEmpty() ? null : new TextBlock(font, words, width - 2 * Note.SIDE, Ink.ink().text(), false, follow);
        height = TOP + pictureHeight() + (text == null ? 0 : text.height()) + BOTTOM;
        spot = (moved == null ? printed.at() : moved).on(right, width, height);
        colour = printed.colour();
        lines = List.of();
    }

    private int pictureHeight() {
        return printed.picture().map(picture -> picture.height() + (text == null ? 0 : 3)).orElse(0);
    }

    public Note note() {
        return note;
    }

    public String key() {
        return key;
    }

    public PageRef page() {
        return page;
    }

    public boolean right() {
        return right;
    }

    public Spot spot() {
        return spot;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public String colour() {
        return colour;
    }

    public Component words() {
        return words;
    }

    public boolean contains(int x, int y) {
        return x >= spot.x() && x < spot.x() + width && y >= spot.y() && y < spot.y() + height;
    }

    public static Identifier sprite(String colour) {
        return Constants.id("book/note_" + colour);
    }

    public static Identifier chip(String colour) {
        return Constants.id("book/note_chip_" + colour);
    }

    public void draw(PageCanvas canvas, int x, int y, int mouseX, int mouseY, int lift) {
        canvas.push();
        canvas.move(x, y);
        canvas.lean((Math.floorMod(key.hashCode(), 3) - 1) * LEAN, width);
        canvas.sprite(SHADOW, 1 + lift, 2 + lift, width, height);
        canvas.sprite(sprite(colour), 0, 0, width, height);
        if (note != null) {
            for (int i = 0; i < Math.min(LINES, lines.size()); i++) {
                canvas.text(lines.get(i), Note.SIDE, TOP - 1 + i * TextBlock.LINE_HEIGHT, Ink.ink().text());
            }
            if (lines.size() > LINES) {
                canvas.text(CommonComponents.ELLIPSIS.getVisualOrderText(), width - 17, height - 12, Ink.ink().faded());
            }
        } else {
            printed.picture().ifPresent(picture -> canvas.picture(Identifier.parse(picture.texture()), (width - picture.width()) / 2, TOP, picture.width(), picture.height()));
            if (text != null) {
                canvas.push();
                canvas.move(Note.SIDE, TOP + pictureHeight());
                text.draw(canvas, mouseX - x - Note.SIDE, mouseY - y - TOP - pictureHeight());
                canvas.pop();
            }
            canvas.sprite(PIN, width / 2 - 2, 1, 5, 5);
        }
        canvas.pop();
    }

    public boolean follow(int mouseX, int mouseY) {
        return text != null && text.click(mouseX - spot.x() - Note.SIDE, mouseY - spot.y() - TOP - pictureHeight());
    }
}
