package com.mervyn.marginalia.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DraftTest {

    private static final Draft.Place FIRST = new Draft.Place(0, false, 0);

    private final Draft draft = new Draft("""
            {"spreads": [
              {"id": "one", "left": [{"type": "a", "extra": 7}, {"type": "b"}, {"type": "c"}]},
              {"id": "page_2", "right": [{"type": "d"}]}
            ]}""");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private String page(int spread, boolean right) {
        StringBuilder types = new StringBuilder();
        for (int i = 0; i < draft.count(spread, right); i++) {
            types.append(draft.widget(new Draft.Place(spread, right, i)).get("type").getAsString());
        }
        return types.toString();
    }

    @Test
    void movesPiecesWithinAPage() {
        assertEquals(new Draft.Place(0, false, 2), draft.move(FIRST, new Draft.Place(0, false, 3)));
        assertEquals("bca", page(0, false));
        assertEquals(FIRST, draft.move(new Draft.Place(0, false, 2), FIRST));
        assertEquals("abc", page(0, false));
    }

    @Test
    void movesPiecesToAPageThatHadNothing() {
        draft.move(FIRST, new Draft.Place(0, true, 9));
        assertEquals("bc", page(0, false));
        assertEquals("a", page(0, true));
        draft.undo();
        assertEquals("abc", page(0, false));
        assertEquals("", page(0, true));
        assertTrue(draft.isSaved());
    }

    @Test
    void keepsSettingsItDoesNotKnow() {
        draft.set(FIRST, "text", new JsonPrimitive("hello"));
        assertEquals(json("{\"type\": \"a\", \"extra\": 7, \"text\": \"hello\"}"), draft.widget(FIRST));
        draft.set(FIRST, "text", null);
        assertFalse(draft.widget(FIRST).has("text"));
    }

    @Test
    void typingIsOneStepUntilItEnds() {
        draft.set(FIRST, "text", new JsonPrimitive("h"));
        draft.set(FIRST, "text", new JsonPrimitive("hi"));
        draft.endStep();
        draft.set(FIRST, "text", new JsonPrimitive("his"));
        draft.undo();
        assertEquals("hi", draft.widget(FIRST).get("text").getAsString());
        draft.undo();
        assertFalse(draft.widget(FIRST).has("text"));
        assertFalse(draft.canUndo());
        draft.redo();
        draft.redo();
        assertEquals("his", draft.widget(FIRST).get("text").getAsString());
    }

    @Test
    void newPagesGetANameNobodyHas() {
        draft.addSpread(1);
        assertEquals("page_3", draft.spreadId(1));
        draft.addSpread(0);
        assertEquals("page_4", draft.spreadId(0));
        draft.removeSpread(0);
        assertEquals("one", draft.spreadId(0));
    }

    @Test
    void writesTheSampleBookBackUnchanged() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("../sample/data/fieldnotes/marginalia/chapter"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                JsonObject read = json(Files.readString(file));
                String written = JsonText.write(read);
                assertEquals(read, json(written));
                assertEquals(Files.readString(file).replace("\r", "").lines().count(), written.lines().count(), file + "\n" + written);
            }
        }
    }
}
