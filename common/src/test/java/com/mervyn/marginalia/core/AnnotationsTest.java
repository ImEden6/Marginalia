package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AnnotationsTest {

    private static final PageRef FOREST = new PageRef("a:one", "forest");
    private static final PageRef NIGHT = new PageRef("a:one", "night");

    private final Annotations mine = Annotations.EMPTY.apply(new Edit.Stick(1, "pink", FOREST, true, new Spot(20, 30)), "me", "Me");

    @Test
    void ownNotesCanBeWrittenMovedAndPeeled() {
        Annotations written = mine.apply(new Edit.Write(1, "blue", "ask Sam"), "me", "Me");
        assertEquals("ask Sam", written.note(1).text());
        assertEquals("blue", written.note(1).colour());
        Annotations moved = written.apply(new Edit.Move(1, NIGHT, false, new Spot(5, 60)), "me", "Me");
        assertEquals(NIGHT, moved.note(1).page());
        assertEquals("ask Sam", moved.note(1).text());
        assertEquals(Annotations.EMPTY, moved.apply(new Edit.Peel(1), "me", "Me"));
    }

    @Test
    void otherPeoplesNotesOnlySlideAroundTheirPage() {
        assertEquals(mine, mine.apply(new Edit.Write(1, "blue", "ha"), "you", "You"));
        assertEquals(mine, mine.apply(new Edit.Peel(1), "you", "You"));
        assertEquals(mine, mine.apply(new Edit.Move(1, NIGHT, true, new Spot(20, 30)), "you", "You"));
        assertEquals(mine, mine.apply(new Edit.Move(1, FOREST, false, new Spot(20, 30)), "you", "You"));
        assertEquals(new Spot(50, 70), mine.apply(new Edit.Move(1, FOREST, true, new Spot(50, 70)), "you", "You").note(1).spot());
    }

    @Test
    void notesHangOverTheOuterEdgeOnly() {
        Spot right = mine.apply(new Edit.Move(1, FOREST, true, new Spot(500, 500)), "me", "Me").note(1).spot();
        assertEquals(Spot.OVERHANG, right.overhang(true, Note.WIDTH));
        Spot left = mine.apply(new Edit.Move(1, FOREST, false, new Spot(-500, -500)), "me", "Me").note(1).spot();
        assertEquals(new Spot(-Spot.OVERHANG, 4), left);
        assertEquals(new Spot(0, 4), new Spot(-500, 0).on(true, Note.WIDTH, Note.HEIGHT));
    }

    @Test
    void badEditsChangeNothing() {
        assertEquals(mine, mine.apply(new Edit.Stick(1, "pink", FOREST, true, new Spot(0, 0)), "me", "Me"));
        assertEquals(mine, mine.apply(new Edit.Stick(2, "tartan", FOREST, true, new Spot(0, 0)), "me", "Me"));
        assertEquals(mine, mine.apply(new Edit.Write(1, "pink", "x".repeat(Note.LONGEST + 1)), "me", "Me"));
        assertEquals(mine, mine.apply(new Edit.Mark("tartan", FOREST), "me", "Me"));
        Annotations full = mine;
        for (int i = 2; i < 100; i++) {
            full = full.apply(new Edit.Stick(i, "pink", FOREST, true, new Spot(0, 0)), "me", "Me");
        }
        assertEquals(Annotations.MOST_NOTES, full.notes().size());
    }

    @Test
    void ribbonsMarkAndLetGo() {
        Annotations marked = mine.apply(new Edit.Mark("red", FOREST), "me", "Me").apply(new Edit.Mark("red", NIGHT), "you", "You");
        assertEquals(Map.of("red", NIGHT), marked.ribbons());
        assertNull(marked.apply(new Edit.Unmark("red"), "me", "Me").ribbons().get("red"));
    }
}
