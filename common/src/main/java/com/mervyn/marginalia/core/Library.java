package com.mervyn.marginalia.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

public record Library(Map<String, Book> books, Map<String, Chapter> chapters) {

    public record Tally(int done, int total) {
    }

    public static final Library EMPTY = new Library(Map.of(), Map.of());

    public static String questId(String chapter, String quest) {
        return chapter + "#" + quest;
    }

    public Quest quest(String id) {
        int hash = id.indexOf('#');
        Chapter chapter = hash < 0 ? null : chapters.get(id.substring(0, hash));
        return chapter == null ? null : chapter.quests().get(id.substring(hash + 1));
    }

    public List<String> questIds() {
        return chapters.entrySet().stream()
                .flatMap(chapter -> chapter.getValue().quests().keySet().stream().map(quest -> questId(chapter.getKey(), quest)))
                .toList();
    }

    public int percentDone(Book book, Function<String, QuestProgress> progress) {
        List<String> quests = book.chapters().stream().filter(chapters::containsKey).flatMap(this::needed).toList();
        return quests.isEmpty() ? 0 : (int) (100 * quests.stream().filter(quest -> progress.apply(quest).everComplete()).count() / quests.size());
    }

    private Stream<String> needed(String chapter) {
        return chapters.get(chapter).quests().entrySet().stream()
                .filter(quest -> !quest.getValue().rules().optional())
                .map(quest -> questId(chapter, quest.getKey()));
    }

    public Tally tally(String chapter, Function<String, QuestProgress> progress) {
        List<String> quests = needed(chapter).filter(quest -> !isHidden(quest, progress)).toList();
        return new Tally((int) quests.stream().filter(quest -> progress.apply(quest).everComplete()).count(), quests.size());
    }

    public boolean isHidden(String id, Function<String, QuestProgress> progress) {
        return !progress.apply(id).everComplete() && switch (quest(id).rules().hidden()) {
            case NEVER -> false;
            case UNTIL_UNLOCKED -> !unlocked(id, progress);
            case UNTIL_COMPLETE -> true;
        };
    }

    public boolean isHidden(String chapter, Spread spread, Function<String, QuestProgress> progress) {
        List<String> quests = spread.quests().filter(chapters.get(chapter).quests()::containsKey).toList();
        return !quests.isEmpty() && quests.stream().allMatch(quest -> isHidden(questId(chapter, quest), progress));
    }

    public Book bookOf(String quest) {
        return bookWith(quest.substring(0, quest.indexOf('#')));
    }

    public Book bookWith(String chapter) {
        return books.entrySet().stream()
                .filter(book -> book.getValue().chapters().contains(chapter))
                .min(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue).orElse(null);
    }

    public PageRef pageOf(String quest) {
        int hash = quest.indexOf('#');
        String chapter = quest.substring(0, hash);
        return chapters.get(chapter).spreads().stream()
                .filter(spread -> spread.shows(quest.substring(hash + 1)))
                .findFirst()
                .map(spread -> new PageRef(chapter, spread.id()))
                .orElse(new PageRef(chapter, ""));
    }

    public static String noteKey(PageRef page, String note) {
        return page.chapter() + "#" + page.spread() + "/" + note;
    }

    public Widget.Note printed(String key) {
        int hash = key.indexOf('#');
        int slash = key.lastIndexOf('/');
        Chapter chapter = hash < 0 || slash < hash ? null : chapters.get(key.substring(0, hash));
        return chapter == null ? null : chapter.spreads().stream()
                .filter(spread -> spread.id().equals(key.substring(hash + 1, slash)))
                .flatMap(Spread::notes)
                .filter(note -> note.id().equals(key.substring(slash + 1)))
                .findFirst().orElse(null);
    }

    public List<String> requires(String id) {
        Quest quest = quest(id);
        String chapter = id.substring(0, id.indexOf('#') + 1);
        return quest == null ? List.of() : quest.requires().stream()
                .map(required -> required.contains("#") ? required : chapter + required)
                .toList();
    }

    public boolean unlocked(String id, Function<String, QuestProgress> progress) {
        return isOpen(id, required -> progress.apply(required).everComplete());
    }

    private boolean isOpen(String id, Predicate<String> isDone) {
        List<String> requires = requires(id);
        return requires.stream().filter(isDone).count() >= Math.min(requires.size(), quest(id).rules().requiresCount());
    }

    private Set<String> unlockable() {
        Set<String> found = new HashSet<>();
        boolean grew = true;
        while (grew) {
            grew = found.addAll(questIds().stream().filter(id -> isOpen(id, required -> found.contains(required) || quest(required) == null)).toList());
        }
        return found;
    }

    private boolean needsItself(String id) {
        Deque<String> open = new ArrayDeque<>(requires(id));
        Set<String> seen = new HashSet<>();
        while (!open.isEmpty()) {
            String next = open.pop();
            if (next.equals(id)) {
                return true;
            }
            if (seen.add(next)) {
                open.addAll(requires(next));
            }
        }
        return false;
    }

    public List<String> problems() {
        List<String> problems = new ArrayList<>();
        Set<String> unlockable = unlockable();
        books.forEach((id, book) -> book.chapters().stream()
                .filter(chapter -> !chapters.containsKey(chapter))
                .forEach(chapter -> problems.add("book " + id + " lists chapter " + chapter + ", which is missing or broken")));
        chapters.forEach((id, chapter) -> {
            if (books.values().stream().filter(book -> book.chapters().contains(id))
                    .map(book -> List.of(book.teamProgress(), book.teamRewards())).distinct().count() > 1) {
                problems.add("chapter " + id + " is in books that share progress or rewards differently, so only the first book's settings count");
            }
            Set<String> seen = new HashSet<>();
            for (Spread spread : chapter.spreads()) {
                String where = "chapter " + id + ", spread " + spread.id();
                spread.quest().filter(quest -> !chapter.quests().containsKey(quest))
                        .ifPresent(quest -> problems.add(where + ": it belongs to the quest " + quest + ", which does not exist"));
                if (!seen.add(spread.id())) {
                    problems.add(where + ": this id is used twice");
                }
                spread.widgets().forEach(widget -> check(widget, id, where, problems));
                Set<String> notes = new HashSet<>();
                spread.notes().filter(note -> !notes.add(note.id()))
                        .forEach(note -> problems.add(where + ": two notes are called " + note.id()));
            }
            for (String name : chapter.quests().keySet()) {
                String quest = questId(id, name);
                requires(quest).stream()
                        .filter(required -> quest(required) == null)
                        .forEach(required -> problems.add("quest " + quest + " requires " + required + ", which does not exist"));
                if (chapter.quests().get(name).objectives().isEmpty()) {
                    problems.add("quest " + quest + " has nothing to do, so it finishes by itself");
                }
                chapter.quests().get(name).objectives().values().forEach(objective -> objective.problem().ifPresent(problem -> problems.add("quest " + quest + " " + problem)));
                Quest.Rules rules = chapter.quests().get(name).rules();
                if (rules.hidden() == Quest.Hidden.UNTIL_COMPLETE && chapter.quests().get(name).objectives().values().stream().anyMatch(Objective::isClickable)) {
                    problems.add("quest " + quest + " can never be finished, because something in it has to be clicked in the book, but it's hidden until it's complete");
                }
                if (rules.requiresCount() != Quest.Rules.ALL && rules.requiresCount() > requires(quest).size()) {
                    problems.add("quest " + quest + " needs " + rules.requiresCount() + " of the quests it requires, but only lists " + requires(quest).size());
                }
                if (needsItself(quest) && !unlockable.contains(quest)) {
                    problems.add("quest " + quest + " can never unlock, because it requires itself further down the line");
                }
            }
        });
        return problems;
    }

    private void check(Widget widget, String chapter, String where, List<String> problems) {
        Optional<String> followed = switch (widget) {
            case Widget.Image image -> image.quest();
            case Widget.Sketch sketch -> sketch.quest();
            default -> Optional.empty();
        };
        followed.filter(quest -> !chapters.get(chapter).quests().containsKey(quest))
                .ifPresent(quest -> problems.add(where + ": a picture follows the quest " + quest + ", which does not exist"));
        switch (widget) {
            case Widget.QuestEntry entry when !chapters.get(chapter).quests().containsKey(entry.quest()) ->
                    problems.add(where + ": there is no quest named " + entry.quest());
            case Widget.Image image when image.width() > Spot.TEXT_WIDTH ->
                    problems.add(where + ": image " + image.texture() + " is " + image.width() + " wide, but a page only has room for " + Spot.TEXT_WIDTH);
            case Widget.Note note when note.text().isEmpty() && note.picture().isEmpty() ->
                    problems.add(where + ": note " + note.id() + " has no text and no picture");
            case Widget.Note note when !Note.COLOURS.contains(note.colour()) ->
                    problems.add(where + ": note " + note.id() + " can't be " + note.colour() + ", only " + String.join(", ", Note.COLOURS));
            case Widget.Text(Line line) when !line.translate() -> Markup.parse(line.text()).stream()
                    .filter(run -> !run.link().isEmpty() && !exists(PageRef.parse(run.link(), chapter)))
                    .forEach(run -> problems.add(where + ": the link to " + run.link() + " goes nowhere"));
            default -> {
            }
        }
    }

    private boolean exists(PageRef ref) {
        if (ref.equals(PageRef.INDEX)) {
            return true;
        }
        Chapter chapter = chapters.get(ref.chapter());
        return chapter != null && (ref.spread().isEmpty() || chapter.spreads().stream().anyMatch(spread -> spread.id().equals(ref.spread())));
    }
}
