package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * The Metallic and Silicate crystal clusters are tinted like their dust kinds' HUD colours (crystal-tints, the owner's answer to
 * n1212b-q-crystal-tints, 2026-12-12): each cluster's texture is nearer its own kind's colour than the other's, so a white-grey Metallic
 * cluster and a tan-orange Silicate one match the marks the HUD draws for them.
 */
class CrystalTintTest {
    private static final Path TEXTURES = root().resolve("src/main/resources/assets/void_reclaimer/textures/block");
    private static final Path KINDS = root().resolve("src/generated/resources/data/void_reclaimer/void_reclaimer/dust_kind");

    /** The repository's root: the test task may run from another folder. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void theMetallicAndSilicateClustersMatchTheirKindsColours() throws IOException {
        int metallic = colour("metallic"), silicate = colour("silicate");
        int[] metallicCluster = average("crystal_metallic"), silicateCluster = average("crystal_silicate");
        assertTrue(distance(metallicCluster, metallic) < distance(metallicCluster, silicate),
                "the Metallic cluster is nearer Silicate's colour than its own");
        assertTrue(distance(silicateCluster, silicate) < distance(silicateCluster, metallic),
                "the Silicate cluster is nearer Metallic's colour than its own");
    }

    private static int colour(String kind) throws IOException {
        return JsonParser.parseString(Files.readString(KINDS.resolve(kind + ".json"))).getAsJsonObject().get("color").getAsInt();
    }

    /** The mean colour of a texture's opaque pixels, as red, green and blue. */
    private static int[] average(String texture) throws IOException {
        BufferedImage image = ImageIO.read(TEXTURES.resolve(texture + ".png").toFile());
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                if ((argb >>> 24) > 0) {
                    r += (argb >> 16) & 0xFF;
                    g += (argb >> 8) & 0xFF;
                    b += argb & 0xFF;
                    n++;
                }
            }
        }
        return new int[] {(int) (r / n), (int) (g / n), (int) (b / n)};
    }

    private static double distance(int[] rgb, int colour) {
        double dr = rgb[0] - ((colour >> 16) & 0xFF), dg = rgb[1] - ((colour >> 8) & 0xFF), db = rgb[2] - (colour & 0xFF);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }
}
