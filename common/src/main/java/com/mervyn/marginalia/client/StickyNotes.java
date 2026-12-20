package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Contents;
import com.mervyn.marginalia.core.Edit;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Widget;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;

public class StickyNotes {

    private static final Identifier PAD = Constants.id("book/note_pad");
    private static final int PAD_X = 240;
    private static final int PAD_Y = 178;
    private static final int PAD_WIDTH = 42;
    private static final int PAD_HEIGHT = 32;
    private static final int FLAG_WIDTH = 20;
    private static final int FLAG_HEIGHT = 16;
    private static final int FLAG_SHOWN = 9;
    private static final int FLAG_GAP = 17;
    static final int LAST_FLAG = Page.HEIGHT - 24;
    static final int FLAGS_BELOW = 4;
    private static final Random IDS = new Random();

    private record Flag(Paper paper, int spread, boolean right, int y) {

        int x(boolean hovered) {
            int shown = FLAG_SHOWN + (hovered ? 3 : 0);
            return right ? 2 * Page.WIDTH + shown - FLAG_WIDTH : -shown;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x(false) && mouseX < x(false) + FLAG_WIDTH && mouseY >= y && mouseY < y + FLAG_HEIGHT;
        }
    }

    private final Font font;
    private final HeldJournal journal;
    private final NoteEditor editor;
    private final Contents contents;
    private final int flagsLeft;
    private final int flagsRight;
    private final BiConsumer<PageRef, String> follow;
    private Annotations shown;
    private List<Paper> papers = List.of();

    private Paper held;
    private boolean fresh;
    private boolean moved;
    private int pressedX;
    private int pressedY;
    private int gripX;
    private int gripY;

    public StickyNotes(Font font, HeldJournal journal, NoteEditor editor, Contents contents, int flagsLeft, int flagsRight, BiConsumer<PageRef, String> follow) {
        this.font = font;
        this.journal = journal;
        this.editor = editor;
        this.contents = contents;
        this.flagsLeft = flagsLeft;
        this.flagsRight = flagsRight;
        this.follow = follow;
    }

    private List<Paper> papers() {
        Annotations now = journal.annotations();
        if (!now.equals(shown)) {
            shown = now;
            papers = new ArrayList<>();
            Library library = ClientLibrary.library();
            for (PageRef page : contents.pages()) {
                if (!page.chapter().isEmpty()) {
                    Spread spread = library.chapters().get(page.chapter()).spreads().stream().filter(candidate -> candidate.id().equals(page.spread())).findFirst().orElseThrow();
                    addPrinted(page, spread.left(), false);
                    addPrinted(page, spread.right(), true);
                }
            }
            now.notes().stream().filter(note -> !isHidden(library, note.page())).forEach(note -> papers.add(new Paper(font, note)));
        }
        return papers;
    }

    private static boolean isHidden(Library library, PageRef page) {
        return library.chapters().containsKey(page.chapter()) && library.chapters().get(page.chapter()).spreads().stream()
                .anyMatch(spread -> spread.id().equals(page.spread()) && library.isHidden(page.chapter(), spread, ClientLibrary::progress));
    }

    private void addPrinted(PageRef page, List<Widget> widgets, boolean right) {
        for (Widget widget : widgets) {
            if (widget instanceof Widget.Note note) {
                String key = Library.noteKey(page, note.id());
                papers.add(new Paper(font, note, key, page, right, shown.moved().get(key), target -> follow.accept(page, target)));
            }
        }
    }

    private int spread(Paper paper) {
        int spread = contents.find(paper.page());
        return spread < 0 ? contents.size() - 1 : spread;
    }

    public void draw(PageCanvas canvas, int spread, boolean right, int mouseX, int mouseY) {
        for (Paper paper : papers()) {
            if (spread(paper) == spread && paper.right() == right && !(paper == held && moved) && !editor.isLifted(paper.note())) {
                paper.draw(canvas, paper.spot().x(), paper.spot().y(), mouseX, mouseY, 0);
            }
        }
    }

    public Paper at(int spread, int mouseX, int mouseY) {
        boolean right = mouseX >= Page.WIDTH;
        return papers().reversed().stream()
                .filter(paper -> spread(paper) == spread && paper.right() == right && paper.contains(mouseX - (right ? Page.WIDTH : 0), mouseY))
                .findFirst().orElse(null);
    }

    public static boolean isOverPad(int mouseX, int mouseY) {
        return mouseX >= PAD_X && mouseX < PAD_X + PAD_WIDTH && mouseY >= Page.HEIGHT && mouseY < PAD_Y + PAD_HEIGHT;
    }

    private List<Flag> flags(int current) {
        List<Flag> flags = new ArrayList<>();
        for (boolean right : new boolean[]{false, true}) {
            List<Paper> side = papers().stream()
                    .filter(paper -> right ? spread(paper) > current : spread(paper) < current)
                    .filter(paper -> paper.spot().overhang(paper.right(), paper.width()) > 0)
                    .sorted(Comparator.comparingInt(paper -> paper.spot().y()))
                    .toList();
            int first = Math.min(right ? flagsRight : flagsLeft, LAST_FLAG);
            int gap = side.size() < 2 ? 0 : Math.min(FLAG_GAP, (LAST_FLAG - first) / (side.size() - 1));
            int y = first;
            for (int i = 0; i < side.size(); i++) {
                Paper paper = side.get(i);
                y = Math.clamp(paper.spot().y() + 10, y, LAST_FLAG - (side.size() - 1 - i) * gap);
                flags.add(new Flag(paper, spread(paper), right, y));
                y += gap;
            }
        }
        return flags;
    }

    public void drawBehind(PageCanvas canvas, int current, int mouseX, int mouseY) {
        Flag hovered = flagAt(current, mouseX, mouseY);
        for (Flag flag : flags(current)) {
            boolean over = hovered != null && flag.paper == hovered.paper;
            canvas.sprite(Paper.chip(flag.paper.colour()), flag.x(over), flag.y, FLAG_WIDTH, FLAG_HEIGHT);
            if (over) {
                canvas.handCursor();
                if (!flag.paper.words().getString().isBlank()) {
                    canvas.tooltip(flag.paper.words());
                }
            }
        }
        boolean overPad = isOverPad(mouseX, mouseY) && held == null;
        if (journal.annotations().notes().size() < Annotations.MOST_NOTES) {
            canvas.sprite(PAD, PAD_X, PAD_Y - (overPad ? 1 : 0), PAD_WIDTH, PAD_HEIGHT);
            if (overPad) {
                canvas.handCursor();
                canvas.tooltip(Component.translatable("marginalia.note.pad"));
            }
        }
    }

    private Flag flagAt(int current, int mouseX, int mouseY) {
        if (mouseX >= 0 && mouseX < 2 * Page.WIDTH) {
            return null;
        }
        return flags(current).reversed().stream().filter(flag -> flag.contains(mouseX, mouseY)).findFirst().orElse(null);
    }

    public int flagTarget(int current, int mouseX, int mouseY) {
        Flag flag = flagAt(current, mouseX, mouseY);
        return flag == null ? -1 : flag.spread;
    }

    public boolean isHeld() {
        return held != null;
    }

    public void tearOff(PageRef page, int mouseX, int mouseY) {
        if (journal.annotations().notes().size() >= Annotations.MOST_NOTES) {
            return;
        }
        Spot spot = new Spot(40 + IDS.nextInt(12), 110 + IDS.nextInt(12));
        hold(new Paper(font, new Note(IDS.nextInt(), "", "", Note.COLOURS.getFirst(), "", page, true, spot)), mouseX, mouseY, Note.WIDTH / 2, 8);
        fresh = true;
        BookSounds.notePeels();
    }

    public void press(Paper paper, int mouseX, int mouseY) {
        hold(paper, mouseX, mouseY, mouseX - (paper.right() ? Page.WIDTH : 0) - paper.spot().x(), mouseY - paper.spot().y());
        fresh = false;
    }

    private void hold(Paper paper, int mouseX, int mouseY, int gripX, int gripY) {
        held = paper;
        moved = false;
        pressedX = mouseX;
        pressedY = mouseY;
        this.gripX = gripX;
        this.gripY = gripY;
    }

    public void drag(int mouseX, int mouseY) {
        if (!moved && Math.max(Math.abs(mouseX - pressedX), Math.abs(mouseY - pressedY)) >= BookScreen.DRAG_START) {
            moved = true;
            if (!fresh) {
                BookSounds.notePeels();
            }
        }
    }

    private boolean isMine() {
        return fresh || held.note() != null && journal.wrote(held.note());
    }

    private static boolean isOverBook(int mouseX, int mouseY) {
        return mouseX >= -Spot.OVERHANG && mouseX < 2 * Page.WIDTH + Spot.OVERHANG && mouseY >= 0 && mouseY < Page.HEIGHT;
    }

    public void drawHeld(PageCanvas canvas, int mouseX, int mouseY) {
        if (held == null || !moved) {
            return;
        }
        held.draw(canvas, mouseX - gripX, mouseY - gripY, Integer.MIN_VALUE / 2, 0, 2);
        canvas.grabCursor();
        if (isMine() && !fresh && !isOverBook(mouseX, mouseY)) {
            canvas.tooltip(Component.translatable("marginalia.note.throw_away"));
        }
    }

    public Note letGo(int current, int mouseX, int mouseY) {
        Paper paper = held;
        boolean mine = isMine();
        held = null;
        if (!moved) {
            return fresh ? stick(paper, contents.pages().get(current), true, paper.spot()) : paper.note();
        }
        int x = mouseX - gripX;
        Spot dropped = new Spot(x, mouseY - gripY);
        if (!mine) {
            if (spread(paper) == current && isOverBook(mouseX, mouseY)) {
                Spot spot = new Spot(x - (paper.right() ? Page.WIDTH : 0), dropped.y()).on(paper.right(), paper.width(), paper.height());
                journal.edit(paper.note() == null ? new Edit.Slide(paper.key(), spot) : new Edit.Move(paper.note().id(), paper.page(), paper.right(), spot));
            }
            BookSounds.noteSticks();
            return null;
        }
        if (!isOverBook(mouseX, mouseY)) {
            if (!fresh) {
                journal.edit(new Edit.Peel(paper.note().id()));
            }
            return null;
        }
        boolean right = x + paper.width() / 2 >= Page.WIDTH;
        Spot spot = new Spot(x - (right ? Page.WIDTH : 0), dropped.y());
        PageRef page = contents.pages().get(current);
        if (fresh) {
            return stick(paper, page, right, spot);
        }
        journal.edit(new Edit.Move(paper.note().id(), page, right, spot));
        BookSounds.noteSticks();
        return null;
    }

    private Note stick(Paper paper, PageRef page, boolean right, Spot spot) {
        journal.edit(new Edit.Stick(paper.note().id(), paper.colour(), page, right, spot));
        BookSounds.noteSticks();
        return journal.annotations().note(paper.note().id());
    }
}
