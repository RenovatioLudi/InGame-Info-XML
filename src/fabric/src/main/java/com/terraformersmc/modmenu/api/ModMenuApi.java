package com.terraformersmc.modmenu.api;

/** Compile-time copy of the one method used from Mod Menu's interface; the jar leaves it out. */
public interface ModMenuApi {

    default ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> null;
    }
}
