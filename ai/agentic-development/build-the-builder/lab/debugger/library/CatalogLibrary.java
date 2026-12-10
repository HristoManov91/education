package edu.debug.lib;

/** Separate JAR; no logging or debugger-specific instrumentation. */
public final class CatalogLibrary {
    private CatalogLibrary() {}
    public static int quote(int units) { return units * 2; }
}
