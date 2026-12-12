package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Note;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public class NoteField extends MultilineTextField {

    private static final Identifier MARKER = Constants.id("book/marker");
    private static final Identifier CARET = Constants.id("book/caret");
    private static final int LINES = 7;
    private static final int BLINK = 500;

    private final Font font;
    private final long openedAt = Util.getMillis();

    public NoteField(Font font, int width, String text) {
        super(font, width);
        this.font = font;
        setValue(text, true);
    }

    public static NoteField sticky(Font font, int width, String text) {
        NoteField field = new NoteField(font, width, "");
        field.setCharacterLimit(Note.LONGEST);
        field.setLineLimit(LINES);
        field.setValue(text, true);
        return field;
    }

    public void draw(PageCanvas canvas, boolean writable) {
        String text = value();
        for (int i = 0; i < getLineCount(); i++) {
            int from = from(i);
            int to = to(i);
            int start = Math.clamp(getSelected().beginIndex(), from, to);
            int end = Math.clamp(getSelected().endIndex(), from, to);
            if (writable && end > start) {
                canvas.sprite(MARKER, font.width(text.substring(from, start)), i * TextBlock.LINE_HEIGHT - 1, font.width(text.substring(start, end)), TextBlock.LINE_HEIGHT);
            }
            canvas.text(Component.literal(text.substring(from, to)).getVisualOrderText(), 0, i * TextBlock.LINE_HEIGHT, Ink.ink().text());
        }
        int line = getLineAtCursor();
        if (writable && line >= 0 && (Util.getMillis() - openedAt) / BLINK % 2 == 0) {
            canvas.sprite(CARET, font.width(text.substring(from(line), cursor())), line * TextBlock.LINE_HEIGHT - 1, 1, TextBlock.LINE_HEIGHT);
        }
    }

    public void seek(double x, double y, boolean selecting) {
        setSelecting(selecting);
        seekCursorToPoint(x, y * font.lineHeight / TextBlock.LINE_HEIGHT);
        setSelecting(false);
    }

    public void selectAll() {
        seekCursor(Whence.ABSOLUTE, 0);
        setSelecting(true);
        seekCursor(Whence.END, 0);
        setSelecting(false);
    }

    private int from(int line) {
        return getLineView(line).beginIndex();
    }

    private int to(int line) {
        return getLineView(line).endIndex();
    }
}
