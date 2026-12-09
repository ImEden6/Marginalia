package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Objective;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.network.ClaimPayload;
import com.mervyn.marginalia.network.ClickPayload;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.quest.GivenReward;
import com.mervyn.marginalia.quest.TrackedObjective;
import com.mervyn.marginalia.recipe.RecipeViewer;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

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
    private static final int GAP = 4;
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

    private record Missing(String quest, List<FormattedCharSequence> lines, int y) {

        boolean isOver(int mouseX, int mouseY) {
            return QuestBlock.isOver(mouseX, mouseY, 0, y, Page.TEXT_WIDTH, lines.size() * TextBlock.LINE_HEIGHT);
        }
    }

    private final Font font;
    private final String id;
    private final Quest quest;
    private final Library library;
    private final Consumer<String> openQuest;
    private final Moments moments;
    private final TextBlock title;
    private final List<Row> rows = new ArrayList<>();
    private final List<GivenReward> rewards;
    private final int pocketY;

    public QuestBlock(Font font, String id, Library library, Moments moments, Consumer<String> openQuest) {
        this.font = font;
        this.id = id;
        this.library = library;
        this.openQuest = openQuest;
        this.moments = moments;
        quest = library.quest(id);
        title = new TextBlock(font, TextBlock.styled(quest.title()).copy().withStyle(style -> style.withBold(true)), Page.TEXT_WIDTH, Ink.ink().text(), false, link -> {
        });
        int y = title.height() + GAP;
        for (Map.Entry<String, Objective> entry : quest.objectives().entrySet()) {
            Row row = row(entry.getKey(), (TrackedObjective) entry.getValue(), y);
            rows.add(row);
            y += row.height + GAP;
        }
        pocketY = y;
        rewards = quest.rewards().values().stream().map(GivenReward.class::cast).toList();
    }

    private Row row(String name, TrackedObjective objective, int y) {
        List<ItemStack> pictures = objective.pictures();
        int textX = pictures.isEmpty() ? 14 : 32;
        List<List<FormattedCharSequence>> labels = objective.label().isPresent() || pictures.isEmpty() || !objective.name().getString().isEmpty()
                ? List.of(split(objective.label().map(TextBlock::styled).orElseGet(objective::name), textX))
                : pictures.stream().map(picture -> split(picture.getHoverName(), textX)).toList();
        int lines = labels.stream().mapToInt(List::size).max().orElse(0) + (objective.status(0).getString().isEmpty() ? 0 : 1);
        List<List<FormattedCharSequence>> perPicture = labels.size() == Math.max(1, pictures.size()) ? labels : pictures.stream().map(picture -> labels.getFirst()).toList();
        return new Row(name, objective, pictures, perPicture, y, textX, Math.max(pictures.isEmpty() ? 0 : 16, lines * TextBlock.LINE_HEIGHT));
    }

    private List<FormattedCharSequence> split(Component text, int x) {
        return font.split(text, Page.TEXT_WIDTH - x);
    }

    private List<Missing> missing() {
        List<Missing> missing = new ArrayList<>();
        int y = title.height() + GAP;
        for (String required : library.requires(id)) {
            if (!ClientLibrary.progress(required).complete()) {
                Quest other = library.quest(required);
                Component name = other == null ? Component.literal(required) : TextBlock.styled(other.title());
                List<FormattedCharSequence> lines = split(Component.translatable("marginalia.first", name), 0);
                missing.add(new Missing(required, lines, y));
                y += lines.size() * TextBlock.LINE_HEIGHT;
            }
        }
        return missing;
    }

    private boolean isLocked(QuestProgress progress) {
        return !progress.complete() && !library.unlocked(id, ClientLibrary::progress);
    }

    @Override
    public int height() {
        int unlocked = rewards.isEmpty() ? pocketY - GAP : Math.max(pocketY + POCKET_HEIGHT, rewardY(rewards.size() - 1) + REWARD_SIZE);
        return Math.max(unlocked, missing().stream().mapToInt(missing -> missing.y + missing.lines.size() * TextBlock.LINE_HEIGHT).max().orElse(0));
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        QuestProgress progress = ClientLibrary.progress(id);
        if (isLocked(progress)) {
            drawLocked(canvas, mouseX, mouseY);
            return;
        }
        title.draw(canvas, mouseX, mouseY);
        rows.forEach(row -> drawRow(canvas, row, progress, mouseX, mouseY));
        if (!rewards.isEmpty()) {
            drawRewards(canvas, progress, mouseX, mouseY);
        }
    }

    private void drawLocked(PageCanvas canvas, int mouseX, int mouseY) {
        int y = 0;
        for (FormattedCharSequence line : font.split(TextBlock.styled(quest.title()), Page.TEXT_WIDTH)) {
            canvas.text(line, 0, y, Ink.ink().faint());
            y += TextBlock.LINE_HEIGHT;
        }
        for (Missing missing : missing()) {
            boolean hovered = missing.isOver(mouseX, mouseY);
            for (int i = 0; i < missing.lines.size(); i++) {
                canvas.text(missing.lines.get(i), 0, missing.y + i * TextBlock.LINE_HEIGHT, hovered ? Ink.ink().link() : Ink.ink().faded());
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
        int boxY = row.pictures.isEmpty() ? row.y - 1 : row.y + 3;
        float ticked = moments.objectiveTick(id, row.name, done);
        done = ticked == 1;
        Marks.box(canvas, 0, boxY);
        Marks.tick(canvas, 0, boxY, ticked);
        if (!row.pictures.isEmpty()) {
            ItemStack shown = row.pictures.get(row.shown());
            canvas.item(shown, Row.PICTURE_X, row.y);
            if (row.isOverPicture(mouseX, mouseY)) {
                canvas.tooltip(shown);
            }
        }
        Component status = row.objective.status(count).copy().withStyle(style -> style.withUnderlined(hovered));
        List<FormattedCharSequence> label = row.labels.get(row.shown());
        for (int i = 0; i < label.size(); i++) {
            canvas.text(label.get(i), row.textX, row.y + i * TextBlock.LINE_HEIGHT, done ? Ink.ink().faded() : hovered && status.getString().isEmpty() ? Ink.ink().link() : Ink.ink().text());
        }
        canvas.text(status.getVisualOrderText(), row.textX, row.statusY(), clickable ? Ink.ink().link() : done ? Ink.ink().done() : Ink.ink().faded());
        if (hovered || opensRecipe) {
            canvas.handCursor();
        }
    }

    private void drawRewards(PageCanvas canvas, QuestProgress progress, int mouseX, int mouseY) {
        boolean claimable = progress.canClaim(quest);
        long broken = moments.brokenFor(id, progress.complete() && !claimable);
        long pressed = moments.pressedFor(id);
        boolean hovered = claimable && pressed < 0 && isOverPocket(mouseX, mouseY);
        canvas.sprite(broken >= POCKET_OPENS ? POCKET_OPEN : hovered ? POCKET_HOVERED : POCKET, 0, pocketY, POCKET_WIDTH, POCKET_HEIGHT);
        if (hovered) {
            canvas.handCursor();
            canvas.tooltip(Component.translatable("marginalia.claim"));
        }
        for (int i = 0; i < rewards.size(); i++) {
            drawReward(canvas, i, broken - POCKET_OPENS - (long) Math.min(i, FLYING_ALONE) * BETWEEN_REWARDS, mouseX, mouseY);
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

    private static int rewardX(int index) {
        return REWARD_X + index % REWARDS_ACROSS * REWARD_SPACING;
    }

    private int rewardY(int index) {
        return pocketY + REWARD_Y + index / REWARDS_ACROSS * REWARD_SPACING;
    }

    private void drawReward(PageCanvas canvas, int index, long flown, int mouseX, int mouseY) {
        int x = rewardX(index);
        int y = rewardY(index);
        GivenReward reward = rewards.get(index);
        ItemStack picture = reward.picture();
        canvas.item(picture, x, y);
        if (flown < FLIGHT) {
            canvas.sprite(VEIL, x, y, REWARD_SIZE, REWARD_SIZE);
        } else {
            canvas.count(picture, x, y);
        }
        if (flown >= 0 && flown < FLIGHT) {
            float eased = 1 - (float) Math.pow(1 - (float) flown / FLIGHT, 3);
            int startX = (POCKET_WIDTH - REWARD_SIZE) / 2;
            int startY = pocketY + REWARD_Y;
            canvas.push();
            canvas.move(startX + (x - startX) * eased, startY + (y - startY) * eased - 10 * (float) Math.sin(Math.PI * eased));
            canvas.item(picture, 0, 0);
            canvas.pop();
        }
        if (moments.brokePast(id, POCKET_OPENS + FLIGHT + (long) index * BETWEEN_REWARDS)) {
            BookSounds.rewardLands(index);
        }
        if (isOver(mouseX, mouseY, x, y, REWARD_SIZE, REWARD_SIZE)) {
            reward.describe().ifPresentOrElse(canvas::tooltip, () -> canvas.tooltip(picture));
            if (reward.describe().isEmpty() && RecipeViewer.isThere()) {
                canvas.handCursor();
            }
        }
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
                Services.NETWORK.toServer(new ClickPayload(id, row.name));
                return true;
            }
        }
        if (!rewards.isEmpty() && progress.canClaim(quest) && moments.pressedFor(id) < 0 && isOverPocket(mouseX, mouseY)) {
            moments.press(id);
            Services.NETWORK.toServer(new ClaimPayload(id));
            return true;
        }
        return false;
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
        for (int i = 0; i < rewards.size(); i++) {
            if (rewards.get(i).describe().isEmpty() && isOver(mouseX, mouseY, rewardX(i), rewardY(i), REWARD_SIZE, REWARD_SIZE)) {
                return rewards.get(i).picture();
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean isOver(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
