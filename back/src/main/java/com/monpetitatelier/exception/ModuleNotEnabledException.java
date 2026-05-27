package com.monpetitatelier.exception;

public class ModuleNotEnabledException extends RuntimeException {
    public ModuleNotEnabledException(String moduleName) {
        super("Le module '" + moduleName + "' n'est pas activé pour cet atelier.");
    }
}
