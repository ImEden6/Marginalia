package com.mervyn.marginalia.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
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

    private static Draft withQuests() {
        return new Draft("""
                {"quests": {
                  "logs": {"title": "Logs", "objectives": {"a": {"n": 1}, "b": {"n": 2}, "c": {"n": 3}}},
                  "stone": {"title": "Stone", "requires": ["logs", "other:chapter#logs"], "objectives": {}},
                  "iron": {"title": "Iron", "requires": ["logs"], "objectives": {}}
                }, "spreads": [
                  {"id": "one", "left": [{"type": "quest", "quest": "logs"}, {"type": "quest", "quest": "stone"}], "right": [{"type": "image", "quest": "logs"}]}
                ]}""");
    }

    private static Set<String> quests(Draft draft) {
        return draft.names(Draft.QUESTS);
    }

    private static String at(Draft draft, String... path) {
        return String.valueOf(draft.get(List.of(path)));
    }

    @Test
    void throwingAwayAQuestTakesEverythingThatNamesIt() {
        Draft draft = withQuests();
        draft.remove(FIRST);
        assertEquals(Set.of("stone", "iron"), quests(draft));
        assertEquals("[\"other:chapter#logs\"]", at(draft, "quests", "stone", "requires"));
        assertEquals("null", at(draft, "quests", "iron", "requires"));
        assertFalse(draft.widget(new Draft.Place(0, true, 0)).has("quest"));
        draft.undo();
        assertTrue(draft.isSaved());
    }

    @Test
    void aQuestShownTwiceSurvivesLosingOne() {
        Draft draft = withQuests();
        draft.insert(FIRST, json("{\"type\": \"quest\", \"quest\": \"logs\"}"));
        draft.remove(FIRST);
        assertTrue(draft.isSaved());
    }

    @Test
    void tearingOutPagesTakesTheirQuests() {
        Draft draft = withQuests();
        draft.addSpread(1);
        draft.removeSpread(0);
        assertEquals(Set.of("iron"), quests(draft));
    }

    @Test
    void renamesAQuestEverywhere() {
        Draft draft = withQuests();
        draft.renameQuest("logs", "wood");
        assertEquals(List.of("wood", "stone", "iron"), List.copyOf(quests(draft)));
        assertEquals("[\"wood\",\"other:chapter#logs\"]", at(draft, "quests", "stone", "requires"));
        assertEquals("wood", draft.widget(FIRST).get("quest").getAsString());
        assertEquals("wood", draft.widget(new Draft.Place(0, true, 0)).get("quest").getAsString());
        assertEquals(List.of("quests", "wood"), draft.settings(FIRST));
    }

    @Test
    void showingAnotherQuestOnlyDropsOneThatWasNeverSaved() {
        Draft draft = withQuests();
        draft.showQuest(FIRST, "iron");
        assertEquals(Set.of("logs", "stone", "iron"), quests(draft));
        assertEquals(List.of("logs"), draft.questsWithoutPage());
        String name = draft.freeName(Draft.QUESTS, "quest");
        draft.insertQuest(FIRST, json("{\"type\": \"quest\", \"quest\": \"" + name + "\"}"), json("{\"title\": \"New\"}"));
        assertTrue(quests(draft).contains(name));
        draft.showQuest(FIRST, "logs");
        assertEquals(Set.of("logs", "stone", "iron"), quests(draft));
    }

    @Test
    void addsRaisesAndRemovesEntries() {
        Draft draft = withQuests();
        List<String> logs = List.of("quests", "logs");
        List<String> objectives = Draft.join(logs, "objectives");
        draft.raise(objectives, "c");
        assertEquals(List.of("a", "c", "b"), List.copyOf(draft.names(objectives)));
        draft.raise(objectives, "a");
        assertEquals(List.of("a", "c", "b"), List.copyOf(draft.names(objectives)));
        draft.remove(objectives, "c");
        assertEquals(List.of("a", "b"), List.copyOf(draft.names(objectives)));
        draft.add(logs, "rewards", "gift", json("{\"n\": 4}"));
        assertEquals("{\"n\":4}", at(draft, "quests", "logs", "rewards", "gift"));
    }

    @Test
    void freshNamesDoNotRepeat() {
        Draft draft = withQuests();
        Set<String> names = Stream.generate(() -> draft.freeName(Draft.QUESTS, "quest")).limit(20).collect(Collectors.toSet());
        assertTrue(names.size() > 15);
        assertTrue(names.stream().allMatch(name -> name.matches("quest_[a-z0-9]{4}")));
    }

    @Test
    void aCutQuestKeepsItsPlaceInOtherQuests() {
        Draft draft = withQuests();
        JsonObject block = draft.widget(FIRST);
        draft.cut(FIRST);
        assertEquals(List.of("logs", "iron"), draft.questsWithoutPage());
        draft.insert(new Draft.Place(0, true, 0), block);
        assertEquals("[\"logs\"]", at(draft, "quests", "iron", "requires"));
        draft.dropQuest("logs");
        assertTrue(quests(draft).contains("logs"));
    }

    @Test
    void aQuestCutToAnotherChapterLeavesNothingBehind() {
        Draft draft = withQuests();
        draft.cut(FIRST);
        draft.dropQuest("logs");
        assertFalse(quests(draft).contains("logs"));
        assertEquals("null", at(draft, "quests", "iron", "requires"));
    }

    @Test
    void settingsInsideOthersComeAndGo() {
        Draft draft = withQuests();
        List<String> logs = List.of("quests", "logs");
        List<String> height = List.of("location", "position", "y", "min");
        draft.set(logs, height, new JsonPrimitive(160));
        assertEquals("{\"position\":{\"y\":{\"min\":160}}}", at(draft, "quests", "logs", "location"));
        draft.set(logs, height, null);
        assertEquals("null", at(draft, "quests", "logs", "location"));
    }

    @Test
    void chaptersOfABookMoveAndComeAndGo() {
        Draft book = new Draft("{\"title\": \"Book\", \"chapters\": [\"a:one\", \"a:two\"]}");
        book.append(Settings.CHAPTERS, "a:three");
        book.raise(Settings.CHAPTERS, "a:three");
        assertEquals("[\"a:one\",\"a:three\",\"a:two\"]", at(book, "chapters"));
        book.raise(Settings.CHAPTERS, "a:one");
        book.remove(Settings.CHAPTERS, "a:one");
        assertEquals(List.of("a:three", "a:two"), List.copyOf(book.names(Settings.CHAPTERS)));
        assertTrue(book.freeName(Settings.CHAPTERS, "chapter").startsWith("chapter_"));
        book.replaceEverywhere(Settings.CHAPTERS, "a:three", "a:north");
        book.undo();
        assertEquals("[\"a:one\",\"a:north\",\"a:two\"]", at(book, "chapters"));
        book.undo();
        book.undo();
        assertTrue(book.isSaved());
    }

    @Test
    void aNewFileIsUnsavedUntilItHasASource() {
        Draft draft = new Draft(json("{\"title\": \"New\"}"));
        assertTrue(draft.isNew());
        assertFalse(draft.isSaved());
        draft.rebase("{\"title\": \"New\"}");
        assertFalse(draft.isNew());
        assertTrue(draft.isSaved());
    }

    @Test
    void ticksOnlyWriteWhatIsNotUsual() {
        for (Field field : Settings.BOOK.stream().filter(field -> field.input() == Field.Input.TICK).toList()) {
            assertTrue(field.isTicked(field.on()), field.label());
            assertFalse(field.isTicked(field.off()), field.label());
            assertTrue(field.on() == null || field.off() == null, field.label());
        }
    }

    @Test
    void everyFreshEntryNamesItsOwnFields() {
        for (Entry entry : Entry.values()) {
            JsonObject fresh = entry.fresh("words");
            assertEquals(entry, Entry.of(entry.list(), fresh));
            Set<String> known = entry.fields().stream().map(field -> field.path().getFirst()).collect(Collectors.toSet());
            fresh.remove("type");
            assertTrue(known.containsAll(fresh.keySet()), entry.id());
            assertTrue(entry.fields().stream().filter(Field::needed).allMatch(field -> fresh.has(field.name())), entry.id());
        }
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
