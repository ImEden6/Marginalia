package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.Widget;
import com.mervyn.marginalia.recipe.RecipeViewer;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public class SketchBlock extends ImageBlock {

    private final LiveSketch sketch;
    private final ItemStack item;

    public SketchBlock(Font font, Widget.Sketch widget, Moments moments, String questId, Quest quest) {
        this(font, widget, LiveSketch.of(widget), moments, questId, quest);
    }

    private SketchBlock(Font font, Widget.Sketch widget, LiveSketch sketch, Moments moments, String questId, Quest quest) {
        super(font, new Widget.Image(sketch.pencilled().toString(), Optional.of(sketch.coloured().toString()), widget.quest(), widget.taped(), widget.width(), widget.height(), widget.caption(), widget.at()),
                moments, questId, quest);
        this.sketch = sketch;
        item = widget.subject() == Widget.Subject.ITEM ? new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(widget.id()))) : ItemStack.EMPTY;
    }

    @Override
    protected boolean isReady() {
        return sketch.isReady();
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        super.draw(canvas, mouseX, mouseY);
        if (!itemAt(mouseX, mouseY).isEmpty()) {
            canvas.tooltip(item);
            if (RecipeViewer.isThere()) {
                canvas.handCursor();
            }
        }
    }

    @Override
    public ItemStack itemAt(int mouseX, int mouseY) {
        return isOverPicture(mouseX, mouseY) ? item : ItemStack.EMPTY;
    }
}
