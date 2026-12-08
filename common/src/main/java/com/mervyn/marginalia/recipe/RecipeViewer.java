package com.mervyn.marginalia.recipe;

import com.mervyn.marginalia.platform.Services;
import net.minecraft.world.item.ItemStack;

public class RecipeViewer {

    interface Provider {

        void show(ItemStack stack, boolean uses);
    }

    private static final String REI = "roughlyenoughitems";

    private static Provider provider;

    public static void find() {
        if (Services.PLATFORM.isModLoaded(REI)) {
            provider = new ReiViewer();
        }
    }

    static void use(Provider found) {
        provider = found;
        if (found == null) {
            find();
        }
    }

    public static boolean isThere() {
        return provider != null;
    }

    public static void show(ItemStack stack, boolean uses) {
        provider.show(stack, uses);
    }
}
