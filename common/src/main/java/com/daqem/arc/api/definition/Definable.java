package com.daqem.arc.api.definition;

/** Existing readers remain valid. Override to make custom properties discoverable and encodable. */
public interface Definable<T> {
    default void define(ArcFields<T> fields) { fields.markLegacyReader(); }
}
