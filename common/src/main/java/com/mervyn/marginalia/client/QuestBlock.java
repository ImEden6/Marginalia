package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Objective;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.core.Reward;
import com.mervyn.marginalia.network.ClaimPayload;
import com.mervyn.marginalia.network.ClickPayload;
import com.mervyn.marginalia.network.RepeatPayload;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.quest.ChoiceReward;
import com.mervyn.marginalia.quest.GivenReward;
import com.mervyn.marginalia.quest.TrackedObjective;
import com.mervyn.marginalia.recipe.RecipeViewer;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

public class QuestBlock implements Block {

    private static final Identifier POCKET = Constants.id("book/pocket");
    private static final Identifier POCKET_HOVERED = Constants.id("book/pocket_hovered");
    private static final Identifier POCKET_OPEN = Constants.id("book/pocket_open");
    private static final Identifier SEAL = Constants.id("book/seal");
    private static final Identifier SEAL_HOVERED = Constants.id("book/seal_hovered");
    private static final Identifier SEAL_HALF = Constants.id("book/seal_half");
    private static final Identifier SEAL_CRACKED = Constants.id("book/seal_cracked");
    private static final Identifier SEAL_LEFT = Constants.id("book/seal_left");
    private static final Identifier SEAL_RIGHT = Constants.id("book/seal_right");
    private static final Identifier VEIL = Constants.id("book/reward_veil");
    private static final Identifier RING = Constants.id("book/ring");
    private static final Identifier AGAIN = Constants.id("book/again");
    private static final int GAP = 4;
    private static final int INDENT = 8;
    private static final int POCKET_WIDTH = 34;
    private static final int POCKET_HEIGHT = 28;
    private static final int SEAL_X = 11;
    private static final int SEAL_Y = 8;
    private static final int SEAL_SIZE = 13;
    private static final int REWARD_X = POCKET_WIDTH + 5;
    private static final int REWARD_Y = 7;
    private static final int REWARD_SIZE = 16;
    private static final int REWARD_SPACING = 18;
    private static final int REWARDS_ACROSS = (Page.TEXT_WIDTH - REWARD_X - REWARD_SIZE) / REWARD_SPACING + 1;
    private static final int RING_SIZE = 20;
    private static final int RING_EDGE = (RING_SIZE - REWARD_SIZE) / 2;
    private static final int OPTIONS_ACROSS = Page.TEXT_WIDTH / RING_SIZE;
    private static final int AGAIN_SIZE = 9;
    private static final int HALF_CRACKED = 40;
    private static final int FALLING = 160;
    private static final int POCKET_OPENS = 60;
    private static final int BETWEEN_REWARDS = 60;
    private static final int FLIGHT = 180;
    private static final int FLYING_ALONE = 4;
    private static final int PICTURE_MILLIS = 1200;

    private record Row(String name, TrackedObjective objective, List<ItemStack> pictures, List<List<FormattedCharSequence>> labels, int y, int textX, int height) {

        private static final int PICTURE_X = 13;

        boolean isOverPicture(int mouseX, int mouseY) {
            return !pictures.isEmpty() && QuestBlock.isOver(mouseX, mouseY, PICTURE_X, y, 16, 16);
        }

        int shown() {
            return pictures.isEmpty() ? 0 : (int) (Util.getMillis() / PICTURE_MILLIS % pictures.size());
        }

        int statusY() {
            return y + labels.get(shown()).size() * TextBlock.LINE_HEIGHT;
        }

        boolean isOver(int mouseX, int mouseY) {
            return mouseX >= 0 && mouseX < Page.TEXT_WIDTH && mouseY >= y && mouseY < y + height;
        }
    }

    private record Missing(String quest, List<FormattedCharSequence> lines, int x, int y) {

        boolean isOver(int mouseX, int mouseY) {
            return quest != null && QuestBlock.isOver(mouseX, mouseY, 0, y, Page.TEXT_WIDTH, lines.size() * TextBlock.LINE_HEIGHT);
        }

        int bottom() {
            return y + lines.size() * TextBlock.LINE_HEIGHT;
        }
    }

    private record Prize(GivenReward reward, int x, int y) {

        boolean isOver(int mouseX, int mouseY) {
            return QuestBlock.isOver(mouseX, mouseY, x, y, REWARD_SIZE, REWARD_SIZE);
        }
    }

    private record Choice(String name, List<FormattedCharSequence> label, int y, Map<String, Prize> options) {
    }

    private final Font font;
    private final String id;
    private final Quest quest;
    private final Library library;
    private final Consumer<String> openQuest;
    private final Moments moments;
    private final TextBlock title;
    private final List<Row> rows = new ArrayList<>();
    private final List<Prize> prizes = new ArrayList<>();
    private final List<Choice> choices = new ArrayList<>();
    private final int bodyY;
    private final int pocketY;
    private final int againY;
    private final int bottom;

    public QuestBlock(Font font, String id, Library library, Moments moments, Consumer<String> openQuest) {
        this.font = font;
        this.id = id;
        this.library = library;
        this.openQuest = openQuest;
        this.moments = moments;
        quest = library.quest(id);
        title = new TextBlock(font, TextBlock.styled(quest.title()).copy().withStyle(style -> style.withBold(true)), Page.TEXT_WIDTH, Ink.ink().text(), false, link -> {
        });
        bodyY = title.height() + GAP + (quest.rules().optional() ? TextBlock.LINE_HEIGHT : 0);
        int y = bodyY;
        for (Map.Entry<String, Objective> entry : quest.objectives().entrySet()) {
            Row row = row(entry.getKey(), (TrackedObjective) entry.getValue(), y);
            rows.add(row);
            y += row.height + GAP;
        }
        pocketY = y;
        y = quest.rewards().isEmpty() ? pocketY - GAP : pocketY + POCKET_HEIGHT;
        for (Reward reward : quest.rewards().values()) {
            if (!(reward instanceof ChoiceReward)) {
                Prize prize = new Prize((GivenReward) reward, REWARD_X + prizes.size() % REWARDS_ACROSS * REWARD_SPACING, pocketY + REWARD_Y + prizes.size() / REWARDS_ACROSS * REWARD_SPACING);
                prizes.add(prize);
                y = Math.max(y, prize.y + REWARD_SIZE);
            }
        }
        for (Map.Entry<String, Reward> entry : quest.rewards().entrySet()) {
            if (entry.getValue() instanceof ChoiceReward choice) {
                y = addChoice(entry.getKey(), choice, y + GAP);
            }
        }
        againY = y + GAP;
        bottom = quest.rules().repeatable() ? againY + TextBlock.LINE_HEIGHT : y;
    }

    private int addChoice(String name, ChoiceReward choice, int y) {
        List<FormattedCharSequence> label = split(choice.label().map(TextBlock::styled).or(choice::describe).orElseThrow(), 0);
        int optionsY = y + label.size() * TextBlock.LINE_HEIGHT;
        Map<String, Prize> options = new LinkedHashMap<>();
        choice.options().forEach((option, reward) -> options.put(option, new Prize(reward,
                RING_EDGE + options.size() % OPTIONS_ACROSS * RING_SIZE, optionsY + RING_EDGE + options.size() / OPTIONS_ACROSS * RING_SIZE)));
        choices.add(new Choice(name, label, y, options));
        return optionsY + Math.ceilDiv(options.size(), OPTIONS_ACROSS) * RING_SIZE;
    }

    private Row row(String name, TrackedObjective objective, int y) {
        List<ItemStack> pictures = objective.pictures();
        int textX = pictures.isEmpty() ? 14 : 32;
        List<List<FormattedCharSequence>> labels = objective.label().isPresent() || pictures.isEmpty() || !objective.name().getString().isEmpty()
                ? List.of(split(objective.label().map(TextBlock::styled).orElseGet(objective::name), textX))
                : pictures.stream().map(picture -> split(picture.getHoverName(), textX)).toList();
        int lines = labels.stream().mapToInt(List::size).max().orElse(0) + Math.max(status(objective.status(0), textX).size(), status(objective.status(objective.count() - 1), textX).size());
        List<List<FormattedCharSequence>> perPicture = labels.size() == Math.max(1, pictures.size()) ? labels : pictures.stream().map(picture -> labels.getFirst()).toList();
        return new Row(name, objective, pictures, perPicture, y, textX, Math.max(pictures.isEmpty() ? 0 : 16, lines * TextBlock.LINE_HEIGHT));
    }

    private List<FormattedCharSequence> status(Component status, int x) {
        return status.getString().isEmpty() ? List.of() : split(status, x);
    }

    private List<FormattedCharSequence> split(Component text, int x) {
        return font.split(text, Page.TEXT_WIDTH - x);
    }

    private List<Missing> missing() {
        List<Missing> missing = new ArrayList<>();
        List<String> requires = library.requires(id);
        List<String> open = requires.stream().filter(required -> !ClientLibrary.progress(required).everComplete()).toList();
        boolean any = quest.rules().requiresCount() < requires.size();
        int x = any ? INDENT : 0;
        int y = bodyY;
        if (any) {
            int needed = quest.rules().requiresCount() - (requires.size() - open.size());
            Missing lead = new Missing(null, split(needed == 1 ? Component.translatable("marginalia.first.any_one") : Component.translatable("marginalia.first.any", needed), 0), 0, y);
            missing.add(lead);
            y = lead.bottom();
        }
        for (String required : open) {
            Quest other = library.quest(required);
            boolean hidden = other != null && library.isHidden(required, ClientLibrary::progress);
            Component name = other == null ? Component.literal(required) : hidden ? Component.translatable("marginalia.first.hidden") : TextBlock.styled(other.title());
            Missing next = new Missing(hidden ? null : required, split(any ? name : Component.translatable("marginalia.first", name), x), x, y);
            missing.add(next);
            y = next.bottom();
        }
        return missing;
    }

    private boolean isLocked(QuestProgress progress) {
        return !progress.complete() && !library.unlocked(id, ClientLibrary::progress);
    }

    @Override
    public int height() {
        return isLocked(ClientLibrary.progress(id)) ? Math.max(bottom, missing().getLast().bottom()) : bottom;
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        QuestProgress progress = ClientLibrary.progress(id);
        if (isLocked(progress)) {
            drawLocked(canvas, mouseX, mouseY);
            return;
        }
        title.draw(canvas, mouseX, mouseY);
        drawOptional(canvas);
        rows.forEach(row -> drawRow(canvas, row, progress, mouseX, mouseY));
        if (!quest.rewards().isEmpty()) {
            drawRewards(canvas, progress, mouseX, mouseY);
        }
        if (progress.isRepeatable(quest)) {
            drawAgain(canvas, progress, mouseX, mouseY);
        }
    }

    private void drawOptional(PageCanvas canvas) {
        if (quest.rules().optional()) {
            Component optional = Component.translatable("marginalia.optional").withStyle(style -> style.withItalic(true));
            canvas.text(optional.getVisualOrderText(), 0, bodyY - GAP - TextBlock.LINE_HEIGHT + 1, Ink.ink().faded());
        }
    }

    private void drawLocked(PageCanvas canvas, int mouseX, int mouseY) {
        int y = 0;
        for (FormattedCharSequence line : font.split(TextBlock.styled(quest.title()), Page.TEXT_WIDTH)) {
            canvas.text(line, 0, y, Ink.ink().faint());
            y += TextBlock.LINE_HEIGHT;
        }
        drawOptional(canvas);
        for (Missing missing : missing()) {
            boolean hovered = missing.isOver(mouseX, mouseY);
            for (int i = 0; i < missing.lines.size(); i++) {
                canvas.text(missing.lines.get(i), missing.x, missing.y + i * TextBlock.LINE_HEIGHT, hovered ? Ink.ink().link() : Ink.ink().faded());
            }
            if (hovered) {
                canvas.handCursor();
            }
        }
    }

    private void drawRow(PageCanvas canvas, Row row, QuestProgress progress, int mouseX, int mouseY) {
        int wanted = row.objective.count();
        int count = progress.complete() ? wanted : Math.min(progress.count(row.name), wanted);
        boolean done = count >= wanted;
        boolean clickable = canClick(row, progress);
        boolean opensRecipe = row.objective.wantsPictured() && RecipeViewer.isThere() && row.isOverPicture(mouseX, mouseY);
        boolean hovered = clickable && !opensRecipe && row.isOver(mouseX, mouseY);
        boolean cameUpEmpty = Moments.isEmpty(Library.questId(id, row.name));
        int boxY = row.pictures.isEmpty() ? row.y - 1 : row.y + 3;
        float ticked = moments.objectiveTick(id, row.name, done);
        done = ticked == 1;
        Marks.box(canvas, 0, boxY);
        Marks.tick(canvas, 0, boxY, ticked);
        if (!row.pictures.isEmpty()) {
            ItemStack shown = row.pictures.get(row.shown());
            canvas.item(shown, Row.PICTURE_X, row.y);
            if (row.isOverPicture(mouseX, mouseY) && !cameUpEmpty) {
                canvas.tooltip(shown);
            }
        }
        if (cameUpEmpty && !hovered) {
            Moments.cameUpEmpty("");
        } else if (hovered && (cameUpEmpty || !row.isOverPicture(mouseX, mouseY))) {
            row.objective.howToHandIn().ifPresent(how -> canvas.tooltip(cameUpEmpty ? Component.empty().append(row.objective.nothingToHandIn().copy().withStyle(ChatFormatting.RED)).append("\n").append(how) : how));
        }
        List<FormattedCharSequence> status = status(row.objective.status(count).copy().withStyle(style -> style.withUnderlined(hovered)), row.textX);
        List<FormattedCharSequence> label = row.labels.get(row.shown());
        for (int i = 0; i < label.size(); i++) {
            canvas.text(label.get(i), row.textX, row.y + i * TextBlock.LINE_HEIGHT, done ? Ink.ink().faded() : hovered && status.isEmpty() ? Ink.ink().link() : Ink.ink().text());
        }
        for (int i = 0; i < status.size(); i++) {
            canvas.text(status.get(i), row.textX, row.statusY() + i * TextBlock.LINE_HEIGHT, clickable ? Ink.ink().link() : done ? Ink.ink().done() : Ink.ink().faded());
        }
        if (hovered || opensRecipe) {
            canvas.handCursor();
        }
    }

    private void drawRewards(PageCanvas canvas, QuestProgress progress, int mouseX, int mouseY) {
        boolean claimable = progress.canClaim(quest);
        long broken = moments.brokenFor(id, progress.complete() && !claimable);
        long pressed = moments.pressedFor(id);
        boolean overPocket = claimable && pressed < 0 && isOverPocket(mouseX, mouseY);
        boolean hovered = overPocket && hasPicked(progress);
        canvas.sprite(broken >= POCKET_OPENS ? POCKET_OPEN : hovered ? POCKET_HOVERED : POCKET, 0, pocketY, POCKET_WIDTH, POCKET_HEIGHT);
        if (hovered) {
            canvas.handCursor();
            canvas.tooltip(Component.translatable("marginalia.claim"));
        } else if (overPocket) {
            canvas.tooltip(Component.translatable("marginalia.claim.pick_first"));
        }
        for (int i = 0; i < prizes.size(); i++) {
            drawFlying(canvas, prizes.get(i), i, broken, mouseX, mouseY);
        }
        for (int i = 0; i < choices.size(); i++) {
            drawChoice(canvas, choices.get(i), prizes.size() + i, broken, progress, mouseX, mouseY);
        }
        if (broken < 0) {
            drawSeal(canvas, pressed < 0 ? hovered ? SEAL_HOVERED : SEAL : pressed < HALF_CRACKED ? SEAL_HALF : SEAL_CRACKED, 0, pressed < 0 ? 0 : 1, 1);
        } else if (broken < FALLING) {
            float time = (float) broken / FALLING;
            float alpha = time > 0.7F ? 0.5F : 1;
            drawSeal(canvas, SEAL_LEFT, -2 * time, 1 + 9 * time * time, alpha);
            drawSeal(canvas, SEAL_RIGHT, 2 * time, 1 + 9 * time * time, alpha);
        }
    }

    private void drawSeal(PageCanvas canvas, Identifier sprite, float x, float y, float alpha) {
        canvas.push();
        canvas.move(SEAL_X + x, pocketY + SEAL_Y + y);
        canvas.sprite(sprite, 0, 0, SEAL_SIZE, SEAL_SIZE, alpha);
        canvas.pop();
    }

    private String picked(Choice choice, QuestProgress progress) {
        return progress.picks().getOrDefault(choice.name, moments.picks(id).get(choice.name));
    }

    private boolean hasPicked(QuestProgress progress) {
        return choices.stream().allMatch(choice -> progress.claimed().contains(choice.name) || choice.options.containsKey(picked(choice, progress)));
    }

    private boolean canPick(Choice choice, QuestProgress progress) {
        return progress.canClaim(quest) && moments.pressedFor(id) < 0 && !progress.claimed().contains(choice.name);
    }

    private void drawChoice(PageCanvas canvas, Choice choice, int index, long broken, QuestProgress progress, int mouseX, int mouseY) {
        for (int i = 0; i < choice.label.size(); i++) {
            canvas.text(choice.label.get(i), 0, choice.y + i * TextBlock.LINE_HEIGHT, Ink.ink().faded());
        }
        boolean claimed = progress.claimed().contains(choice.name);
        String picked = picked(choice, progress);
        choice.options.forEach((name, prize) -> {
            if (claimed && name.equals(picked)) {
                drawFlying(canvas, prize, index, broken, mouseX, mouseY);
            } else {
                drawPrize(canvas, prize, claimed, mouseX, mouseY);
            }
            if (name.equals(picked)) {
                canvas.sprite(RING, prize.x - RING_EDGE, prize.y - RING_EDGE, RING_SIZE, RING_SIZE);
            }
            if (canPick(choice, progress) && prize.isOver(mouseX, mouseY)) {
                canvas.handCursor();
            }
        });
    }

    private static void drawPrize(PageCanvas canvas, Prize prize, boolean veiled, int mouseX, int mouseY) {
        ItemStack picture = prize.reward.picture();
        canvas.item(picture, prize.x, prize.y);
        if (veiled) {
            canvas.sprite(VEIL, prize.x, prize.y, REWARD_SIZE, REWARD_SIZE);
        } else {
            canvas.count(picture, prize.x, prize.y);
        }
        if (prize.isOver(mouseX, mouseY)) {
            prize.reward.describe().ifPresentOrElse(canvas::tooltip, () -> canvas.tooltip(picture));
            if (prize.reward.describe().isEmpty() && RecipeViewer.isThere()) {
                canvas.handCursor();
            }
        }
    }

    private void drawFlying(PageCanvas canvas, Prize prize, int index, long broken, int mouseX, int mouseY) {
        long flown = broken - POCKET_OPENS - (long) Math.min(index, FLYING_ALONE) * BETWEEN_REWARDS;
        drawPrize(canvas, prize, flown < FLIGHT, mouseX, mouseY);
        if (flown >= 0 && flown < FLIGHT) {
            float eased = 1 - (float) Math.pow(1 - (float) flown / FLIGHT, 3);
            int startX = (POCKET_WIDTH - REWARD_SIZE) / 2;
            int startY = pocketY + REWARD_Y;
            canvas.push();
            canvas.move(startX + (prize.x - startX) * eased, startY + (prize.y - startY) * eased - 10 * (float) Math.sin(Math.PI * eased));
            canvas.item(prize.reward.picture(), 0, 0);
            canvas.pop();
        }
        if (moments.brokePast(id, POCKET_OPENS + FLIGHT + (long) index * BETWEEN_REWARDS)) {
            BookSounds.rewardLands(index);
        }
    }

    private void drawAgain(PageCanvas canvas, QuestProgress progress, int mouseX, int mouseY) {
        long wait = secondsLeft(progress);
        boolean hovered = wait == 0 && isOverAgain(mouseX, mouseY);
        Component text = wait > 0 ? Component.translatable("marginalia.again.wait", duration(wait)) : Component.translatable("marginalia.again").withStyle(style -> style.withUnderlined(hovered));
        if (wait == 0) {
            canvas.sprite(AGAIN, 0, againY, AGAIN_SIZE, AGAIN_SIZE);
        }
        canvas.text(text.getVisualOrderText(), wait > 0 ? 0 : AGAIN_SIZE + GAP, againY, wait > 0 ? Ink.ink().faded() : Ink.ink().link());
        if (hovered) {
            canvas.handCursor();
        }
    }

    private long secondsLeft(QuestProgress progress) {
        return progress.repeatableIn(quest, Minecraft.getInstance().level.getGameTime() / SharedConstants.TICKS_PER_SECOND);
    }

    private static Component duration(long seconds) {
        long minutes = seconds / 60;
        return minutes < 60
                ? Component.translatable("marginalia.again.minutes", minutes, twoDigits(seconds % 60))
                : Component.translatable("marginalia.again.hours", minutes / 60, twoDigits(minutes % 60), twoDigits(seconds % 60));
    }

    private static String twoDigits(long number) {
        return String.format(Locale.ROOT, "%02d", number);
    }

    private boolean isOverAgain(int mouseX, int mouseY) {
        return isOver(mouseX, mouseY, 0, againY, AGAIN_SIZE + GAP + font.width(Component.translatable("marginalia.again")), TextBlock.LINE_HEIGHT);
    }

    private boolean isOverPocket(int mouseX, int mouseY) {
        return isOver(mouseX, mouseY, 0, pocketY, POCKET_WIDTH, POCKET_HEIGHT);
    }

    private static boolean canClick(Row row, QuestProgress progress) {
        return row.objective.isClickable() && !progress.complete() && progress.count(row.name) < row.objective.count();
    }

    @Override
    public boolean click(int mouseX, int mouseY) {
        QuestProgress progress = ClientLibrary.progress(id);
        if (isLocked(progress)) {
            missing().stream().filter(missing -> missing.isOver(mouseX, mouseY)).findFirst().ifPresent(missing -> openQuest.accept(missing.quest));
            return true;
        }
        for (Row row : rows) {
            if (canClick(row, progress) && row.isOver(mouseX, mouseY)) {
                Moments.cameUpEmpty("");
                Services.NETWORK.toServer(new ClickPayload(id, row.name));
                return true;
            }
        }
        for (Choice choice : choices) {
            for (Map.Entry<String, Prize> option : choice.options.entrySet()) {
                if (canPick(choice, progress) && option.getValue().isOver(mouseX, mouseY)) {
                    moments.pick(id, choice.name, option.getKey());
                    return true;
                }
            }
        }
        if (progress.canClaim(quest) && hasPicked(progress) && moments.pressedFor(id) < 0 && isOverPocket(mouseX, mouseY)) {
            moments.press(id);
            Services.NETWORK.toServer(new ClaimPayload(id, Map.copyOf(moments.picks(id))));
            return true;
        }
        if (progress.isRepeatable(quest) && secondsLeft(progress) == 0 && isOverAgain(mouseX, mouseY)) {
            BookSounds.pencil();
            Services.NETWORK.toServer(new RepeatPayload(id));
            return true;
        }
        return false;
    }

    @Override
    public boolean wantsClick(int mouseX, int mouseY) {
        QuestProgress progress = ClientLibrary.progress(id);
        return choices.stream().anyMatch(choice -> canPick(choice, progress) && choice.options.values().stream().anyMatch(option -> option.isOver(mouseX, mouseY)));
    }

    @Override
    public ItemStack itemAt(int mouseX, int mouseY) {
        if (isLocked(ClientLibrary.progress(id))) {
            return ItemStack.EMPTY;
        }
        for (Row row : rows) {
            if (row.objective.wantsPictured() && row.isOverPicture(mouseX, mouseY)) {
                return row.pictures.get(row.shown());
            }
        }
        return Stream.concat(prizes.stream(), choices.stream().flatMap(choice -> choice.options.values().stream()))
                .filter(prize -> prize.reward.describe().isEmpty() && prize.isOver(mouseX, mouseY))
                .findFirst().map(prize -> prize.reward.picture()).orElse(ItemStack.EMPTY);
    }

    private static boolean isOver(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
