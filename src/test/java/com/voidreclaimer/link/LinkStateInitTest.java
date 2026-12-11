package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * {@link LinkState.Place} can be the first of the link state's classes a test touches (n1129c-linkstate-init-cycle): its codec once
 * read {@code LinkState}'s own dimension codec, so loading {@code Place} first started {@code LinkState}'s statics, which build their
 * codec from {@code Place}'s while it was still null, and threw {@link ExceptionInInitializerError}. Loaded in a class loader of its own,
 * so no other test has loaded {@code LinkState} first.
 */
public class LinkStateInitTest {
    @Test
    void placeCanBeLoadedBeforeLinkState() throws Exception {
        List<URL> urls = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            urls.add(new File(entry).toURI().toURL());
        }
        try (URLClassLoader fresh = new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> place = Class.forName("com.voidreclaimer.link.LinkState$Place", true, fresh);
            var codec = place.getDeclaredField("CODEC");
            codec.setAccessible(true);
            assertNotNull(codec.get(null), "Place's codec");
            Class<?> state = Class.forName("com.voidreclaimer.link.LinkState", true, fresh);
            var stateCodec = state.getDeclaredField("CODEC");
            stateCodec.setAccessible(true);
            assertNotNull(stateCodec.get(null), "LinkState's codec, built after Place's");
        }
    }
}
