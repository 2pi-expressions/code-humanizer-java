package com.twopiexpressions.humanizer.java.conformance.corpus;

/**
 * One level of indentation: one tab or a number of spaces.
 *
 * @param tab whether the unit is one tab
 * @param spaces the number of spaces, or 0 for a tab
 */
public record IndentUnit(boolean tab, int spaces) {

    /**
     * Validates the unit.
     */
    public IndentUnit {
        if (tab ? spaces != 0 : spaces < 1 || spaces > 8) {
            throw new IllegalArgumentException("Invalid indentation unit: tab=" + tab + ", spaces=" + spaces);
        }
    }

    /**
     * One tab.
     */
    public static IndentUnit ofTab() {
        return new IndentUnit(true, 0);
    }

    /**
     * A number of spaces from 1 to 8.
     *
     * @param spaces the number of spaces in a unit
     */
    public static IndentUnit ofSpaces(int spaces) {
        return new IndentUnit(false, spaces);
    }

    /**
     * Parses {@code tab} or a number of spaces.
     *
     * @param text the text
     */
    public static IndentUnit parse(String text) {
        if (text.equals("tab")) {
            return ofTab();
        }
        try {
            return ofSpaces(Integer.parseInt(text));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Indentation unit must be 'tab' or a number of spaces: " + text, e);
        }
    }

    @Override
    public String toString() {
        return tab ? "tab" : Integer.toString(spaces);
    }
}
