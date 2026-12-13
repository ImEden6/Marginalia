package com.mervyn.marginalia.command;

import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.quest.LocationObjective;
import com.mervyn.marginalia.quest.Pockets;
import com.mervyn.marginalia.quest.QuestEvents;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;

public class JournalCommand {

    private static final DynamicCommandExceptionType NO_BOOK = new DynamicCommandExceptionType(id -> Component.translatableEscape("marginalia.unknown_book", id));
    private static final DynamicCommandExceptionType NO_QUEST = new DynamicCommandExceptionType(id -> Component.translatableEscape("marginalia.unknown_quest", id));

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("marginalia")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give").then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("book", IdentifierArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(BookFiles.loaded().library().books().keySet(), builder))
                                .executes(JournalCommand::give))))
                .then(Commands.literal("complete").then(Commands.argument("players", EntityArgument.players())
                        .then(quest().executes(context -> change(context, QuestEvents::finish, "marginalia.command.complete")))))
                .then(Commands.literal("reset").then(Commands.argument("players", EntityArgument.players())
                        .then(quest().executes(context -> change(context, QuestEvents::forget, "marginalia.command.reset")))))
                .then(Commands.literal("check").executes(JournalCommand::check)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> quest() {
        return Commands.argument("quest", StringArgumentType.greedyString())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(BookFiles.loaded().library().questIds(), builder));
    }

    private static int give(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String book = IdentifierArgument.getId(context, "book").toString();
        if (!BookFiles.loaded().library().books().containsKey(book)) {
            throw NO_BOOK.create(book);
        }
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        players.forEach(player -> Pockets.give(player, JournalItem.of(book)));
        context.getSource().sendSuccess(() -> Component.translatable("marginalia.command.give", book, players.size()), true);
        return players.size();
    }

    private static int change(CommandContext<CommandSourceStack> context, BiConsumer<ServerPlayer, String> change, String message) throws CommandSyntaxException {
        String quest = StringArgumentType.getString(context, "quest");
        Library library = BookFiles.loaded().library();
        if (library.quest(quest) == null) {
            throw NO_QUEST.create(quest);
        }
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        players.forEach(player -> change.accept(player, quest));
        context.getSource().sendSuccess(() -> Component.translatable(message, quest, players.size()), true);
        return players.size();
    }

    private static int check(CommandContext<CommandSourceStack> context) {
        List<String> problems = new ArrayList<>(BookFiles.loaded().problems());
        problems.addAll(LocationObjective.problems(BookFiles.loaded().library(), context.getSource().getServer()));
        problems.forEach(problem -> context.getSource().sendFailure(Component.literal(problem)));
        if (problems.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.translatable("marginalia.command.no_problems"), false);
        }
        return problems.size();
    }
}
