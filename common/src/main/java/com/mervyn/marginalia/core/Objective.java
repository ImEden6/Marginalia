package com.mervyn.marginalia.core;

import java.util.Optional;

public interface Objective {

    int count();

    default boolean isClickable() {
        return false;
    }

    default Optional<String> problem() {
        return Optional.empty();
    }
}
