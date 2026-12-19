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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

public class BookFiles extends SimplePreparableReloadListener<BookFiles.Loaded> {

    public static final Identifier ID = Constants.id("books");
    public static final int MAX_LENGTH = 300_000;

    public record Loaded(Library library, Map<String, String> books, Map<String, String> chapters, List<String> problems, Set<Identifier> broken) {

        private static final Loaded NOTHING = new Loaded(Library.EMPTY, Map.of(), Map.of(), List.of(), Set.of());

        public String source(FileKind kind, String id) {
            return (kind == FileKind.BOOK ? books : chapters).get(id);
        }
    }

    private static volatile Loaded loaded = Loaded.NOTHING;

    public static Loaded loaded() {
        return loaded;
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(manager, Loaded.NOTHING);
    }

    private static Loaded read(ResourceManager manager, Loaded last) {
        List<String> problems = new ArrayList<>();
        Set<Identifier> broken = new HashSet<>();
        Map<String, String> books = new TreeMap<>();
        Map<String, String> chapters = new TreeMap<>();
        Library library = new Library(
                read(manager, FileKind.BOOK, BookCodecs::book, last.library.books(), last.books, books, problems, broken),
                read(manager, FileKind.CHAPTER, BookCodecs::chapter, last.library.chapters(), last.chapters, chapters, problems, broken));
        problems.addAll(library.problems());
        return new Loaded(library, books, chapters, problems, broken);
    }

    @Override
    protected void apply(Loaded loaded, ResourceManager manager, ProfilerFiller profiler) {
        use(loaded);
    }

    public static boolean readAgain(ResourceManager manager) {
        Loaded fresh = read(manager, loaded);
        if (fresh.books.equals(loaded.books) && fresh.chapters.equals(loaded.chapters) && fresh.problems.equals(loaded.problems)) {
            return false;
        }
        use(fresh);
        return true;
    }

    private static void use(Loaded loaded) {
        BookFiles.loaded = loaded;
        loaded.problems().forEach(problem -> Constants.LOG.error("Quest book problem: {}", problem));
        Constants.LOG.info("Loaded {} quest books and {} chapters", loaded.books().size(), loaded.chapters().size());
    }

    private static <T> Map<String, T> read(ResourceManager manager, FileKind kind, Function<JsonObject, T> parser, Map<String, T> last, Map<String, String> lastSources,
                                           Map<String, String> sources, List<String> problems, Set<Identifier> broken) {
        String folder = kind.folder();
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
                broken.add(file.getKey());
                if (last.containsKey(id)) {
                    parsed.put(id, last.get(id));
                    sources.put(id, lastSources.get(id));
                }
            }
        }
        return parsed;
    }
}
