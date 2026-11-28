package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Widget;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

public class ImageBlock implements Block {

    private final Identifier texture;
    private final int width;
    private final int height;
    private final TextBlock caption;

    public ImageBlock(Font font, Widget.Image image) {
        texture = Identifier.parse(image.texture());
        width = image.width();
        height = image.height();
        caption = image.caption()
                .map(line -> new TextBlock(font, TextBlock.styled(line).copy().withStyle(Style.EMPTY.withItalic(true)), Page.TEXT_WIDTH, Ink.FADED, true, link -> {
                }))
                .orElse(null);
    }

    @Override
    public int height() {
        return caption == null ? height : height + 3 + caption.height();
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        canvas.picture(texture, (Page.TEXT_WIDTH - width) / 2, 0, width, height);
        if (caption != null) {
            canvas.push();
            canvas.move(0, height + 3);
            caption.draw(canvas, mouseX, mouseY - height - 3);
            canvas.pop();
        }
    }
}
