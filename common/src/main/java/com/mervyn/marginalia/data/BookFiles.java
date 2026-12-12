package com.mervyn.marginalia.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Library;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

public class BookFiles extends SimplePreparableReloadListener<BookFiles.Loaded> {

    public static final Identifier ID = Constants.id("books");
    private static final String CHAPTERS = "marginalia/chapter";
    public static final int MAX_LENGTH = 300_000;

    public record Loaded(Library library, Map<String, String> books, Map<String, String> chapters, List<String> problems) {
    }

    private static volatile Loaded loaded = new Loaded(Library.EMPTY, Map.of(), Map.of(), List.of());

    public static Loaded loaded() {
        return loaded;
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(manager);
    }

    private static Loaded read(ResourceManager manager) {
        List<String> problems = new ArrayList<>();
        Map<String, String> books = new TreeMap<>();
        Map<String, String> chapters = new TreeMap<>();
        Library library = new Library(
                read(manager, "marginalia/book", BookCodecs::book, books, problems),
                read(manager, CHAPTERS, BookCodecs::chapter, chapters, problems));
        problems.addAll(library.problems());
        return new Loaded(library, books, chapters, problems);
    }

    @Override
    protected void apply(Loaded loaded, ResourceManager manager, ProfilerFiller profiler) {
        use(loaded);
    }

    public static void readAgain(ResourceManager manager) {
        use(read(manager));
    }

    public static Identifier chapterFile(String chapter) {
        return Identifier.parse(chapter).withPath(path -> CHAPTERS + "/" + path + ".json");
    }

    private static void use(Loaded loaded) {
        BookFiles.loaded = loaded;
        loaded.problems().forEach(problem -> Constants.LOG.error("Quest book problem: {}", problem));
        Constants.LOG.info("Loaded {} quest books and {} chapters", loaded.books().size(), loaded.chapters().size());
    }

    private static <T> Map<String, T> read(ResourceManager manager, String folder, Function<JsonObject, T> parser, Map<String, String> sources, List<String> problems) {
        Map<String, T> parsed = new TreeMap<>();
        for (Map.Entry<Identifier, Resource> file : manager.listResources(folder, path -> path.getPath().endsWith(".json")).entrySet()) {
            String path = file.getKey().getPath();
            String id = file.getKey().getNamespace() + ":" + path.substring(folder.length() + 1, path.length() - ".json".length());
            try (Reader reader = file.getValue().openAsReader()) {
                JsonObject json = Schema.upgrade(JsonParser.parseReader(reader).getAsJsonObject());
                T value = parser.apply(json);
                String source = json.toString();
                if (source.length() > MAX_LENGTH) {
                    throw new IllegalArgumentException("the file is too long to send to players, split it up");
                }
                parsed.put(id, value);
                sources.put(id, source);
            } catch (Exception e) {
                problems.add(file.getKey() + ": " + e.getMessage());
            }
        }
        return parsed;
    }
}
