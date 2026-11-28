package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Objective;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.network.ClaimPayload;
import com.mervyn.marginalia.network.HandInPayload;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.quest.ItemObjective;
import com.mervyn.marginalia.quest.ItemReward;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

public class QuestBlock implements Block {

    private static final Identifier BOX = Constants.id("book/box");
    private static final Identifier TICK = Constants.id("book/tick");
    private static final Identifier ENVELOPE = Constants.id("book/envelope");
    private static final Identifier ENVELOPE_HOVERED = Constants.id("book/envelope_hovered");
    private static final Identifier ENVELOPE_OPEN = Constants.id("book/envelope_open");
    private static final int ROW = 20;
    private static final int ENVELOPE_WIDTH = 28;
    private static final int ENVELOPE_HEIGHT = 20;
    private static final int EXAMPLE_MILLIS = 1200;

    private record Row(String name, ItemObjective objective, List<ItemStack> examples) {

        ItemStack shown() {
            return examples.isEmpty() ? ItemStack.EMPTY : examples.get((int) (Util.getMillis() / EXAMPLE_MILLIS % examples.size()));
        }
    }

    private final Font font;
    private final String id;
    private final Quest quest;
    private final TextBlock title;
    private final List<Row> rows;
    private final List<ItemStack> rewards;

    public QuestBlock(Font font, String id, Quest quest) {
        this.font = font;
        this.id = id;
        this.quest = quest;
        title = new TextBlock(font, TextBlock.styled(quest.title()).copy().withStyle(style -> style.withBold(true)), Page.TEXT_WIDTH, Ink.DARK, false, link -> {
        });
        rows = quest.objectives().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof ItemObjective)
                .map(QuestBlock::row)
                .toList();
        rewards = quest.rewards().values().stream()
                .filter(ItemReward.class::isInstance)
                .map(reward -> new ItemStack(((ItemReward) reward).item(), ((ItemReward) reward).count()))
                .toList();
    }

    private static Row row(Map.Entry<String, Objective> entry) {
        ItemObjective objective = (ItemObjective) entry.getValue();
        return new Row(entry.getKey(), objective, objective.examples());
    }

    @Override
    public int height() {
        return envelopeY() + (rewards.isEmpty() ? 0 : ENVELOPE_HEIGHT);
    }

    private int rowY(int row) {
        return title.height() + 4 + row * ROW;
    }

    private int envelopeY() {
        return rowY(rows.size()) + 4;
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        QuestProgress progress = ClientLibrary.progress(id);
        title.draw(canvas, mouseX, mouseY);
        for (int i = 0; i < rows.size(); i++) {
            drawRow(canvas, rows.get(i), rowY(i), progress, mouseX, mouseY);
        }
        if (!rewards.isEmpty()) {
            drawRewards(canvas, progress, mouseX, mouseY);
        }
    }

    private void drawRow(PageCanvas canvas, Row row, int y, QuestProgress progress, int mouseX, int mouseY) {
        int wanted = row.objective.count();
        int count = progress.complete() ? wanted : Math.min(progress.count(row.name), wanted);
        canvas.sprite(BOX, 0, y + 4, 9, 9);
        if (count >= wanted) {
            canvas.sprite(TICK, 0, y + 1, 12, 12);
        }
        ItemStack shown = row.shown();
        canvas.item(shown, 13, y);
        Component label = row.objective.label().map(TextBlock::styled).orElseGet(shown::getHoverName);
        List<FormattedCharSequence> name = font.split(label, Page.TEXT_WIDTH - 32);
        if (!name.isEmpty()) {
            canvas.text(name.getFirst(), 32, y, count >= wanted ? Ink.FADED : Ink.DARK);
        }
        boolean canHandIn = canHandIn(row, progress);
        boolean hovered = isOver(mouseX, mouseY, 32, y + 9, Page.TEXT_WIDTH - 32, 10);
        Component status = canHandIn
                ? Component.translatable("marginalia.hand_in", count, wanted).withStyle(style -> style.withUnderlined(hovered))
                : Component.literal(count + " / " + wanted);
        canvas.text(status.getVisualOrderText(), 32, y + 10, canHandIn ? Ink.LINK : count >= wanted ? Ink.GREEN : Ink.FADED);
        if (canHandIn && hovered) {
            canvas.handCursor();
        }
        if (!shown.isEmpty() && isOver(mouseX, mouseY, 13, y, 16, 16)) {
            canvas.tooltip(shown);
        }
    }

    private void drawRewards(PageCanvas canvas, QuestProgress progress, int mouseX, int mouseY) {
        int y = envelopeY();
        boolean claimable = progress.canClaim(quest);
        boolean opened = progress.complete() && !claimable;
        boolean hovered = isOver(mouseX, mouseY, 0, y, ENVELOPE_WIDTH, ENVELOPE_HEIGHT);
        canvas.sprite(opened ? ENVELOPE_OPEN : claimable && hovered ? ENVELOPE_HOVERED : ENVELOPE, 0, y, ENVELOPE_WIDTH, ENVELOPE_HEIGHT);
        if (claimable && hovered) {
            canvas.handCursor();
            canvas.tooltip(Component.translatable("marginalia.claim"));
        }
        for (int i = 0; i < rewards.size(); i++) {
            int x = ENVELOPE_WIDTH + 5 + i * 18;
            canvas.item(rewards.get(i), x, y + 2);
            canvas.count(rewards.get(i), x, y + 2);
            if (isOver(mouseX, mouseY, x, y + 2, 16, 16)) {
                canvas.tooltip(rewards.get(i));
            }
        }
    }

    private static boolean canHandIn(Row row, QuestProgress progress) {
        return row.objective.consume() && !progress.complete() && progress.count(row.name) < row.objective.count();
    }

    @Override
    public boolean click(int mouseX, int mouseY) {
        QuestProgress progress = ClientLibrary.progress(id);
        for (int i = 0; i < rows.size(); i++) {
            if (canHandIn(rows.get(i), progress) && isOver(mouseX, mouseY, 32, rowY(i) + 9, Page.TEXT_WIDTH - 32, 10)) {
                Services.NETWORK.toServer(new HandInPayload(id, rows.get(i).name));
                return true;
            }
        }
        if (progress.canClaim(quest) && isOver(mouseX, mouseY, 0, envelopeY(), ENVELOPE_WIDTH, ENVELOPE_HEIGHT)) {
            Services.NETWORK.toServer(new ClaimPayload(id));
            return true;
        }
        return false;
    }

    private static boolean isOver(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
