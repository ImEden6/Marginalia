package com.mervyn.marginalia.client;

public class Ink {

    public static final int DARK = 0xFF38281D;
    public static final int FADED = 0xFF6D573F;
    public static final int FAINT = 0xFF99825F;
    public static final int LINK = 0xFF2F4F7F;
    public static final int RED = 0xFF9C2F26;
    public static final int GREEN = 0xFF4A6B2A;

    public static int dyed(String dye) {
        return switch (dye) {
            case "orange" -> 0xFFD0752F;
            case "magenta" -> 0xFFB0588F;
            case "light_blue" -> 0xFF6BA0B8;
            case "yellow" -> 0xFFDDB548;
            case "lime" -> 0xFF8FA93F;
            case "pink" -> 0xFFD9929A;
            case "gray" -> 0xFF5E5750;
            case "light_gray" -> 0xFFA39B8C;
            case "cyan" -> 0xFF3F8580;
            case "purple" -> 0xFF7A4D86;
            case "blue" -> 0xFF4A5A94;
            case "brown" -> 0xFF80553A;
            case "green" -> 0xFF5F7A33;
            case "red" -> 0xFFAB3B32;
            case "black" -> 0xFF3B332E;
            default -> 0xFFE8E0CC;
        };
    }
}
