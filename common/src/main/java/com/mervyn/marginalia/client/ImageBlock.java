package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.Widget;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

public class ImageBlock implements Block {

    private static final Identifier SCRAP = Constants.id("book/scrap");
    private static final Identifier TAPE_LEFT = Constants.id("book/tape_left");
    private static final Identifier TAPE_RIGHT = Constants.id("book/tape_right");
    private static final int SIDE = 7;
    private static final int TOP = 5;
    private static final int BOTTOM = 4;
    private static final int BAND = 6;

    private final Identifier texture;
    private final Identifier coloured;
    private final int width;
    private final int height;
    private final boolean taped;
    private final int top;
    private final TextBlock caption;
    private final Moments moments;
    private final String questId;
    private final Quest quest;

    public ImageBlock(Font font, Widget.Image image, Moments moments, String questId, Quest quest) {
        texture = Identifier.parse(image.texture());
        coloured = image.coloured().map(Identifier::parse).orElse(null);
        width = image.width();
        height = image.height();
        taped = image.taped();
        top = taped ? TOP : 0;
        caption = image.caption()
                .map(line -> new TextBlock(font, TextBlock.styled(line).copy().withStyle(Style.EMPTY.withItalic(true)), Page.TEXT_WIDTH, Ink.ink().faded(), true, link -> {
                }))
                .orElse(null);
        this.moments = moments;
        this.questId = questId;
        this.quest = quest;
    }

    private int paper() {
        return Math.max(width, caption == null ? 0 : caption.shownWidth());
    }

    @Override
    public int left() {
        return (Page.TEXT_WIDTH - width()) / 2;
    }

    @Override
    public int width() {
        return paper() + (taped ? 2 * SIDE : 0);
    }

    private int captionY() {
        return top + height + 3;
    }

    @Override
    public int height() {
        return (caption == null ? top + height : captionY() + caption.height()) + (taped ? BOTTOM : 0);
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        int x = (Page.TEXT_WIDTH - width) / 2;
        if (taped) {
            canvas.sprite(SCRAP, left(), 0, width(), height());
            canvas.sprite(TAPE_LEFT, left() - 6, -4, 24, 10);
            canvas.sprite(TAPE_RIGHT, left() + width() - 18, -4, 24, 10);
        }
        if (isReady()) {
            canvas.picture(texture, x, top, width, height);
        }
        if (coloured != null && isReady()) {
            drawColour(canvas, x, quest == null ? 1 : moments.colour(questId, ClientLibrary.progress(questId).fraction(quest)));
        }
        if (caption != null) {
            canvas.push();
            canvas.move(0, captionY());
            caption.draw(canvas, mouseX, mouseY - captionY());
            canvas.pop();
        }
    }

    protected boolean isReady() {
        return true;
    }

    protected boolean isOverPicture(int mouseX, int mouseY) {
        int x = (Page.TEXT_WIDTH - width) / 2;
        return mouseX >= x && mouseX < x + width && mouseY >= top && mouseY < top + height;
    }

    private void drawColour(PageCanvas canvas, int x, float reached) {
        int bands = Math.ceilDiv(height, BAND);
        for (int i = 0; i < bands; i++) {
            int across = Math.round(Math.clamp(reached * (bands + 1) - i, 0, 2) / 2 * (width + 3));
            for (int half = 0; half < 2; half++) {
                int from = i * BAND + half * BAND / 2;
                int to = Math.min(height, from + BAND / 2);
                int reach = Math.clamp(across - 3 * half, 0, width);
                boolean leftwards = i % 2 == 1;
                canvas.picture(coloured, x, top, width, height, leftwards ? width - reach : 0, from, leftwards ? width : reach, to);
            }
        }
    }
}
