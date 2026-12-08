package com.mervyn.marginalia.recipe;

import com.mervyn.marginalia.Constants;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

import java.util.List;

@JeiPlugin
public class JeiViewer implements IModPlugin {

    @Override
    public Identifier getPluginUid() {
        return Constants.id("journal");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        IFocusFactory focuses = runtime.getJeiHelpers().getFocusFactory();
        RecipeViewer.use((stack, uses) -> runtime.getRecipesGui().show(uses
                ? List.of(focuses.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, stack), focuses.createFocus(RecipeIngredientRole.CRAFTING_STATION, VanillaTypes.ITEM_STACK, stack))
                : List.of(focuses.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, stack))));
    }

    @Override
    public void onRuntimeUnavailable() {
        RecipeViewer.use(null);
    }
}
