package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.item.ModItems;
import com.mervyn.marginalia.network.ClaimPayload;
import com.mervyn.marginalia.platform.Services;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;
import static com.mervyn.marginalia.gametest.BookScreenTest.hover;

public class QuestTypesTest implements FabricClientGameTest {

    private static final String STRETCH = "fieldnotes:journal/out_and_about#stretch";
    private static final String HIGH_GROUND = "fieldnotes:journal/out_and_about#high_ground";

    private ClientGameTestContext context;
    private TestServerContext server;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            server = game.getServer();
            check("nothing in the sample book is broken", server.computeOnServer(running -> BookFiles.loaded().problems().isEmpty()));
            context.waitTicks(30);
            check("the journal arrives on first join", onPlayer(JournalItem::isCarriedBy));
            server.runCommand("clear @a");
            context.waitTicks(30);
            check("it only arrives once", onPlayer(player -> !JournalItem.isCarriedBy(player)));
            server.runCommand("marginalia give @a fieldnotes:journal");
            context.waitTicks(10);
            check("the command gives one", onPlayer(JournalItem::isCarriedBy));

            check("a book and a feather make a journal", server.computeOnServer(running -> running.getRecipeManager()
                    .getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(Items.FEATHER))), running.overworld())
                    .filter(recipe -> recipe.value().assemble(CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(Items.FEATHER)))).is(ModItems.JOURNAL.get()))
                    .isPresent()));

            server.runOnServer(running -> player(running).awardStat(Stats.CUSTOM.get(Stats.WALK_ONE_CM), 12300));
            context.waitFor(minecraft -> ClientLibrary.progress(STRETCH).count("walk") >= 12300);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.getInput().pressKey(InputConstants.KEY_HOME);
            context.waitTicks(15);
            context.takeScreenshot("types_index");
            for (int i = 0; i < 4; i++) {
                context.getInput().pressKey(InputConstants.KEY_RIGHT);
                context.waitTicks(8);
            }
            context.waitTicks(10);
            context.takeScreenshot("types_locked");

            server.runCommand("advancement grant @a only minecraft:story/mine_stone");
            context.waitTicks(30);
            check("a locked quest does not move", context.computeOnClient(minecraft -> ClientLibrary.progress(HIGH_GROUND).counts().isEmpty()));

            hover(context, 60, 90);
            context.waitTicks(3);
            context.takeScreenshot("types_checkmark_hovered");
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(minecraft -> ClientLibrary.progress(STRETCH).count("note") == 1);
            server.runOnServer(running -> player(running).awardStat(Stats.CUSTOM.get(Stats.WALK_ONE_CM), 40000));
            context.waitFor(minecraft -> ClientLibrary.progress(STRETCH).complete());
            context.waitFor(minecraft -> ClientLibrary.progress(HIGH_GROUND).count("stone") == 1);
            check("not above the clouds yet", context.computeOnClient(minecraft -> ClientLibrary.progress(HIGH_GROUND).count("climb") == 0));
            hover(context, 284, 100);
            context.waitTicks(10);
            context.takeScreenshot("types_unlocked");

            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a ~ 200 ~");
            context.waitFor(minecraft -> ClientLibrary.progress(HIGH_GROUND).complete());
            int before = server.computeOnServer(running -> player(running).totalExperience);
            context.runOnClient(minecraft -> {
                Services.NETWORK.toServer(new ClaimPayload(STRETCH, Map.of()));
                Services.NETWORK.toServer(new ClaimPayload(HIGH_GROUND, Map.of()));
                Services.NETWORK.toServer(new ClaimPayload(HIGH_GROUND, Map.of()));
            });
            context.waitFor(minecraft -> !ClientLibrary.progress(HIGH_GROUND).claimed().isEmpty());
            context.waitTicks(5);
            check("experience arrived once", onPlayer(player -> player.totalExperience == before + 40));
            check("the command ran as the player", onPlayer(player -> player.hasEffect(MobEffects.NIGHT_VISION)));
            check("the loot arrived", onPlayer(player -> player.getInventory().getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty()).count() > 1));
            context.takeScreenshot("types_claimed");

            server.runCommand("marginalia reset @a " + STRETCH);
            context.waitFor(minecraft -> !ClientLibrary.progress(STRETCH).complete());
            context.waitTicks(30);
            check("a reset statistic starts over", context.computeOnClient(minecraft -> ClientLibrary.progress(STRETCH).count("walk") < 1000));
            server.runCommand("marginalia complete @a " + STRETCH);
            context.waitFor(minecraft -> ClientLibrary.progress(STRETCH).complete());
            context.setScreen(() -> null);
        }
    }

    private static ServerPlayer player(MinecraftServer running) {
        return running.getPlayerList().getPlayers().getFirst();
    }

    private boolean onPlayer(Predicate<ServerPlayer> test) {
        return server.computeOnServer(running -> test.test(player(running)));
    }
}
