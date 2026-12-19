/*
 * Decompiled with CFR 0.152.
 */
package net.spell_engine.utils;

import java.util.function.Consumer;
import java.util.function.Supplier;

public record Binding<T>(Supplier<T> read, Consumer<T> write) {
    public T get() {
        return this.read.get();
    }

    public void set(T value) {
        this.write.accept(value);
    }
}

