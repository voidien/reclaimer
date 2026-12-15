<!-- The owner's ideas file of 2026-12-15, as handed over, but for the owner's name, written here as "the owner". -->
# Void Reclaimer Ideas - Architect Handoff

Exported from the Void Reclaimer SharePoint Ideas list on 2026-12-15.

> **Handoff note:** This is an ideas backlog, not blanket implementation authorization. For the HUD work in progress, prioritize IDEA-004, IDEA-005, IDEA-006, and especially IDEA-007. Audit existing implementation before changing APIs, preserve already-implemented resource budgets and MkII look/click events, and distinguish established behavior from proposed architecture.

---

## IDEA-001: Black Hole Visual Depth and Gravitational Lensing
**Status:** Proposed, not approved for implementation.

Improve the sense of depth and physical distortion around black holes, especially at long viewing distances where the silhouette and ring can appear flat. Investigate stronger yet tasteful background starfield distortion / gravitational lensing, subtle accretion brightness asymmetry, foreground-background particle separation, and brightness variation around the ring. Prioritize lensing/depth over simply increasing particle counts.

**Existing behavior to preserve:** Accretion disk appearance already changes with viewing angle; particle volume changes with distance; two black hole sizes exist. These are confirmed by the owner and must not be mistaken for missing features.

**Validation:** Compare both sizes from multiple distances and viewing angles, including moving orbital platforms; test performance and avoid excessive visual noise. No implementation authorized.

---

## IDEA-002: Black Hole Glow and Accretion Presentation Refinement
**Status:** Proposed, not approved for implementation.

Investigate whether the newer, softer and more dispersed black-hole glow can retain the dramatic contrast and distinct accretion structure visible in older screenshots, without flattening the existing dynamic presentation. Consider tuning glow intensity, contrast, disk definition, and particle visibility according to the existing viewing-angle, distance, and black-hole-size systems rather than imposing a single fixed appearance.

**Existing behavior to preserve:** the owner confirms that accretion disk appearance changes with viewing angle, particle volume depends on distance, and there are two sizes of black holes. The differences between screenshots may be intended consequences of these systems, not regressions. First compare like-for-like conditions before proposing adjustments.

**Validation:** Capture matched screenshots of each black-hole size from comparable distances and angles, assess clarity and dramatic impact, and measure performance. Keep the newer atmosphere and older contrast where compatible. No implementation authorized.

---

## IDEA-003: Natural and Abandoned Synthetic Wormholes
**Status:** Proposed only; no implementation authorized.

**Core concept (the owner):** Wormholes occur naturally in the universe, while some are artificial, abandoned remnants of lost technology. Investigating the abandoned synthetic wormholes provides the knowledge and technology needed to learn how to stabilize wormholes.

**Design intent:** Preserve Void Reclaimer's sparse, mysterious, non-combat engineering/exploration identity. Wormholes should be rare discoveries, not routine fast-travel portals that trivialize distance, orbital navigation, or shipbuilding. Environmental and gravitational hazards, rather than enemies, provide danger.

**Potential progression for discussion:** (1) discover a natural wormhole; (2) cautiously probe its behavior and risks; (3) find abandoned artificial wormhole infrastructure; (4) salvage records/components and reverse-engineer stabilization methods; (5) eventually stabilize or safely navigate suitable wormholes through engineering. Whether players can create new wormholes remains undecided.

**Physics and gameplay questions:** What happens to ship orientation and velocity on traversal? Are endpoints stable or shifting? How are moving Sable ships, shells, passengers, and carried blocks transferred without reference-frame or save corruption? What warning signs and recovery options make the hazards fair? What prevents wormholes from bypassing meaningful exploration? What distinguishes natural versus synthetic wormholes visually and mechanically?

**Scientific note:** Traversable wormholes are hypothetical; no observed examples or proven stabilization method exists. Treat as speculative science-fiction grounded in consistent in-game rules.

**Safeguards:** No implementation approved. Ask the orchestrator to review feasibility, existing systems, risks, and design tradeoffs before proposing any code changes. Preserve existing gravity, orbital physics, world compatibility, and project identity.

---

## IDEA-004: Hologram Generators and MkII HUD: Shared Drawing API and Display Mirroring
**Status:** Proposed design recommendations, not approved for implementation.

### Preserve distinct purposes
- Hologram generators remain shared environmental projections visible to nearby players, including those without upgraded HUDs. Do not replace them with MkII HUDs or turn them into personal HUD substitutes.
- MkII HUD remains a private, portable, wearer-specific AR system with head-, body-, vessel-, and world-relative reference frames.
- Consider an advanced hologram generator for larger or more sophisticated shared 3D visualizations only if an audit reveals meaningful limitations in existing generators.

### Shared rendering API, NOT a shared renderer (priority idea)
- Define common Lua-facing display commands/data structures for text, lines, shapes, paths, markers, gates, transforms, styling, and object lifecycle.
- Keep distinct rendering backends: a shared hologram projector renderer and a private HUD renderer. Each retains its own visibility, occlusion, scaling, coordinate transforms, performance, and permissions.
- Permit a program to target either or both display types, with capability discovery and explicit fallback for unsupported primitives. Illustrative calls only, not existing APIs: `display.drawLine(...)`, `display.drawText(...)`, `display.drawPath(...)`, `display.drawGate(...)`.
- Share the programming vocabulary and visualization data, not necessarily the graphics implementation.

### Display mirroring (priority idea)
- Allow one computer/navigation program to publish the same visualization or command stream to a local hologram generator and multiple linked MkII HUDs.
- Example: Raos Station shows a public orbital map as a command-deck hologram while linked pilots receive private trajectory and docking-gate overlays.
- Separate common source data from viewer-specific presentation layers, scale, orientation, and coordinate anchors.
- Define subscriptions, pairing/permissions, release/disconnect behavior, update-rate/bandwidth budgets, and transitions from 256-block local reach to relay-network coverage.
- Never inadvertently mirror private telemetry, API credentials, or restricted layers onto public displays/channels.

### Reference frames and multiplayer
- Holograms primarily need projector-local, vessel-local (when mounted on a moving construct), and world-relative coordinates; head/body anchoring belongs to personal HUDs.
- Preserve shared holograms for collaborative navigation, factory dashboards, and station control rooms.
- Test multiplayer visibility and moving-frame correctness on rotating rings and rolling vessels, using camcheck and in-game tests.

### Orchestrator review gates
1. Inventory existing hologram generators, CC:Tweaked APIs, supported geometry, and MkII plans before changes.
2. Propose a minimal shared command schema and target capability negotiation without merging renderers.
3. Prototype one computer mirroring to one hologram and two HUDs; test public/private layers and relay handoff.
4. Benchmark rendering/network costs and test reference-frame correctness.
5. Seek the owner's explicit approval before implementing, replacing generators, or making breaking API changes.

**Decision status:** Ideas backlog only; no implementation authorized.

---

## IDEA-005: MkII HUD Dynamic Reference-Frame Rebinding
**Status:** Proposed enhancement for review, not authorized implementation.

Allow an existing programmable MkII HUD 3D object (shape, text, marker, gate, or path) to switch reference frames at runtime without destroying and recreating the object. Support the four planned frames: head-relative, body-relative (independent of head turns), vessel-relative, and world-relative.

**Key design requirement:** Define explicit behavior for retaining the object's current world-space position and orientation when changing its parent frame, versus retaining its local transform. Default or selectable modes should prevent unexpected jumps. Expose independent position inheritance and rotation inheritance, rather than assuming both must change together. Scale inheritance may be considered if useful but is not essential.

**Illustrative API only, not existing functionality:** `marker.setReferenceFrame('body', { preserveWorldTransform = true })`.

**Example:** A marker initially anchored to a docking port in vessel space can transition to a body-relative instruction after docking without visibly teleporting or resetting its identity.

**Implementation review:** Inspect existing MkII object handles and transform hierarchy before designing the API. Validate world/local quaternion conversions, frame transitions, interpolation, ship rotation, high angular velocity rings, and multiplayer viewer-specific rendering. Ensure object IDs, subscriptions, and click/look event bindings remain stable across rebinding.

**Existing capabilities to respect:** the owner confirms the advanced HUD already has look and click events; AI Assist already has CC:Tweaked lookup support for the Haiku model; rendering resource budgets are already implemented. These are context, not new work requests. Collaborative hologram/HUD interaction remains an interesting separate proposal.

**Decision status:** Idea only. No code changes approved.

---

## IDEA-006: Shipboard Cameras and Programmable Video Displays
**Status:** Proposed idea for orchestrator review; no implementation authorized.

### Player vision
Mount actual cameras on ship hulls and throughout vessels, inspired by Space Engineers. Display their live Minecraft views on wall-mounted screens, bridge monitors, and eventually private MkII HUD panels. the owner prefers actual video but is willing to accept sensor-derived imagery if rendering cost makes video impractical. A deliberately grainy, low-resolution, low-frame-rate look is acceptable and may suit the industrial spacecraft aesthetic.

### Potential applications
- Forward camera for enclosed bridges, navigation, and docking; rear/engine cameras for clearance; cargo-bay and engineering cameras for machinery inspection; docking cameras for alignment with stations such as Raos Station.
- CC:Tweaked camera peripherals with addressable IDs and programmable feed selection; optionally camera rotation, zoom, automated switching, and telemetry overlays.
- Physical screens must work without MkII HUD upgrades; MkII can optionally subscribe to camera feeds as private picture-in-picture AR panels and combine them with world-space docking gates.

### Phased exploration (not approved work)
1. Prototype one vessel-mounted camera and one physical screen, with programmable selection and vessel-relative transform handling.
2. Experiment with real live low-resolution rendering, initially benchmarking 160x90 at 5 FPS (illustrative test targets, not established performance limits). Render only actively watched cameras; avoid camera-triggered chunk loading. Evaluate scene-render cost, not just output resolution.
3. If real video is too costly, provide a sensor-derived navigation/engineering/docking view using detected objects, positions, orientation, and relative motion. Preserve the camera peripheral/display interface where possible.
4. If viable, allow MkII HUD subscription to the same feed, with optional telemetry and interactive controls through existing look/click events.

### Possible imaging modes
- Optical: actual Minecraft scene feed.
- Navigation: simplified sensor visualization of nearby objects.
- Engineering: vessel/construct boundaries and attachments.
- Docking: camera or sensor view with alignment and approach indicators.

### Architecture and risks
- A second Minecraft viewpoint may require another scene render even at very low resolution. Benchmark GPU, CPU, memory, chunk visibility, and multiplayer scaling before expanding beyond a single feed.
- Share feeds across multiple screens/viewers when feasible; avoid raw video transmission through server networking unless cost is demonstrated acceptable. Investigate per-client rendering and visibility/permission rules.
- Correctly transform cameras mounted on moving/rotating Sable constructs; validate high angular velocity and ship rolls with camcheck.
- Bound active feeds and update rates; camera video need not match main frame rate. Integrate with existing performance budgets instead of inventing redundant budget systems.
- Keep physical displays, camera peripherals, and optional MkII integration modular. Sensor fallback should be a viable product, not a silent promise of optical video.

### Orchestrator handoff gate
Audit existing rendering, monitors, Sable vessel transforms, sensors, and CC:Tweaked APIs; produce a single-camera feasibility prototype and measured benchmarks before committing to a full video camera system. Present tradeoffs and request the owner's approval before implementation.

**Decision status:** Idea only; no code changes authorized.

---

## IDEA-007: Unified Display Scene API Across Displays
**Status:** Proposed architecture for immediate architect review while the HUD system is being built. No code changes authorized by this backlog entry alone.

### Goal
Let one CC:Tweaked program describe information once and present an appropriate version on monitors, hologram generators, MkII HUD 2D/3D surfaces, and proposed camera screens without forcing them to share one renderer.

### 1. Common display handles and capability discovery
Every target exposes a minimal common contract such as `getType()`, `getCapabilities()`, `getSize()`, `getLimits()`, `clear()`, and `present()`. Programs query capabilities rather than hard-code device names. Capabilities can describe text, 2D primitives, retained 3D objects, video layers, supported reference frames, interaction events, object/update limits, and other target-specific features.

### 2. Layer the API
- Universal scene/display commands for lifecycle, visibility, theme, frame begin/end, attachment, and presentation.
- Common drawable primitives: text, line, rectangle, circle, icon, path, marker, etc., interpreted appropriately by each renderer.
- Target-specific extensions remain namespaced where functionality is genuinely unique, e.g. HUD world objects, hologram projection volume, camera feed selection, monitor text scale. Do not pollute the common API with commands meaningful to only one target.

### 3. Retained scenes and stable object identity
Prefer retained scene objects for MkII/holograms so objects persist until updated or removed rather than being resent every tick. Each logical object receives a stable ID that survives updates and reference-frame rebinding. Existing MkII look/click events should return or map to these stable IDs. A single logical object can therefore appear as a monitor control, hologram element, HUD AR object, or camera overlay while maintaining semantic identity.

### 4. Semantic entities plus raw primitives
Support both low-level primitives for unlimited player creativity and higher-level semantic entities such as waypoint, vessel, docking_port, alert, gauge, reactor, or navigation_target. A docking_port entity can carry position, orientation, distance, alignment, and velocity once; displays choose suitable presentations rather than each subsystem independently recalculating the same state.

### 5. Presentation profiles / adapters
Allow one logical entity to define different presentations by target type. Example: Raos Station Port B could be a status row on a monitor, highlighted model on a hologram, waypoint gate on MkII, and tracking reticle on a camera screen. Provide sensible auto-presentation where possible but allow Lua programs to override presentations.

### 6. Scene/layer mirroring, not pixel mirroring
Mirror logical scenes or named layers instead of copying rendered pixels. One navigation program can attach a `public_navigation` layer to a shared hologram and a `pilot_guidance` layer to a private MkII HUD while both consume the same underlying docking state. Explicit public/private layer permissions must prevent private telemetry or credentials from reaching public displays.

### 7. Camera feeds as display layers
Treat optical camera output as a background/video layer to which normal scene elements can be added. The same docking reticle and telemetry scene can sit over an optical feed or a sensor-view fallback without rewriting the docking program. Physical camera displays should remain useful without MkII.

### 8. Standardized coordinates
For 2D, support explicit coordinate modes such as cells, pixels, and normalized 0..1 coordinates to enable portable layouts. For 3D, use the planned head, body, vessel, and world reference frames; holograms may add projector-local. Unsupported coordinate spaces should fail explicitly or use declared fallback behavior, never silently change meaning.

### 9. Unified interaction events
Build on MkII's existing look and click events with a common display event vocabulary where supported, e.g. `display_click`, `display_look_enter`, `display_look_exit`, `display_scroll`, `display_drag`, `display_focus`, and `display_disconnect`. Event payloads should identify display, stable object ID, user/player when applicable, and relevant 2D/3D hit coordinates. Capability discovery reports which events each display supports.

### 10. AI Assist integration
Expose the same machine-readable display capability/schema information to AI Assist and its existing CC:Tweaked lookup mechanism. AI-generated instrumentation can discover available cameras, sensors, physical screens, holograms, and HUD capabilities and generate one scene with target-specific presentation profiles. Existing execution permission gates remain in force.

### 11. Architecture principle
Unify meaning, state, identity, lifecycle, events, and programming vocabulary; keep specialized renderers separate. Share scene descriptions and source data, not one universal renderer.

### Suggested architect review order
1. Inventory existing monitor, hologram, MkII, camera/sensor, and CC:Tweaked APIs and current HUD implementation work.
2. Freeze a small common capability schema and stable object-ID/event contract before MkII APIs become difficult to change.
3. Define retained scene/entity lifecycle and the four MkII reference frames, including dynamic rebinding from IDEA-005.
4. Prototype one docking entity rendered simultaneously as monitor text, MkII gate, and hologram marker using the same source state.
5. Add camera/video layers only after the scene abstraction is stable; sensor fallback should use the same overlay scene.
6. Validate existing resource budgets, multiplayer visibility, relay transitions, look/click events, and renderer-specific limits.

**Decision status:** Architecture proposal for review; the owner's architect should assess compatibility with the HUD work currently in progress before implementation.
