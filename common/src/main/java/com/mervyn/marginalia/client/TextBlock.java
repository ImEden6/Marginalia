package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Markup;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class TextBlock implements Block {

    public static final int LINE_HEIGHT = 10;

    private record Link(int line, float left, float right, String target) {

        boolean contains(int x, int y) {
            return x >= left && x < right && y >= line * LINE_HEIGHT - 1 && y < (line + 1) * LINE_HEIGHT - 1;
        }
    }

    private final Font font;
    private final List<FormattedCharSequence> lines;
    private final List<Link> links = new ArrayList<>();
    private final int colour;
    private final boolean centred;
    private final Consumer<String> follow;

    public TextBlock(Font font, Component text, int width, int colour, boolean centred, Consumer<String> follow) {
        this.font = font;
        this.lines = font.split(text, width);
        this.colour = colour;
        this.centred = centred;
        this.follow = follow;
        for (int i = 0; i < lines.size(); i++) {
            findLinks(i);
        }
    }

    public static String plain(Line line) {
        return line.translate() ? Language.getInstance().getOrDefault(line.text()) : line.text();
    }

    public static Component styled(Line line) {
        MutableComponent text = Component.empty();
        for (Markup.Run run : Markup.parse(plain(line))) {
            Style style = Style.EMPTY;
            if (run.bold()) {
                style = style.withBold(true);
            }
            if (run.italic()) {
                style = style.withItalic(true);
            }
            if (!run.link().isEmpty()) {
                style = style.withColor(Ink.ink().link()).withUnderlined(true).withInsertion(run.link());
            }
            text.append(Component.literal(run.text()).withStyle(style));
        }
        return text;
    }

    public static FormattedCharSequence shortened(Font font, Component text, int width) {
        if (font.width(text) <= width) {
            return text.getVisualOrderText();
        }
        return Language.getInstance().getVisualOrder(FormattedText.composite(font.substrByWidth(text, width - font.width(CommonComponents.ELLIPSIS)), CommonComponents.ELLIPSIS));
    }

    private void findLinks(int line) {
        float[] x = {left(line)};
        lines.get(line).accept((position, style, codepoint) -> {
            float start = x[0];
            x[0] += font.getSplitter().stringWidth(FormattedCharSequence.codepoint(codepoint, style));
            if (style.getInsertion() != null) {
                Link last = links.isEmpty() ? null : links.getLast();
                if (last != null && last.line == line && last.right == start && last.target.equals(style.getInsertion())) {
                    links.removeLast();
                    start = last.left;
                }
                links.add(new Link(line, start, x[0], style.getInsertion()));
            }
            return true;
        });
    }

    private int left(int line) {
        return centred ? (Page.TEXT_WIDTH - font.width(lines.get(line))) / 2 : 0;
    }

    public int shownWidth() {
        return lines.stream().mapToInt(font::width).max().orElse(0);
    }

    @Override
    public int height() {
        return lines.size() * LINE_HEIGHT - 1;
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        for (int i = 0; i < lines.size(); i++) {
            canvas.text(lines.get(i), left(i), i * LINE_HEIGHT, colour);
        }
        if (links.stream().anyMatch(link -> link.contains(mouseX, mouseY))) {
            canvas.handCursor();
        }
    }

    @Override
    public boolean click(int mouseX, int mouseY) {
        for (Link link : links) {
            if (link.contains(mouseX, mouseY)) {
                follow.accept(link.target);
                return true;
            }
        }
        return false;
    }
}
