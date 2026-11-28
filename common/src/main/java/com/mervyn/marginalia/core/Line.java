package com.mervyn.marginalia.core;

public record Line(String text, boolean translate) {

    public static final Line EMPTY = new Line("", false);
}
