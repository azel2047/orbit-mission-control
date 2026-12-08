package com.orbit;

import javafx.application.Application;

/**
 * Non-JavaFX-subclass launcher required so the shaded executable JAR can boot JavaFX
 * without requiring {@code --module-path} on the command line.
 */
public final class Main {

    public static void main(String[] args) {
        Application.launch(OrbitApplication.class, args);
    }
}
