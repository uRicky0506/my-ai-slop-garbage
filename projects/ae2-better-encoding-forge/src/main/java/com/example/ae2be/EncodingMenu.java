package com.example.ae2be;

public interface EncodingMenu {
    boolean ae2be$isProcessing();

    boolean ae2be$isEnabled();

    void ae2be$setEnabled(boolean enabled);

    default boolean ae2be$isWcwt() {
        return false;
    }
}
