package com.mervyn.marginalia.recipe;

import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import net.minecraft.world.item.ItemStack;

class ReiViewer implements RecipeViewer.Provider {

    @Override
    public void show(ItemStack stack, boolean uses) {
        EntryStack<ItemStack> entry = EntryStack.of(VanillaEntryTypes.ITEM, stack);
        ViewSearchBuilder search = ViewSearchBuilder.builder();
        (uses ? search.addUsagesFor(entry) : search.addRecipesFor(entry)).open();
    }
}
