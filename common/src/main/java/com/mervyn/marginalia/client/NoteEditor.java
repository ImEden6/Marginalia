package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Edit;
import com.mervyn.marginalia.core.Note;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

public class NoteEditor {

    private static final Identifier VEIL = Constants.id("book/veil");
    private static final Identifier SHADOW = Constants.id("book/note_shadow");
    private static final Identifier MARKER = Constants.id("book/marker");
    private static final Identifier CARET = Constants.id("book/caret");
    private static final int WIDTH = 124;
    private static final int HEIGHT = 92;
    private static final int SIDE = 7;
    private static final int TOP = 11;
    private static final int LINE = TextBlock.LINE_HEIGHT;
    private static final int CHIP_WIDTH = 20;
    private static final int CHIP_HEIGHT = 16;
    private static final int CHIP_GAP = 25;
    private static final int CHIPS_Y = HEIGHT + 5;
    private static final float LIFT = 110;
    private static final int BLINK = 500;

    private final Font font;
    private final HeldJournal journal;
    private Note note;
    private NoteField field;
    private String colour;
    private int fromX;
    private int fromY;
    private long openedAt;

    public NoteEditor(Font font, HeldJournal journal) {
        this.font = font;
        this.journal = journal;
    }

    public boolean isOpen() {
        return note != null;
    }

    public boolean isLifted(Note other) {
        return note != null && other != null && note.id() == other.id();
    }

    public void open(Note note, int fromX, int fromY) {
        this.note = note;
        this.fromX = fromX;
        this.fromY = fromY;
        colour = note.colour();
        field = new NoteField(font, WIDTH - 2 * SIDE, note.text());
        openedAt = Util.getMillis();
        BookSounds.notePeels();
    }

    public void close() {
        if (note == null) {
            return;
        }
        if (journal.wrote(note) && !(note.text().equals(field.value()) && note.colour().equals(colour))) {
            journal.edit(new Edit.Write(note.id(), colour, field.value()));
            BookSounds.pencil();
        } else {
            BookSounds.noteSticks();
        }
        note = null;
    }

    private int x(int width) {
        return (width - WIDTH) / 2;
    }

    private int y(int height) {
        return (height - HEIGHT) / 2 - 8;
    }

    public void draw(PageCanvas canvas, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        float risen = ClientConfig.reducedMotion() ? 1 : Math.min(1, (Util.getMillis() - openedAt) / LIFT);
        float eased = 1 - (1 - risen) * (1 - risen);
        canvas.sprite(VEIL, 0, 0, screenWidth, screenHeight, eased);
        int x = Math.round(Mth.lerp(eased, fromX, x(screenWidth)));
        int y = Math.round(Mth.lerp(eased, fromY, y(screenHeight)));
        int width = Math.round(Mth.lerp(eased, Note.WIDTH, WIDTH));
        int height = Math.round(Mth.lerp(eased, Note.HEIGHT, HEIGHT));
        canvas.sprite(SHADOW, x + 2, y + 4, width, height);
        canvas.sprite(Paper.sprite(colour), x, y, width, height);
        if (risen < 1) {
            return;
        }
        boolean mine = journal.wrote(note);
        canvas.push();
        canvas.move(x + SIDE, y + TOP);
        drawText(canvas, mine);
        canvas.pop();
        if (!mine) {
            canvas.text(Component.translatable("marginalia.note.writer", note.name()).getVisualOrderText(), x + SIDE, y + HEIGHT - 14, Ink.ink().faded());
            return;
        }
        for (int i = 0; i < Note.COLOURS.size(); i++) {
            String choice = Note.COLOURS.get(i);
            boolean over = chipAt(mouseX - x, mouseY - y) == i;
            canvas.sprite(Paper.chip(choice), chipX(i) + x, y + CHIPS_Y - (choice.equals(colour) ? 3 : over ? 1 : 0), CHIP_WIDTH, CHIP_HEIGHT);
            if (over) {
                canvas.handCursor();
            }
        }
        if (isOver(mouseX - x, mouseY - y)) {
            canvas.textCursor();
        }
    }

    private void drawText(PageCanvas canvas, boolean mine) {
        String text = field.value();
        for (int i = 0; i < field.getLineCount(); i++) {
            int from = field.from(i);
            int to = field.to(i);
            int start = Math.clamp(field.selectedFrom(), from, to);
            int end = Math.clamp(field.selectedTo(), from, to);
            if (mine && end > start) {
                canvas.sprite(MARKER, font.width(text.substring(from, start)), i * LINE - 1, font.width(text.substring(start, end)), LINE);
            }
            canvas.text(Component.literal(text.substring(from, to)).getVisualOrderText(), 0, i * LINE, Ink.ink().text());
        }
        int line = field.getLineAtCursor();
        if (mine && line >= 0 && (Util.getMillis() - openedAt) / BLINK % 2 == 0) {
            canvas.sprite(CARET, font.width(text.substring(field.from(line), field.cursor())), line * LINE - 1, 1, LINE);
        }
    }

    private static int chipX(int index) {
        return (WIDTH - (Note.COLOURS.size() - 1) * CHIP_GAP - CHIP_WIDTH) / 2 + index * CHIP_GAP;
    }

    private static int chipAt(double x, double y) {
        for (int i = 0; i < Note.COLOURS.size(); i++) {
            if (x >= chipX(i) && x < chipX(i) + CHIP_WIDTH && y >= CHIPS_Y - 3 && y < CHIPS_Y + CHIP_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isOver(double x, double y) {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
    }

    public void click(double mouseX, double mouseY, int screenWidth, int screenHeight, boolean shift) {
        double x = mouseX - x(screenWidth);
        double y = mouseY - y(screenHeight);
        int chip = journal.wrote(note) ? chipAt(x, y) : -1;
        if (chip >= 0) {
            colour = Note.COLOURS.get(chip);
            BookSounds.noteSticks();
        } else if (isOver(x, y)) {
            seek(x, y, shift);
        } else {
            close();
        }
    }

    public void drag(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        double x = mouseX - x(screenWidth);
        double y = mouseY - y(screenHeight);
        if (isOver(x, y)) {
            seek(x, y, true);
        }
    }

    private void seek(double x, double y, boolean selecting) {
        field.setSelecting(selecting);
        field.seekCursorToPoint(x - SIDE, (y - TOP) * font.lineHeight / LINE);
        field.setSelecting(false);
    }

    public void key(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) {
            close();
        } else if (journal.wrote(note)) {
            field.keyPressed(event);
        }
    }

    public void type(CharacterEvent event) {
        if (journal.wrote(note) && event.isAllowedChatCharacter()) {
            field.insertText(event.codepointAsString());
        }
    }
}
