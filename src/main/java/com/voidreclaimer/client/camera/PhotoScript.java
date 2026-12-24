package com.voidreclaimer.client.camera;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.client.render.body.BodyBounds;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.debug.HandlingReadout;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * Photo mode by command, for repeatable views: {@code /vrphoto}. The camera goes to exact spots, and each shot is taken a few frames
 * later, from the finished frame, with its facts beside it ({@link PhotoDebug#capture}). The commands work from play or, through
 * photo mode's chat (T), from inside it.
 *
 * <ul>
 * <li>{@code at x y z yaw pitch [fov]}: put the camera there</li>
 * <li>{@code focus crosshair|body|<x y z>}: what {@code orbit} and {@code sheet} look at; starts as the body</li>
 * <li>{@code orbit yaw pitch distance}: circle the focus</li>
 * <li>{@code debug true|false}: the debug layer</li>
 * <li>{@code labels true|false}: the body's socket and mount names, and their positions in the text file</li>
 * <li>{@code overlay true|false}: lines and labels in the world for ships, drones and machines, and the same facts in the text file</li>
 * <li>{@code time freeze|step|slow|normal}: freeze or step the world, quarter speed, normal; leaving photo mode restores it</li>
 * <li>{@code shot name}: {@code screenshots/name.png} and {@code .txt}</li>
 * <li>{@code sheet name [distance]}: four views of the focus ({@link PhotoSheet}), {@code name_front} and so on; distance 0 or none
 * fits the body</li>
 * <li>{@code exit}: leave photo mode</li>
 * <li>{@code reload}: reload the resource packs, as F3+T does</li>
 * </ul>
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class PhotoScript {
    /** Frames between moving the camera and taking the shot, so the panel and the picture are of the new view. */
    private static final int SETTLE_FRAMES = 15;
    /** How many body radii away a fitted sheet stands. */
    private static final double FIT = 2.6;
    private static final double MIN_DISTANCE = 0.7;

    /** How far through its animation {@code pose} holds a body when it isn't told: a stride at its widest, an arm on its way. */
    private static final float POSE_PERCENT = 25f;

    private record Shot(@Nullable Vec3 focus, float yaw, float pitch, double distance, String name) {}

    private static final Deque<Shot> SHOTS = new ArrayDeque<>();
    private static int settle;
    @Nullable
    private static Vec3 focus;

    private PhotoScript() {}

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("vrphoto")
                .then(Commands.literal("at").then(position(Commands.argument("yaw", FloatArgumentType.floatArg())
                        .then(Commands.argument("pitch", FloatArgumentType.floatArg(-90f, 90f))
                                .executes(c -> at(c, -1f))
                                .then(Commands.argument("fov", FloatArgumentType.floatArg(1f, 170f))
                                        .executes(c -> at(c, FloatArgumentType.getFloat(c, "fov"))))))))
                .then(Commands.literal("focus")
                        .then(Commands.literal("crosshair").executes(c -> focusCrosshair()))
                        .then(Commands.literal("body").executes(c -> {
                            focus = null;
                            return 1;
                        }))
                        .then(position(null)))
                .then(Commands.literal("orbit").then(Commands.argument("yaw", FloatArgumentType.floatArg())
                        .then(Commands.argument("pitch", FloatArgumentType.floatArg(-90f, 90f))
                                .then(Commands.argument("distance", DoubleArgumentType.doubleArg(0.1, PhotoState.MAX_RANGE))
                                        .executes(PhotoScript::orbit)))))
                .then(Commands.literal("debug").then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                    boolean on = BoolArgumentType.getBool(c, "on");
                    later(mc -> PhotoDebug.set(mc, on));
                    return 1;
                })))
                .then(Commands.literal("labels").then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                    boolean on = BoolArgumentType.getBool(c, "on");
                    later(mc -> PhotoDebug.setLabels(on));
                    return 1;
                })))
                // Every body held on its idle animation's first frame, so a picture of one is the same every time (look-regress.sh's scenes).
                .then(Commands.literal("still").then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                    com.voidreclaimer.client.render.body.BodyRenderer.setStill(BoolArgumentType.getBool(c, "on"));
                    return 1;
                })))
                // Every body held at one moment of an animation, for a picture of a stride or a swing: "pose walk 25" is a quarter of the way
                // through it, "pose off" lets them go. It leaves photo mode alone.
                .then(Commands.literal("pose").then(Commands.literal("off").executes(c -> {
                    com.voidreclaimer.client.render.body.BodyRenderer.setPose(null);
                    return 1;
                })).then(Commands.argument("pose", StringArgumentType.word())
                        .suggests((c, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                com.voidreclaimer.client.render.body.HeldPose.names(), builder))
                        .executes(c -> pose(c, POSE_PERCENT))
                        .then(Commands.argument("percent", FloatArgumentType.floatArg(0f, 100f))
                                .executes(c -> pose(c, FloatArgumentType.getFloat(c, "percent"))))))
                // One fake mark of every kind on the HUD, some in view and some at the edge, to see the shapes and labels in one shot.
                // "markers top": labelled marks crowded at the top edge and just under it, for a look at the labels there (vrphoto-markers-top).
                .then(Commands.literal("markers").then(Commands.literal("top").executes(c -> {
                    com.voidreclaimer.client.hud.DebugMarkers.top();
                    return 1;
                })).then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                    com.voidreclaimer.client.hud.DebugMarkers.set(BoolArgumentType.getBool(c, "on"));
                    return 1;
                })))
                // A made-up G-force on the HUD's meter (G-force, step 4) and its warning near a limit, as the server would tell it, with the config's limits: it holds until
                // the server tells a change, which a body at rest never does. "gforce 0 0" puts it back to nothing.
                .then(Commands.literal("gforce").then(Commands.argument("reading", FloatArgumentType.floatArg(0f, 1000f))
                        .then(Commands.argument("load", FloatArgumentType.floatArg(0f, 1000f)).executes(c -> {
                            com.voidreclaimer.client.hud.ClientGForceState.onState(new com.voidreclaimer.network.GForceStatePayload(
                                    FloatArgumentType.getFloat(c, "reading"), FloatArgumentType.getFloat(c, "load"),
                                    com.voidreclaimer.Config.GFORCE_HELD_LIMIT.get().floatValue(),
                                    com.voidreclaimer.Config.GFORCE_INSTANT_LIMIT.get().floatValue()));
                            return 1;
                        }))))
                // A made-up collision warning for the warning band's row (crash damage PR 4b), as if the server had told it: "seconds" to
                // impact, so under 3 the alarm sounds too. It holds until the server tells one; "closing -1" clears it.
                .then(Commands.literal("closing").then(Commands.argument("seconds", FloatArgumentType.floatArg(-1f, 60f)).executes(c -> {
                    float seconds = FloatArgumentType.getFloat(c, "seconds");
                    com.voidreclaimer.client.hud.ClientClosing.hold(seconds < 0f ? com.voidreclaimer.network.ClosingWarningPayload.CLEAR
                            : new com.voidreclaimer.network.ClosingWarningPayload(seconds, 20f));
                    return 1;
                })))
                // A made-up black hole for the pilot's black hole row (black holes Phase 2), as if the server had told it: its edge "edge"
                // blocks round, its edge "out" blocks east of the player, with the usual inner band (twice the edge), so "out" under "edge"
                // shows the band's row; "band" sets the band's outer side instead, in blocks from the middle, 0 for a server that wears
                // nothing. It holds until the server tells a change; "blackhole 0 0" clears it.
                .then(Commands.literal("blackhole").then(Commands.argument("out", FloatArgumentType.floatArg(0f, 100_000f))
                        .then(Commands.argument("edge", FloatArgumentType.floatArg(0f, 1_000f))
                                .executes(c -> madeUpBlackHole(FloatArgumentType.getFloat(c, "out"), FloatArgumentType.getFloat(c, "edge"), -1f))
                                .then(Commands.argument("band", FloatArgumentType.floatArg(0f, 100_000f))
                                        .executes(c -> madeUpBlackHole(FloatArgumentType.getFloat(c, "out"), FloatArgumentType.getFloat(c, "edge"),
                                                FloatArgumentType.getFloat(c, "band")))))))
                // One of our screens with made-up numbers, or the list of them (client/debug/DebugScreens): no raised Monolith or seat to build first.
                .then(Commands.literal("screen").executes(c -> {
                    com.voidreclaimer.client.debug.DebugScreens.list();
                    return 1;
                }).then(Commands.argument("name", StringArgumentType.word())
                        .suggests((c, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(com.voidreclaimer.client.debug.DebugScreens.names(), builder))
                        .executes(c -> {
                            com.voidreclaimer.client.debug.DebugScreens.open(StringArgumentType.getString(c, "name"));
                            return 1;
                        })
                        // A look the plain picture does not show: the Backup Core dark, a Probe Launcher blind, a Fabricator idle or full, a Monolith's archive line.
                        .then(Commands.argument("state", StringArgumentType.word())
                                .suggests((c, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        com.voidreclaimer.client.debug.DebugScreens.states(StringArgumentType.getString(c, "name")), builder))
                                .executes(c -> {
                                    com.voidreclaimer.client.debug.DebugScreens.open(StringArgumentType.getString(c, "name"), StringArgumentType.getString(c, "state"));
                                    return 1;
                                }))))
                // How the vanilla twins are dressed beyond their states (client/debug/TwinOptions): a filled inventory, a trade, a name, map art.
                .then(Commands.literal("twinoption").executes(c -> {
                    com.voidreclaimer.client.debug.TwinOptions.set("");
                    return 1;
                }).then(Commands.argument("words", StringArgumentType.greedyString())
                        .suggests((c, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                java.util.List.of("inventory filled", "inventory real", "trade 3", "trade none",
                                        "anvilname Sunblade", "anvilname none", "map art", "map bare", "reset"), builder))
                        .executes(c -> {
                            com.voidreclaimer.client.debug.TwinOptions.set(StringArgumentType.getString(c, "words"));
                            return 1;
                        })))
                // Every vanilla twin on one picture (client/debug/TwinSheet): `twinsheet [states] [name]`, screenshots/twin-sheet[-name].png.
                .then(Commands.literal("twinsheet").executes(c -> {
                    com.voidreclaimer.client.debug.TwinSheet.begin(false, null);
                    return 1;
                }).then(Commands.literal("states").executes(c -> {
                    com.voidreclaimer.client.debug.TwinSheet.begin(true, null);
                    return 1;
                }).then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    com.voidreclaimer.client.debug.TwinSheet.begin(true, StringArgumentType.getString(c, "name"));
                    return 1;
                }))).then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    com.voidreclaimer.client.debug.TwinSheet.begin(false, StringArgumentType.getString(c, "name"));
                    return 1;
                })))
                .then(Commands.literal("overlay").then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                    boolean on = BoolArgumentType.getBool(c, "on");
                    later(mc -> PhotoDebug.setOverlay(on));
                    return 1;
                })))
                .then(Commands.literal("paint")
                        .then(Commands.literal("all").executes(c -> paint(PhotoDebug.Paint.ALL)))
                        .then(Commands.literal("base").executes(c -> paint(PhotoDebug.Paint.BASE)))
                        .then(Commands.literal("accent").executes(c -> paint(PhotoDebug.Paint.ACCENT))))
                .then(Commands.literal("time")
                        .then(Commands.literal("freeze").executes(c -> time(PhotoDebug.Time.TOGGLE_FREEZE)))
                        .then(Commands.literal("step").executes(c -> time(PhotoDebug.Time.STEP)))
                        .then(Commands.literal("slow").executes(c -> time(PhotoDebug.Time.TOGGLE_SLOW)))
                        .then(Commands.literal("normal").executes(c -> time(PhotoDebug.Time.RESET))))
                .then(Commands.literal("face").then(Commands.argument("yaw", FloatArgumentType.floatArg())
                        .then(Commands.argument("pitch", FloatArgumentType.floatArg(-90f, 90f)).executes(c -> {
                            float yaw = FloatArgumentType.getFloat(c, "yaw"), pitch = FloatArgumentType.getFloat(c, "pitch");
                            face(Minecraft.getInstance(), yaw, pitch, false);
                            return 1;
                        })
                        // `face <yaw> <pitch> body`: the body and head turned to it too, at once. Standing still, a body that faces by its
                        // body yaw (the Mech) keeps up to 50 degrees of whatever turn came before, so a sheet's front was not the same twice.
                        .then(Commands.literal("body").executes(c -> {
                            face(Minecraft.getInstance(), FloatArgumentType.getFloat(c, "yaw"), FloatArgumentType.getFloat(c, "pitch"), true);
                            return 1;
                        })))))
                .then(Commands.literal("particles").executes(c -> particles()))
                // The held item's tooltip as text, or any item's ("minecraft:stick", or with components in brackets as /give takes).
                .then(Commands.literal("tooltip").executes(c -> tooltip(null))
                        .then(Commands.argument("item", net.minecraft.commands.arguments.item.ItemArgument.item(event.getBuildContext()))
                                .executes(c -> tooltip(net.minecraft.commands.arguments.item.ItemArgument.getItem(c, "item")
                                        .createItemStack(1, false)))))
                // Every HUD layer of the next frame, in the order drawn, with whether it is hidden. It leaves photo mode alone.
                .then(Commands.literal("layers").executes(c -> {
                    com.voidreclaimer.client.debug.LayerCensus.ask();
                    return 1;
                }))
                .then(Commands.literal("handling").executes(c -> handling(false))
                        .then(Commands.literal("all").executes(c -> handling(true))))
                .then(Commands.literal("shot").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    String name = StringArgumentType.getString(c, "name");
                    later(mc -> queue(new Shot(null, 0f, 0f, 0.0, name)));
                    return 1;
                })))
                .then(Commands.literal("sheet").then(Commands.argument("name", StringArgumentType.word())
                        .executes(c -> sheet(c, 0.0))
                        .then(Commands.argument("distance", DoubleArgumentType.doubleArg(0.0, PhotoState.MAX_RANGE))
                                .executes(c -> sheet(c, DoubleArgumentType.getDouble(c, "distance"))))))
                // The GUI scale, 0 for auto, for this run only: options.txt keeps its own, so a restart goes back to it. It says the scale the game took.
                .then(Commands.literal("scale").then(Commands.argument("scale", IntegerArgumentType.integer(0, 6)).executes(c -> {
                    int scale = IntegerArgumentType.getInteger(c, "scale");
                    Minecraft mc = Minecraft.getInstance();
                    mc.tell(() -> {
                        mc.options.guiScale().set(scale);
                        mc.resizeDisplay();
                        // The game caps the scale by the window (3 at 1280 x 720): say what it took, so a sweep does not read a shot as scale 4.
                        String words = PhotoState.scaleWords(scale, (int) mc.getWindow().getGuiScale(),
                                mc.getWindow().getWidth(), mc.getWindow().getHeight());
                        mc.gui.getChat().addMessage(Component.literal(words));
                        VoidReclaimer.LOGGER.info("Photo: {}", words);
                    });
                    return 1;
                })))
                .then(Commands.literal("reload").executes(c -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.tell(mc::reloadResourcePacks);
                    return 1;
                }))
                .then(Commands.literal("exit").executes(c -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.tell(() -> {
                        if (PhotoMode.active()) {
                            // Ends photo mode first: chat opened inside it would bring the control screen back when it closes.
                            PhotoMode.exit(mc);
                            mc.setScreen(null);
                        }
                    });
                    return 1;
                })));
    }

    /** {@code x y z}, then {@code next}; with no next step the three numbers set the focus. */
    private static ArgumentBuilder<CommandSourceStack, ?> position(@Nullable ArgumentBuilder<CommandSourceStack, ?> next) {
        var z = Commands.argument("z", DoubleArgumentType.doubleArg());
        if (next != null) {
            z.then(next);
        } else {
            z.executes(c -> {
                focus = new Vec3(DoubleArgumentType.getDouble(c, "x"), DoubleArgumentType.getDouble(c, "y"), DoubleArgumentType.getDouble(c, "z"));
                return 1;
            });
        }
        return Commands.argument("x", DoubleArgumentType.doubleArg()).then(Commands.argument("y", DoubleArgumentType.doubleArg()).then(z));
    }

    /** Holds every body at one moment of an animation and says which. */
    private static int pose(CommandContext<CommandSourceStack> context, float percent) {
        String word = StringArgumentType.getString(context, "pose");
        var held = com.voidreclaimer.client.render.body.HeldPose.of(word, percent);
        String words = held == null ? "No pose " + word + ": " + String.join(", ", com.voidreclaimer.client.render.body.HeldPose.names()) + " or off"
                : "Every body held: " + held;
        if (held != null) {
            com.voidreclaimer.client.render.body.BodyRenderer.setPose(held);
        }
        Minecraft.getInstance().gui.getChat().addMessage(Component.literal(words));
        VoidReclaimer.LOGGER.info("Photo: {}", words);
        return held == null ? 0 : 1;
    }

    /** Runs after the chat screen has closed, inside photo mode. */
    private static void later(Consumer<Minecraft> action) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (!PhotoMode.active()) {
                PhotoMode.enter(mc);
            }
            action.accept(mc);
        });
    }

    private static int at(CommandContext<CommandSourceStack> context, float fov) {
        Vec3 at = new Vec3(DoubleArgumentType.getDouble(context, "x"), DoubleArgumentType.getDouble(context, "y"), DoubleArgumentType.getDouble(context, "z"));
        float yaw = FloatArgumentType.getFloat(context, "yaw");
        float pitch = FloatArgumentType.getFloat(context, "pitch");
        later(mc -> {
            PhotoMode.state().place(at, yaw, pitch);
            if (fov > 0f) {
                PhotoMode.state().setFov(fov);
            }
        });
        return 1;
    }

    /** Your body's handling, or every built-in body's: a line each in chat and the log. */
    /** What particles are alive and whose they are, in chat and the log. */
    private static int particles() {
        later(mc -> {
            List<String> names = new ArrayList<>();
            ((com.voidreclaimer.mixin.ParticleEngineAccessor) mc.particleEngine).void_reclaimer$particles().values()
                    .forEach(queue -> queue.forEach(particle -> names.add(particle.getClass().getName())));
            List<String> lines = com.voidreclaimer.client.debug.ParticleCensus.tally(names);
            if (lines.isEmpty()) {
                lines = List.of("No particles alive");
            }
            lines.forEach(line -> {
                mc.gui.getChat().addMessage(Component.literal(line));
                VoidReclaimer.LOGGER.info("Particles: {}", line);
            });
        });
        return 1;
    }

    /** Turns the player's own view, as the mouse would: a {@code /tp} to turn would also move a body in flight back to where the server last had it. */
    private static void face(Minecraft mc, float yaw, float pitch, boolean body) {
        if (mc.player != null) {
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
            mc.player.yRotO = yaw;
            mc.player.xRotO = pitch;
            if (body) {
                mc.player.yBodyRot = yaw;
                mc.player.yBodyRotO = yaw;
                mc.player.yHeadRot = yaw;
                mc.player.yHeadRotO = yaw;
            }
        }
    }

    /**
     * The tooltip of {@code stack}, or of what the main hand holds when null, as the game would draw it (advanced lines when F3+H is
     * on, and what other mods add): a line each in chat and the log. It leaves photo mode alone.
     */
    private static int tooltip(net.minecraft.world.item.ItemStack asked) {
        Minecraft.getInstance().tell(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) {
                return;
            }
            net.minecraft.world.item.ItemStack stack = asked != null ? asked : mc.player.getMainHandItem();
            List<String> lines;
            if (stack.isEmpty()) {
                lines = List.of("Nothing in the main hand");
            } else {
                List<com.voidreclaimer.client.debug.TooltipText.Line> tooltip = new ArrayList<>();
                for (Component line : net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc, stack)) {
                    var colour = line.getStyle().getColor();
                    tooltip.add(new com.voidreclaimer.client.debug.TooltipText.Line(line.getString(), colour == null ? "" : colour.serialize()));
                }
                lines = com.voidreclaimer.client.debug.TooltipText.lines(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), tooltip);
            }
            for (String line : lines) {
                mc.gui.getChat().addMessage(Component.literal(line));
                VoidReclaimer.LOGGER.info("[tooltip] {}", line);
            }
        });
        return 1;
    }

    private static int handling(boolean all) {
        later(mc -> {
            List<HandlingReadout.Row> rows = new ArrayList<>();
            if (all) {
                rows.add(row("Starter Drone", Bodies.preview(Bodies.starter(), mc.player.registryAccess())));
                for (var key : BuiltinBodies.CHASSIS.keySet()) {
                    rows.add(row(key.location().getPath(), Bodies.preview(Bodies.preset(key), mc.player.registryAccess())));
                }
            } else {
                rows.add(row("Your body", Bodies.view(mc.player)));
            }
            for (String line : HandlingReadout.lines(rows)) {
                mc.gui.getChat().addMessage(Component.literal(line));
                VoidReclaimer.LOGGER.info("[handling] {}", line);
            }
        });
        return 1;
    }

    private static HandlingReadout.Row row(String name, BodyView view) {
        return HandlingReadout.row(name, view.stats(), BodyBounds.length(view), com.voidreclaimer.body.BodyHeading.degreesPerTick(view.stats(),
                com.voidreclaimer.Config.BODY_TURN_FACTOR.get(), com.voidreclaimer.Config.BODY_TURN_SLOWEST.get(), com.voidreclaimer.Config.BODY_TURN_FASTEST.get()));
    }

    private static int paint(PhotoDebug.Paint value) {
        later(mc -> PhotoDebug.setPaint(value));
        return 1;
    }

    private static int time(PhotoDebug.Time action) {
        later(mc -> PhotoDebug.time(mc, action));
        return 1;
    }

    private static int focusCrosshair() {
        HitResult hit = Minecraft.getInstance().hitResult;
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            focus = hit.getLocation();
        }
        return 1;
    }

    private static Vec3 focusPoint(LocalPlayer player) {
        return focus != null ? focus : player.position().add(0.0, player.getBbHeight() / 2.0, 0.0);
    }

    private static int orbit(CommandContext<CommandSourceStack> context) {
        float yaw = FloatArgumentType.getFloat(context, "yaw");
        float pitch = FloatArgumentType.getFloat(context, "pitch");
        double distance = DoubleArgumentType.getDouble(context, "distance");
        later(mc -> PhotoMode.state().orbit(focusPoint(mc.player), yaw, pitch, distance));
        return 1;
    }

    private static int sheet(CommandContext<CommandSourceStack> context, double distance) {
        String name = StringArgumentType.getString(context, "name");
        later(mc -> {
            LocalPlayer player = mc.player;
            double away = distance > 0.0 ? distance : Math.max(MIN_DISTANCE, BodyBounds.radius(Bodies.view(player)) * player.getScale() * FIT);
            float front = PhotoSheet.frontYaw(com.voidreclaimer.client.render.body.BodyRenderer.facing(player));
            for (PhotoSheet.View view : PhotoSheet.VIEWS) {
                queue(new Shot(focusPoint(player), front + view.yaw(), view.pitch(), away, name + "_" + view.suffix()));
            }
        });
        return 1;
    }

    private static void queue(Shot shot) {
        boolean first = SHOTS.isEmpty();
        SHOTS.add(shot);
        if (first) {
            place(shot);
        }
    }

    private static void place(Shot shot) {
        if (shot.focus() != null) {
            PhotoMode.state().orbit(shot.focus(), shot.yaw(), shot.pitch(), shot.distance());
        }
        settle = SETTLE_FRAMES;
    }

    @SubscribeEvent
    static void onFrame(RenderFrameEvent.Post event) {
        long started = FrameCost.start();
        frame(event);
        FrameCost.end(FrameCost.PHOTO_SCRIPT_FRAME_END, started);
    }

    private static void frame(RenderFrameEvent.Post event) {
        if (SHOTS.isEmpty() || !PhotoMode.active()) {
            SHOTS.clear();
            return;
        }
        if (settle-- > 0) {
            return;
        }
        PhotoDebug.capture(Minecraft.getInstance(), SHOTS.poll().name());
        if (!SHOTS.isEmpty()) {
            place(SHOTS.peek());
        }
    }

    /**
     * {@code /vrphoto blackhole}: a made-up black hole "edge" blocks round with its edge "out" blocks east of the player; {@code band} is its
     * inner band's outer side in blocks from the middle, 0 for none, or below 0 for the usual (twice the edge). An edge of 0 clears it.
     */
    private static int madeUpBlackHole(float out, float edge, float band) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (edge <= 0f || player == null) {
            com.voidreclaimer.client.hud.ClientBlackHole.onMadeUp(com.voidreclaimer.network.BlackHoleNearPayload.NONE);
            return 1;
        }
        double inner = band < 0f ? com.voidreclaimer.api.blackhole.BlackHoleKind.DEFAULT_INNER_BAND * edge : band;
        com.voidreclaimer.client.hud.ClientBlackHole.onMadeUp(new com.voidreclaimer.network.BlackHoleNearPayload(
                player.getX() + edge + out, player.getY(), player.getZ(), edge,
                com.voidreclaimer.space.OrbitMath.strength(edge), com.voidreclaimer.space.OrbitMath.REACH * edge, inner));
        return 1;
    }
}
