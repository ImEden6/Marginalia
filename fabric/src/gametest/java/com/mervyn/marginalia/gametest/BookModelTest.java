package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.item.JournalItem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

import java.util.function.Function;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;

public class BookModelTest implements FabricClientGameTest {

    private static final String NOTED = """
            "marginalia:book_id":"fieldnotes:journal","marginalia:annotations":{ribbons:{red:"#",yellow:"#",cyan:"#",black:"#"},notes:[\
            {id:1,writer:"a",name:"A",colour:"yellow",text:"",page:"#",right:true,at:[90,10]},{id:2,writer:"a",name:"A",colour:"pink",text:"",page:"#",right:true,at:[90,70]},\
            {id:3,writer:"a",name:"A",colour:"green",text:"",page:"#",right:false,at:[0,40]},{id:4,writer:"a",name:"A",colour:"blue",text:"",page:"#",right:false,at:[0,130]}]}""";

    private ClientGameTestContext context;
    private TestSingleplayerContext game;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            this.game = game;
            context.runOnClient(minecraft -> minecraft.options.fov().set(40));
            run("time set noon");
            run("clear @a");
            run("marginalia give @a fieldnotes:journal");
            run("marginalia complete @a fieldnotes:journal/first_steps#gather_logs");
            context.waitFor(minecraft -> JournalItem.wear(minecraft.player.getMainHandItem()) > 0);
            run("marginalia reset @a fieldnotes:journal/first_steps#gather_logs");
            context.waitTicks(30);
            check("wear never goes back", onPlayer(player -> JournalItem.wear(player.getMainHandItem()) > 0));

            pictures();
        }
    }

    private void pictures() {
        run("fill -4 -60 6 4 -57 6 smooth_stone");
        int[] wear = {0, 50, 100};
        for (int i = 0; i < wear.length; i++) {
            String journal = "{id:\"marginalia:journal\",components:{\"marginalia:wear\":" + wear[i] + "," + NOTED + "}}";
            run("summon item_frame " + (1 - i) + " -58 5 {block_pos:[I;" + (1 - i) + ",-58,5],Facing:2b,Item:" + journal + "}");
            run("summon item " + (1.5 - i) + " -60 4.5 {PickupDelay:32767,Age:-32768,Item:" + journal + "}");
        }
        run("tp @a 0.5 -60 1.8 0 -16");
        context.runOnClient(minecraft -> minecraft.getToastManager().clear());
        run("clear @a");
        context.waitTicks(15);
        context.takeScreenshot("book_framed");
        run("tp @a 0.5 -60 1.2 0 28");
        context.waitTicks(5);
        context.takeScreenshot("book_dropped");
        context.runOnClient(minecraft -> minecraft.options.fov().set(45));
        run("item replace entity @a weapon.mainhand with marginalia:journal[" + NOTED.replace("\"marginalia:book_id\":", "marginalia:book_id=").replace("\"marginalia:annotations\":", "marginalia:annotations=") + ",marginalia:wear=50]");
        run("tp @a 0.5 -60 -8.5 0 0");
        context.waitTicks(20);
        context.takeScreenshot("book_in_hand");
        look(CameraType.THIRD_PERSON_FRONT, "book_carried");
        look(CameraType.THIRD_PERSON_BACK, "book_carried_back");

        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.getInput().holdKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.waitFor(minecraft -> minecraft.getSingleplayerServer().getPlayerList().getPlayers().getFirst().isUsingItem());
        context.runOnClient(minecraft -> minecraft.options.hideGui = true);
        context.setScreen(() -> null);
        check("closing the screen closes the book", context.computeOnClient(minecraft -> !minecraft.player.isUsingItem()));
        context.waitFor(minecraft -> !minecraft.getSingleplayerServer().getPlayerList().getPlayers().getFirst().isUsingItem());
        context.waitTicks(3);
        context.runOnClient(minecraft -> {
            minecraft.player.startUsingItem(InteractionHand.MAIN_HAND);
            minecraft.options.keyUse.setDown(true);
        });
        context.waitTicks(1);
        look(CameraType.THIRD_PERSON_FRONT, "book_reading_front");
        look(CameraType.THIRD_PERSON_BACK, "book_reading_back");
        look(CameraType.FIRST_PERSON, "book_reading_own");
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitFor(minecraft -> !minecraft.player.isUsingItem());
        context.runOnClient(minecraft -> minecraft.options.hideGui = false);
    }

    private void look(CameraType camera, String name) {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        context.waitTicks(8);
        context.takeScreenshot(name);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private void run(String command) {
        game.getServer().runCommand(command);
    }

    private <T> T onPlayer(Function<ServerPlayer, T> question) {
        return game.getServer().computeOnServer(server -> question.apply(server.getPlayerList().getPlayers().getFirst()));
    }
}
