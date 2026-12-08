package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PencilTest {

    private static final Pencil PENCIL = new Pencil(0x111111, 0x222222, 0x333333);
    private static final int WHITE = 0xFFFFFFFF;

    private static Pencil.Picture square(int size, int left, int top, int side) {
        int[] pixels = new int[size * size];
        for (int y = top; y < top + side; y++) {
            Arrays.fill(pixels, y * size + left, y * size + left + side, WHITE);
        }
        return new Pencil.Picture(pixels, size, size);
    }

    @Test
    void drawsAnOutlineAndLeavesTheRestAsPaper() {
        Pencil.Picture sketch = PENCIL.sketch(square(10, 1, 1, 8), false);
        assertEquals(0, sketch.at(0, 0));
        assertEquals(0xFF000000, sketch.at(1, 5) & 0xFF000000);
        assertEquals(0, sketch.at(5, 5));
    }

    @Test
    void theColouredCopyHasTheSameLines() {
        Pencil.Picture plain = PENCIL.sketch(square(10, 1, 1, 8), false);
        Pencil.Picture coloured = PENCIL.sketch(square(10, 1, 1, 8), true);
        assertEquals(plain.at(1, 5), coloured.at(1, 5));
        assertEquals(0xFFFFFF, coloured.at(5, 5) & 0xFFFFFF);
    }

    @Test
    void fillsTheBoxWithoutStretching() {
        Pencil.Picture fitted = square(100, 70, 10, 20).fitInto(20, 10);
        assertEquals(0, fitted.at(4, 5));
        assertEquals(WHITE, fitted.at(5, 0));
        assertEquals(WHITE, fitted.at(14, 9));
        assertEquals(0, fitted.at(15, 5));
    }

    @Test
    void darkColoursStayDarkUnderTheHatching() {
        int[] black = new int[100];
        Arrays.fill(black, 0xFF000000);
        black[55] = WHITE;
        Pencil.Picture coloured = PENCIL.sketch(new Pencil.Picture(black, 10, 10), true);
        assertEquals(0, coloured.at(4, 4) & 0xFFFFFF);
    }

    @Test
    void noticesWhenTheSubjectIsCutOff() {
        assertFalse(square(10, 1, 1, 8).touchesEdge());
        assertTrue(square(10, 1, 2, 8).touchesEdge());
    }

    @Test
    void anEmptyPictureStaysEmpty() {
        assertEquals(0, Arrays.stream(new Pencil.Picture(new int[16], 4, 4).fitInto(8, 8).pixels()).filter(pixel -> pixel != 0).count());
    }
}
