package com.shop404.catalog.util;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Directory condivisa per le immagini caricate dagli admin. */
public final class ImageStorage {
    private ImageStorage() { }

    public static Path uploadDirectory() {
        String base = System.getProperty("catalina.base");
        if (base == null || base.isBlank()) throw new IllegalStateException("Directory immagini non configurata");
        return Paths.get(base, "shop404-product-images").toAbsolutePath().normalize();
    }
}
