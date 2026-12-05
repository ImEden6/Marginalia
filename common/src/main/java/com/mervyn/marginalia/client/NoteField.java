package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Note;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.MultilineTextField;

public class NoteField extends MultilineTextField {

    public static final int LINES = 7;

    public NoteField(Font font, int width, String text) {
        super(font, width);
        setCharacterLimit(Note.LONGEST);
        setLineLimit(LINES);
        setValue(text, true);
    }

    public int from(int line) {
        return getLineView(line).beginIndex();
    }

    public int to(int line) {
        return getLineView(line).endIndex();
    }

    public int selectedFrom() {
        return getSelected().beginIndex();
    }

    public int selectedTo() {
        return getSelected().endIndex();
    }
}
