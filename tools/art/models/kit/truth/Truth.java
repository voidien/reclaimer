import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.*;
import software.bernie.geckolib.util.RenderUtil;

/** Loads exported files with the game's own classes and prints what they become. geo: every vertex as GeckoLib places it. animation, block: "loads", or the error. */
public class Truth {
    public static void main(String[] args) throws Exception {
        for (String a : args) {
            try (Reader r = Files.newBufferedReader(Path.of(a))) {
                if (a.endsWith(".geo.json")) {
                    Model m = KeyFramesAdapter.GEO_GSON.fromJson(JsonParser.parseReader(r), Model.class);
                    BakedGeoModel g = BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(m));
                    System.out.println("GEO " + a + " " + m.formatVersion());
                    for (GeoBone b : g.topLevelBones()) walk(b, new PoseStack());
                } else if (a.endsWith(".animation.json")) {
                    BakedAnimations b = KeyFramesAdapter.GEO_GSON.fromJson(JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("animations"), BakedAnimations.class);
                    if (b.animations().isEmpty()) throw new IOException("no animations");
                    System.out.println("LOADS " + a + " " + b.animations().keySet());
                } else {
                    var m = net.minecraft.client.renderer.block.model.BlockModel.fromStream(r);
                    System.out.println("LOADS " + a + " " + m.getElements().size() + " elements");
                }
            } catch (Throwable t) { System.out.println("FAILS " + a + " " + t); }
        }
    }

    static void walk(GeoBone b, PoseStack ps) {
        ps.pushPose();
        RenderUtil.prepMatrixForBone(ps, b);
        for (GeoCube c : b.getCubes()) {
            ps.pushPose();
            RenderUtil.translateToPivotPoint(ps, c); RenderUtil.rotateMatrixAroundCube(ps, c); RenderUtil.translateAwayFromPivotPoint(ps, c);
            for (GeoQuad q : c.quads()) if (q != null) {
                StringBuilder s = new StringBuilder("Q");
                for (GeoVertex v : q.vertices()) { Vector3f p = ps.last().pose().transformPosition(new Vector3f(v.position())); s.append(String.format(Locale.ROOT, " %.3f %.3f %.3f %.5f %.5f", p.x * 16, p.y * 16, p.z * 16, v.texU(), v.texV())); }
                System.out.println(s);
            }
            ps.popPose();
        }
        for (GeoBone k : b.getChildBones()) walk(k, ps);
        ps.popPose();
    }
}
