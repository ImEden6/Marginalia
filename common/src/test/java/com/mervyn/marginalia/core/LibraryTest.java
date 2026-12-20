package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LibraryTest {

    private static final Reward REWARD = new Reward() {
    };
    private static final Quest LOGS = new Quest(Line.EMPTY, List.of(), Map.of("logs", () -> 8), Map.of("axe", REWARD));

    private static Spread spread(String id, Widget... widgets) {
        return new Spread(id, List.of(widgets), List.of());
    }

    private static Library library(Spread... spreads) {
        return new Library(
                Map.of("a:book", new Book(Line.EMPTY, List.of("a:one"), false, false, false, true, false, "", Patch.NONE)),
                Map.of("a:one", new Chapter(Line.EMPTY, "", "", Map.of("logs", LOGS), List.of(spreads))));
    }

    @Test
    void contentsStartWithTheIndex() {
        Library library = library(spread("x"), spread("y"));
        Contents contents = Contents.of(library, library.books().get("a:book"), 2, quest -> QuestProgress.EMPTY);
        assertEquals(4, contents.size());
        assertEquals(0, contents.find(PageRef.INDEX));
        assertEquals(3, contents.find(PageRef.parse("#y", "a:one")));
        assertEquals(2, contents.find(PageRef.parse("a:one", "")));
        assertEquals(-1, contents.find(PageRef.parse("#gone", "a:one")));
    }

    @Test
    void reportsWhatIsBroken() {
        assertEquals(List.of(), library(spread("x", new Widget.QuestEntry("logs"), new Widget.Text(new Line("[go](#x) [home](index)", false)))).problems());
        List<String> problems = library(
                spread("x", new Widget.QuestEntry("stone")),
                spread("x", new Widget.Text(new Line("[go](#nowhere)", false)))).problems();
        assertEquals(3, problems.size());
        assertEquals(1, new Library(Map.of("b", new Book(Line.EMPTY, List.of("missing"), false, false, false, true, false, "", Patch.NONE)), Map.of()).problems().size());
    }

    @Test
    void countsHowMuchOfABookIsDone() {
        Library library = new Library(Map.of(), Map.of("a:one", new Chapter(Line.EMPTY, "", "", Map.of("logs", LOGS, "stone", LOGS, "iron", LOGS), List.of())));
        Book book = new Book(Line.EMPTY, List.of("a:one", "a:gone"), false, false, false, true, false, "", Patch.NONE);
        QuestProgress finished = QuestProgress.EMPTY.finish(LOGS, Set.of(), 0);
        assertEquals(0, library.percentDone(book, quest -> QuestProgress.EMPTY));
        assertEquals(33, library.percentDone(book, quest -> quest.equals("a:one#logs") ? finished : QuestProgress.EMPTY));
        assertEquals(100, library.percentDone(book, quest -> finished));
        assertEquals(0, library.percentDone(new Book(Line.EMPTY, List.of(), false, false, false, true, false, "", Patch.NONE), quest -> finished));
    }

    private static Widget.Image image(int width) {
        return new Widget.Image("a:oak.png", Optional.empty(), Optional.empty(), true, width, 64, Optional.empty(), Optional.empty());
    }

    @Test
    void reportsImagesWiderThanThePage() {
        assertEquals(List.of(), library(spread("x", image(116))).problems());
        assertEquals(List.of("chapter a:one, spread x: image a:oak.png is 117 wide, but a page only has room for 116"),
                library(spread("x", image(117))).problems());
    }

    @Test
    void reportsPicturesThatFollowAMissingQuest() {
        assertEquals(List.of(), library(spread("x", goat("logs"))).problems());
        assertEquals(List.of("chapter a:one, spread x: a picture follows the quest lgos, which does not exist"), library(spread("x", goat("lgos"))).problems());
    }

    private static Widget.Sketch goat(String quest) {
        return new Widget.Sketch(Widget.Subject.ENTITY, "a:goat", 0, Optional.of(quest), true, 64, 64, Optional.empty(), Optional.empty());
    }

    @Test
    void findsQuestsById() {
        assertEquals(LOGS, library().quest("a:one#logs"));
        assertNull(library().quest("a:one#stone"));
        assertNull(library().quest("a:two#logs"));
        assertNull(library().quest("nonsense"));
    }

    @Test
    void progressCompletesOnceAndClaimsOnce() {
        QuestProgress seven = QuestProgress.EMPTY.count(Map.of("logs", 7));
        assertFalse(seven.complete());
        assertFalse(seven.canClaim(LOGS));
        QuestProgress eight = seven.finish(LOGS, Set.of(), 0);
        assertTrue(eight.canClaim(LOGS));
        assertTrue(eight.count(Map.of()).complete());
        QuestProgress claimed = eight.claim(LOGS, Map.of());
        assertFalse(claimed.canClaim(LOGS));
        assertEquals(Set.of("axe"), claimed.claimed());
    }

    private static Quest needs(String... quests) {
        return new Quest(Line.EMPTY, List.of(quests), Map.of("logs", () -> 8), Map.of());
    }

    @Test
    void questsUnlockWhenTheirRequirementsAreDone() {
        Library library = new Library(Map.of(), Map.of(
                "a:one", new Chapter(Line.EMPTY, "", "", Map.of("logs", LOGS, "planks", needs("logs")), List.of()),
                "a:two", new Chapter(Line.EMPTY, "", "", Map.of("house", needs("a:one#planks", "a:one#logs")), List.of())));
        QuestProgress done = QuestProgress.EMPTY.finish(LOGS, Set.of(), 0);
        assertTrue(done.complete());
        assertTrue(library.unlocked("a:one#logs", id -> QuestProgress.EMPTY));
        assertFalse(library.unlocked("a:one#planks", id -> QuestProgress.EMPTY));
        assertTrue(library.unlocked("a:one#planks", id -> id.equals("a:one#logs") ? done : QuestProgress.EMPTY));
        assertFalse(library.unlocked("a:two#house", id -> id.equals("a:one#logs") ? done : QuestProgress.EMPTY));
        assertEquals(List.of(), library.problems());
    }

    @Test
    void reportsQuestsWithNothingToDo() {
        Quest idle = new Quest(Line.EMPTY, List.of(), Map.of(), Map.of());
        assertEquals(1, new Library(Map.of(), Map.of("a:one", new Chapter(Line.EMPTY, "", "", Map.of("idle", idle), List.of()))).problems().size());
    }

    @Test
    void reportsQuestsThatCanNeverUnlock() {
        Library library = new Library(Map.of(), Map.of("a:one", new Chapter(Line.EMPTY, "", "", Map.of(
                "chicken", needs("egg"), "egg", needs("chicken"), "omelette", needs("egg"), "lost", needs("gone")), List.of())));
        List<String> problems = library.problems();
        assertEquals(3, problems.size());
        assertEquals(2, problems.stream().filter(problem -> problem.contains("requires itself")).count());
    }

    @Test
    void startsAreKept() {
        QuestProgress progress = QuestProgress.EMPTY.start("logs", 40).count(Map.of("logs", 3));
        assertEquals(40, progress.starts().get("logs"));
        assertEquals(40, progress.claim(LOGS, Map.of()).starts().get("logs"));
    }

    @Test
    void curlStartsAndEndsFlat() {
        Curl start = Curl.of(0, true, 144, 24);
        Curl end = Curl.of(1, true, 144, 24);
        assertEquals(144, start.x()[24], 0.01F);
        assertEquals(-144, end.x()[24], 0.01F);
        assertEquals(-144, Curl.of(0, false, 144, 24).x()[24], 0.01F);
    }

    @Test
    void curlShadeStaysInRange() {
        for (float progress = 0; progress <= 1; progress += 0.001F) {
            for (boolean forward : new boolean[]{true, false}) {
                for (float shade : Curl.of(progress, forward, 144, 24).shade()) {
                    assertTrue(shade >= 0 && shade <= 1, "shade " + shade + " at " + progress);
                }
            }
        }
    }

    @Test
    void aHeldPageFollowsTheHand() {
        for (float reach : new float[]{0.5F, 0.75F, 1}) {
            float before = 0;
            for (float x = 144 * reach; x > -144 * reach; x--) {
                float progress = Curl.progressAt(x, reach, 144, 24);
                assertTrue(progress >= before, "went back at " + x);
                assertEquals(x, Curl.of(progress, true, 144, 24).x()[Math.round(24 * reach)], 1.5F);
                before = progress;
            }
        }
    }

    private static Quest with(Quest.Rules rules, String... requires) {
        return new Quest(Line.EMPTY, List.of(requires), rules, Map.of("logs", () -> 8), Map.of());
    }

    private static Library chapter(Map<String, Quest> quests, Spread... spreads) {
        return new Library(Map.of(), Map.of("a:one", new Chapter(Line.EMPTY, "", "", quests, List.of(spreads))));
    }

    private static Function<String, QuestProgress> done(String... quests) {
        return id -> List.of(quests).contains(id.substring(id.indexOf('#') + 1)) ? QuestProgress.EMPTY.finish(LOGS, Set.of(), 0) : QuestProgress.EMPTY;
    }

    @Test
    void someOfTheRequiredQuestsCanBeEnough() {
        Library library = chapter(Map.of("a", LOGS, "b", LOGS, "c", LOGS, "end", with(new Quest.Rules(2, false, Quest.Hidden.NEVER, false, false, 0), "a", "b", "c")));
        assertFalse(library.unlocked("a:one#end", done("a")));
        assertTrue(library.unlocked("a:one#end", done("a", "c")));
        assertEquals(List.of(), library.problems());
    }

    @Test
    void aWayAroundIsNotACircle() {
        Quest.Rules any = new Quest.Rules(1, false, Quest.Hidden.NEVER, false, false, 0);
        assertEquals(List.of(), chapter(Map.of("a", LOGS, "b", with(any, "a", "c"), "c", with(Quest.Rules.NONE, "b"))).problems());
        assertEquals(2, chapter(Map.of("b", with(Quest.Rules.NONE, "c"), "c", with(Quest.Rules.NONE, "b"))).problems().size());
        assertEquals(1, chapter(Map.of("a", LOGS, "b", with(new Quest.Rules(2, false, Quest.Hidden.NEVER, false, false, 0), "a"))).problems().size());
    }

    @Test
    void hiddenQuestsTakeTheirPagesWithThem() {
        Spread text = new Spread("text", Optional.of("late"), List.of(), List.of());
        Spread both = spread("both", new Widget.QuestEntry("late"), new Widget.QuestEntry("a"));
        Spread secret = spread("secret", new Widget.QuestEntry("secret"));
        Library library = chapter(Map.of("a", LOGS,
                "late", with(new Quest.Rules(Quest.Rules.ALL, false, Quest.Hidden.UNTIL_UNLOCKED, false, false, 0), "a"),
                "secret", with(new Quest.Rules(Quest.Rules.ALL, false, Quest.Hidden.UNTIL_COMPLETE, false, false, 0))), text, both, secret);
        Book book = new Book(Line.EMPTY, List.of("a:one"), false, false, false, true, false, "", Patch.NONE);
        assertEquals(List.of(new PageRef("a:one", "both")), Contents.of(library, book, 0, done()).pages());
        assertEquals(2, Contents.of(library, book, 0, done("a")).size());
        assertEquals(3, Contents.of(library, book, 0, done("a", "secret")).size());
        assertEquals(new Library.Tally(0, 1), library.tally("a:one", done()));
        assertEquals(new Library.Tally(1, 2), library.tally("a:one", done("a")));
    }

    @Test
    void aPageThatIsGoneLeavesYouAtTheOneBefore() {
        Library library = library(spread("x"), spread("y"), spread("z"));
        Library fewer = library(spread("x"), spread("z"));
        Contents before = Contents.of(library, library.books().get("a:book"), 2, done());
        Contents after = Contents.of(fewer, fewer.books().get("a:book"), 1, done());
        assertEquals(1, after.nearest(before, 3));
        assertEquals(2, after.nearest(before, 4));
        assertEquals(0, after.nearest(before, 1));
    }

    @Test
    void optionalQuestsAreNotCounted() {
        Library library = chapter(Map.of("a", LOGS, "extra", with(new Quest.Rules(Quest.Rules.ALL, true, Quest.Hidden.NEVER, false, false, 0))));
        Book book = new Book(Line.EMPTY, List.of("a:one"), false, false, false, true, false, "", Patch.NONE);
        assertEquals(new Library.Tally(1, 1), library.tally("a:one", done("a")));
        assertEquals(100, library.percentDone(book, done("a")));
        assertEquals(0, library.percentDone(book, done("extra")));
    }

    @Test
    void repeatingKeepsLaterQuestsOpen() {
        Quest daily = new Quest(Line.EMPTY, List.of(), new Quest.Rules(Quest.Rules.ALL, false, Quest.Hidden.NEVER, false, true, 60), Map.of("logs", () -> 8), Map.of("axe", REWARD));
        QuestProgress finished = QuestProgress.EMPTY.finish(daily, Set.of(), 100);
        assertFalse(finished.isRepeatable(daily));
        QuestProgress claimed = finished.claim(daily, Map.of());
        assertTrue(claimed.isRepeatable(daily));
        assertEquals(50, claimed.repeatableIn(daily, 110));
        assertEquals(0, claimed.repeatableIn(daily, 200));
        QuestProgress again = claimed.again();
        assertFalse(again.complete());
        assertTrue(chapter(Map.of("daily", daily, "next", needs("daily"))).unlocked("a:one#next", id -> id.endsWith("daily") ? again : QuestProgress.EMPTY));
        assertEquals(2, again.finish(daily, Set.of(), 300).times());
        assertTrue(again.finish(daily, Set.of(), 300).canClaim(daily));
    }

    private record Task(boolean isClickable, Optional<String> problem) implements Objective {

        @Override
        public int count() {
            return 1;
        }
    }

    private static List<String> problems(Quest.Hidden hidden, Task task) {
        Quest quest = new Quest(Line.EMPTY, List.of(), new Quest.Rules(Quest.Rules.ALL, false, hidden, false, false, 0), Map.of("task", task), Map.of());
        return new Library(Map.of(), Map.of("a:one", new Chapter(Line.EMPTY, "", "", Map.of("secret", quest), List.of()))).problems();
    }

    @Test
    void nobodyCanClickInAHiddenQuest() {
        assertEquals(1, problems(Quest.Hidden.UNTIL_COMPLETE, new Task(true, Optional.empty())).size());
        assertEquals(List.of(), problems(Quest.Hidden.UNTIL_COMPLETE, new Task(false, Optional.empty())));
        assertEquals(List.of(), problems(Quest.Hidden.UNTIL_UNLOCKED, new Task(true, Optional.empty())));
    }

    @Test
    void anObjectiveCanReportItsOwnProblem() {
        assertEquals(List.of("quest a:one#secret is odd"), problems(Quest.Hidden.NEVER, new Task(false, Optional.of("is odd"))));
    }
}
