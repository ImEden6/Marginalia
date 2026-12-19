package com.mervyn.marginalia.command;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.editor.BookSaver;
import com.mervyn.marginalia.ftb.FtbImporter;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.quest.LocationObjective;
import com.mervyn.marginalia.quest.Pockets;
import com.mervyn.marginalia.quest.QuestEvents;
import com.mervyn.marginalia.team.ServerConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;

public class JournalCommand {

    private static final DynamicCommandExceptionType NO_BOOK = new DynamicCommandExceptionType(id -> Component.translatableEscape("marginalia.unknown_book", id));
    private static final DynamicCommandExceptionType NO_QUEST = new DynamicCommandExceptionType(id -> Component.translatableEscape("marginalia.unknown_quest", id));

    private static final DynamicCommandExceptionType BOOK_EXISTS = new DynamicCommandExceptionType(id -> Component.translatableEscape("marginalia.command.book_exists", id));
    private static final DynamicCommandExceptionType NO_NAMESPACE = new DynamicCommandExceptionType(name -> Component.translatableEscape("marginalia.command.no_namespace", name));
    private static final DynamicCommandExceptionType NO_QUESTS = new DynamicCommandExceptionType(folder -> Component.translatableEscape("marginalia.command.no_quests", folder));
    private static final DynamicCommandExceptionType FOLDER_EXISTS = new DynamicCommandExceptionType(folder -> Component.translatableEscape("marginalia.command.folder_exists", folder));
    private static final DynamicCommandExceptionType NOT_CREATED = new DynamicCommandExceptionType(reason -> Component.translatableEscape("marginalia.edit.not_saved", reason));
    private static final SimpleCommandExceptionType NO_EDITING = new SimpleCommandExceptionType(Component.translatable("marginalia.command.no_editing"));

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("marginalia")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give").then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("book", IdentifierArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(BookFiles.loaded().library().books().keySet(), builder))
                                .executes(JournalCommand::give))))
                .then(Commands.literal("create").then(Commands.argument("book", IdentifierArgument.id()).executes(JournalCommand::create)))
                .then(Commands.literal("import").then(Commands.argument("book", IdentifierArgument.id()).executes(JournalCommand::importQuests)))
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

    private static Identifier newBook(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Identifier book = IdentifierArgument.getId(context, "book");
        if (!ServerConfig.allowsEditing(context.getSource().getServer().isDedicatedServer())) {
            throw NO_EDITING.create();
        }
        if (book.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) {
            throw NO_NAMESPACE.create(book.getPath());
        }
        if (BookFiles.loaded().source(FileKind.BOOK, book.toString()) != null) {
            throw BOOK_EXISTS.create(book);
        }
        return book;
    }

    private static int importQuests(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Identifier book = newBook(context);
        CommandSourceStack source = context.getSource();
        Path pack = FtbImporter.target(source.getServer(), book);
        if (!Files.isDirectory(FtbImporter.source())) {
            throw NO_QUESTS.create(FtbImporter.source().toAbsolutePath().normalize());
        }
        if (Files.exists(pack)) {
            throw FOLDER_EXISTS.create(pack.getFileName());
        }
        source.sendSuccess(() -> Component.translatable("marginalia.command.importing"), false);
        FtbImporter.run(source.getServer(), book).whenCompleteAsync((done, error) -> {
            if (error != null) {
                Constants.LOG.error("Could not import the FTB quests", error);
                source.sendFailure(Component.translatable("marginalia.command.not_imported", String.valueOf(error.getCause() == null ? error.getMessage() : error.getCause().getMessage())));
                return;
            }
            source.sendSuccess(() -> Component.translatable("marginalia.command.import", done.chapters(), done.quests(), book.toString()), true);
            if (done.losses() > 0) {
                source.sendSuccess(() -> Component.translatable("marginalia.command.import.losses", done.losses(), done.report()), false);
            }
            if (source.getPlayer() != null) {
                Pockets.give(source.getPlayer(), JournalItem.of(book.toString()));
            }
        }, source.getServer());
        return 1;
    }

    private static int create(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String book = newBook(context).toString();
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        try {
            BookSaver.create(server, book).whenComplete((nothing, error) -> {
                if (error != null) {
                    source.sendFailure(Component.translatable("marginalia.edit.not_saved", String.valueOf(error.getMessage())));
                    return;
                }
                source.sendSuccess(() -> Component.translatable("marginalia.command.create", book), true);
                if (source.getPlayer() != null) {
                    Pockets.give(source.getPlayer(), JournalItem.of(book));
                }
            });
        } catch (IOException | IllegalArgumentException e) {
            throw NOT_CREATED.create(String.valueOf(e.getMessage()));
        }
        return 1;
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
