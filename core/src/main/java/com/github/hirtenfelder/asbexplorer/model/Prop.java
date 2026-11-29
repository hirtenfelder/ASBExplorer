package com.github.hirtenfelder.asbexplorer.model;

/** Ein Name/Wert-Paar zur Anzeige in Eigenschaftstabellen. */
public record Prop(String name, String value) {

    public static Prop of(String name, Object value) {
        return new Prop(name, value == null ? "" : String.valueOf(value));
    }
}
