package com.mervyn.marginalia.editor;

import com.google.gson.JsonPrimitive;
import com.mervyn.marginalia.editor.Field.Input;

import java.util.List;

import static com.mervyn.marginalia.editor.Field.may;
import static com.mervyn.marginalia.editor.Field.must;
import static com.mervyn.marginalia.editor.Field.off;
import static com.mervyn.marginalia.editor.Field.tick;

public class Settings {

    public static final List<String> CHAPTERS = List.of("chapters");
    public static final List<String> PATCH_SIZE = List.of("patch_size");

    public static final List<Field> CHAPTER = List.of(must(Input.LINE, "title"), may(Input.ITEM, "icon"), may(Input.DYE, "tab_colour"));

    public static final List<Field> BOOK = List.of(must(Input.LINE, "title"), may(Input.DYE, "cover_colour"), may(Input.ITEM, "patch"),
            may(Input.PATCH_PLACE, "patch_at"),
            must(Input.CHAPTERS, "chapters"), may(Input.CHAPTER, "chapter"),
            off("give_on_first_join"), off("keep_on_death"), off("quick_open"),
            tick(null, new JsonPrimitive("player"), "progress").labelled("shared_progress"), tick(new JsonPrimitive("team"), null, "rewards").labelled("shared_rewards"));
}
