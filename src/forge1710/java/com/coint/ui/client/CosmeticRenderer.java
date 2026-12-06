package com.coint.ui.client;

import static com.coint.ui.client.CosmeticAnimation.number;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderPlayerEvent;

import org.lwjgl.opengl.GL11;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.cosmetics.api.CosmeticOwnership.Cosmetic;
import com.coint.cosmetics.api.CosmeticOwnership.Slot;
import com.coint.cosmetics.api.CosmeticPlacement;
import com.coint.ui.CointUiMod;
import com.coint.ui.client.CosmeticAnimation.Clip;
import com.coint.ui.client.CosmeticAnimation.Pose;
import com.coint.ui.client.CosmeticAnimation.Vec;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Renders the bundled cosmetic models in the same model space as the vanilla player. */
public final class CosmeticRenderer implements IResourceManagerReloadListener {

    private static final String DOMAIN = "coint_cosmetics";
    private static final float PIXEL = CosmeticPlacement.PIXEL;
    private static final Slot[] SLOTS = Slot.values();
    private static final Map<String, Model> MODELS = new HashMap<>();
    private static final Set<String> MISSING = new HashSet<>();
    private static final CosmeticPlacement VISOR = placement(CosmeticAnchor.HEAD, 0F, 0.65F - 8.75F * PIXEL, 0F, 0.6F);
    private static final Map<String, CosmeticPlacement> PLACEMENTS = Map.of(
        "chris_antlers",
        placement(CosmeticAnchor.HEAD, 0F, 1.5F, 0F, 1F),
        "coint_visor",
        VISOR,
        "coint_thermovisor",
        VISOR,
        "drone_backpack",
        placement(CosmeticAnchor.BODY, 0F, 0.95F, 0F, 1F),
        "white_winter_scarf",
        placement(CosmeticAnchor.BODY, 0.50F, 1.504F, -0.55F, 1F),
        "winter_fox",
        placement(CosmeticAnchor.BODY, 0.56F, 1.525F, -0.54F, 1F),
        "wrench_legs",
        placement(CosmeticAnchor.BODY, 0.55F, 1.5F, -0.5F, 1F),
        "robot_valera",
        placement(CosmeticAnchor.NONE, 0F, 0.45F, -0.05F, 1F));
    private static final Map<Slot, Playback> PREVIEW_PLAYBACK = new EnumMap<>(Slot.class);
    private static Preview preview;

    private final Map<EntityPlayer, Map<Slot, Playback>> playback = new WeakHashMap<>();

    private record Preview(Cosmetic cosmetic, int variant) {}

    private record Face(int[] positions, float u, float v, float width, float height, int rotate) {}

    private record Cube(Vec[] points, Vec pivot, Vec rotation, List<Face> faces) {}

    private record Bone(Vec pivot, Vec rotation, String parent, String name, List<Cube> cubes) {}

    private record Model(int width, int height, Map<String, List<Bone>> children, Map<String, Clip> clips,
        Clip defaultClip) {}

    private record Frame(Clip clip, float time, Clip previous, float previousTime, float blend) {

        Pose pose(String bone) {
            if (clip == null) return Pose.REST;
            Pose next = clip.pose(bone, time);
            return previous == null ? next
                : previous.pose(bone, previousTime)
                    .lerp(next, blend);
        }
    }

    private static final class Playback {

        private static final double TRANSITION_SECONDS = 0.2;

        private String id = "";
        private Clip clip;
        private Clip previous;
        private long lastFrame;
        private double elapsed;
        private double transition;
        private float previousTime;
        private double delta;
        private float petYaw;

        Frame advance(String cosmetic, Clip next, long now, float speed, float yaw) {
            if (!id.equals(cosmetic)) {
                id = cosmetic;
                clip = next;
                previous = null;
                lastFrame = now;
                elapsed = 0;
                petYaw = yaw;
            }
            delta = Math.min(0.25, Math.max(0, (now - lastFrame) / 1e9));
            lastFrame = now;
            if (clip != next) {
                previous = clip;
                previousTime = clip == null ? 0F : clip.frame(elapsed);
                clip = next;
                elapsed = 0;
                transition = 0;
            }
            elapsed += delta * speed;
            transition += delta;
            if (transition >= TRANSITION_SECONDS) previous = null;
            return new Frame(
                clip,
                clip == null ? 0F : clip.frame(elapsed),
                previous,
                previousTime,
                (float) Math.min(1, transition / TRANSITION_SECONDS));
        }

        float followYaw(float target) {
            float difference = MathHelper.wrapAngleTo180_float(target - petYaw);
            float weight = (float) -Math.expm1(-delta / 0.4);
            petYaw = MathHelper.wrapAngleTo180_float(petYaw + difference * weight);
            return MathHelper.wrapAngleTo180_float(petYaw - target);
        }
    }

    private static CosmeticPlacement placement(CosmeticAnchor anchor, float x, float y, float z, float scale) {
        return new CosmeticPlacement(anchor, x, y, z, 0F, 0F, 180F, scale);
    }

    @Override
    public void onResourceManagerReload(IResourceManager resources) {
        MODELS.clear();
        MISSING.clear();
        playback.clear();
        PREVIEW_PLAYBACK.clear();
    }

    @SubscribeEvent
    public void render(RenderPlayerEvent.Specials.Post event) {
        EntityPlayer player = event.entityPlayer;
        boolean inPreview = preview != null && player == Minecraft.getMinecraft().thePlayer;
        if (!inPreview && player != Minecraft.getMinecraft().thePlayer && ClientPrefs.option("hideCosmetics")) return;
        if (!inPreview && player.isInvisible()) return;
        NBTTagCompound equipment = ClientProxy.equipment(player.getUniqueID());
        if (!inPreview && (equipment == null || equipment.hasNoTags())) return;
        float bodyYaw = player.prevRenderYawOffset
            + MathHelper.wrapAngleTo180_float(player.renderYawOffset - player.prevRenderYawOffset)
                * event.partialRenderTick;
        Map<Slot, Playback> clocks = inPreview ? PREVIEW_PLAYBACK
            : playback.computeIfAbsent(player, ignored -> new EnumMap<>(Slot.class));
        long now = System.nanoTime();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1, 1, 1, 1);
            for (Slot slot : SLOTS) {
                NBTTagCompound item = equipment == null ? null : equipment.getCompoundTag(slot.name());
                boolean selected = inPreview && preview.cosmetic != null && slot == preview.cosmetic.slot();
                Cosmetic cosmetic = selected ? preview.cosmetic
                    : item == null ? null : CosmeticOwnership.get(item.getString("id"));
                if (cosmetic == null) {
                    clocks.remove(slot);
                    continue;
                }
                Model model = get(cosmetic.geometry());
                if (model == null) continue;
                Clip clip = animation(model, cosmetic, player, inPreview);
                float speed = ClientPrefs.cosmeticSpeed(cosmetic.id()) / 100F;
                if (!inPreview && slot == Slot.BACK && player.capabilities.isFlying) speed *= 3F;
                Playback clock = clocks.computeIfAbsent(slot, ignored -> new Playback());
                Frame frame = clock.advance(cosmetic.id(), clip, now, speed, bodyYaw);
                float swing = cosmetic.id()
                    .equals("robot_valera") && !inPreview ? clock.followYaw(bodyYaw) : 0F;
                drawOnPlayer(
                    event.renderer.modelBipedMain,
                    cosmetic,
                    model,
                    selected ? preview.variant : item.getInteger("variant"),
                    frame,
                    bodyYaw,
                    swing);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static Clip animation(Model model, Cosmetic cosmetic, EntityPlayer player, boolean preview) {
        return switch (cosmetic.geometry()) {
            case "winter_wings" -> model.clips
                .getOrDefault(preview ? "animationPreview" : "animationIdle", model.defaultClip);
            case "white_winter_scarf" -> {
                double x = player.posX - player.prevPosX;
                double z = player.posZ - player.prevPosZ;
                boolean running = !preview && (player.isSprinting() || x * x + z * z > 0.0095);
                yield model.clips.getOrDefault(running ? "animationScarfRun" : "animationScarfIdle", model.defaultClip);
            }
            default -> model.defaultClip;
        };
    }

    private static void drawOnPlayer(ModelBiped biped, Cosmetic cosmetic, Model model, int variant, Frame frame,
        float bodyYaw, float swing) {
        Slot slot = cosmetic.slot();
        CosmeticPlacement placement = PLACEMENTS.get(cosmetic.id());
        if (placement == null) {
            placement = switch (slot) {
                case HEAD -> CosmeticCategory.HEAD.defaultPlacement();
                case ANTLERS -> CosmeticCategory.HEAD_EXTRA.defaultPlacement();
                case NECK -> CosmeticCategory.NECK.defaultPlacement();
                case BACK -> CosmeticCategory.BACK.defaultPlacement();
                case PET -> CosmeticCategory.PET.defaultPlacement();
                case MEDAL -> CosmeticCategory.MEDAL_ANCHOR.defaultPlacement();
                case LEGS -> CosmeticCategory.LEGS.defaultPlacement();
                case AURA -> CosmeticCategory.AURA.defaultPlacement();
            };
        }
        GL11.glPushMatrix();
        try {
            switch (placement.anchor()) {
                case HEAD -> biped.bipedHead.postRender(PIXEL);
                case BODY -> biped.bipedBody.postRender(PIXEL);
                case NONE -> {}
            }
            if (swing != 0F) GL11.glRotatef(swing, 0F, 1F, 0F);
            GL11.glTranslatef(placement.offsetX(), placement.offsetY(), placement.offsetZ());
            float yaw = slot == Slot.AURA ? bodyYaw - 180F : placement.rotationY();
            rotate(placement.rotationX(), yaw, placement.rotationZ());
            float scale = placement.scale() * PIXEL;
            GL11.glScalef(scale, scale, scale);
            GL11.glAlphaFunc(GL11.GL_GREATER, slot == Slot.AURA || slot == Slot.BACK ? 0.01F : 0.1F);
            int palette = Math.max(
                0,
                Math.min(
                    variant,
                    cosmetic.textures()
                        .size() - 1));
            String texture = cosmetic.textures()
                .get(palette);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(new ResourceLocation(DOMAIN, "textures/models/" + texture + ".png"));
            drawChildren(model, "", frame, 0);
        } finally {
            GL11.glPopMatrix();
        }
    }

    static void preview(String id, int variant, int x, int feet, float size, float yaw, float pitch) {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        Cosmetic cosmetic = CosmeticOwnership.get(id);
        if (player == null) return;
        Preview previousPreview = preview;
        preview = new Preview(cosmetic, variant);
        RenderManager manager = RenderManager.instance;
        float oldView = manager.playerViewY;
        float oldBody = player.renderYawOffset;
        float oldPrevBody = player.prevRenderYawOffset;
        float oldYaw = player.rotationYaw;
        float oldHead = player.rotationYawHead;
        float oldPrevHead = player.prevRotationYawHead;
        float oldPitch = player.rotationPitch;
        float oldPrevPitch = player.prevRotationPitch;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(GL11.GL_COLOR_MATERIAL);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glTranslatef(x, feet, 100F);
            GL11.glScalef(-size, size, size);
            GL11.glRotatef(180F, 0F, 0F, 1F);
            GL11.glRotatef(135F, 0F, 1F, 0F);
            RenderHelper.enableStandardItemLighting();
            GL11.glRotatef(-135F, 0F, 1F, 0F);
            GL11.glRotatef(pitch, 1F, 0F, 0F);
            player.renderYawOffset = player.prevRenderYawOffset = player.rotationYaw = yaw;
            player.rotationYawHead = player.prevRotationYawHead = yaw;
            player.rotationPitch = player.prevRotationPitch = 0F;
            GL11.glTranslatef(0F, player.yOffset, 0F);
            manager.playerViewY = 180F;
            manager.renderEntityWithPosYaw(player, 0D, 0D, 0D, 0F, 1F);
        } finally {
            player.renderYawOffset = oldBody;
            player.prevRenderYawOffset = oldPrevBody;
            player.rotationYaw = oldYaw;
            player.rotationYawHead = oldHead;
            player.prevRotationYawHead = oldPrevHead;
            player.rotationPitch = oldPitch;
            player.prevRotationPitch = oldPrevPitch;
            manager.playerViewY = oldView;
            preview = previousPreview;
            GL11.glPopMatrix();
            RenderHelper.disableStandardItemLighting();
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glPopAttrib();
        }
    }

    private static void drawChildren(Model model, String parent, Frame frame, int depth) {
        if (depth > 32) return;
        for (Bone bone : model.children.getOrDefault(parent, List.of())) {
            Pose pose = frame.pose(bone.name);
            Vec position = pose.position()
                .add(bone.pivot);
            Vec rotation = bone.rotation.add(pose.rotation());
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(-position.x(), position.y(), position.z());
                rotate(-rotation.x(), -rotation.y(), rotation.z());
                Vec scale = pose.scale();
                GL11.glScalef(scale.x(), scale.y(), scale.z());
                GL11.glTranslatef(bone.pivot.x(), -bone.pivot.y(), -bone.pivot.z());
                for (Cube cube : bone.cubes) drawCube(model, cube);
                drawChildren(model, bone.name, frame, depth + 1);
            } finally {
                GL11.glPopMatrix();
            }
        }
    }

    private static void rotate(float x, float y, float z) {
        if (z != 0F) GL11.glRotatef(z, 0F, 0F, 1F);
        if (y != 0F) GL11.glRotatef(y, 0F, 1F, 0F);
        if (x != 0F) GL11.glRotatef(x, 1F, 0F, 0F);
    }

    private static void drawCube(Model model, Cube cube) {
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(-cube.pivot.x(), cube.pivot.y(), cube.pivot.z());
            rotate(-cube.rotation.x(), -cube.rotation.y(), cube.rotation.z());
            GL11.glTranslatef(cube.pivot.x(), -cube.pivot.y(), -cube.pivot.z());
            Tessellator tess = Tessellator.instance;
            tess.startDrawingQuads();
            for (Face face : cube.faces) {
                for (int i = 0; i < 4; i++) {
                    int uv = (i + face.rotate) % 4;
                    double u = (face.u + (uv == 1 || uv == 2 ? face.width : 0F)) / model.width;
                    double v = (face.v + (uv >= 2 ? face.height : 0F)) / model.height;
                    Vec point = cube.points[face.positions[i]];
                    tess.addVertexWithUV(point.x(), point.y(), point.z(), u, v);
                }
            }
            tess.draw();
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static Model get(String name) {
        if (MISSING.contains(name)) return null;
        Model stored = MODELS.get(name);
        if (stored != null) return stored;
        try {
            JsonObject geo = read("geo/" + name + ".geo.json").getAsJsonArray("minecraft:geometry")
                .get(0)
                .getAsJsonObject();
            JsonObject description = geo.getAsJsonObject("description");
            Map<String, Bone> bones = new LinkedHashMap<>();
            for (JsonElement element : geo.getAsJsonArray("bones")) {
                JsonObject obj = element.getAsJsonObject();
                String id = obj.get("name")
                    .getAsString();
                List<Cube> cubes = new ArrayList<>();
                if (obj.has("cubes")) {
                    float inflate = number(obj.get("inflate"), 0F);
                    for (JsonElement raw : obj.getAsJsonArray("cubes")) cubes.add(cube(raw.getAsJsonObject(), inflate));
                }
                bones.put(
                    id,
                    new Bone(
                        Vec.read(obj.get("pivot"), Vec.ZERO),
                        Vec.read(obj.get("rotation"), Vec.ZERO),
                        obj.has("parent") ? obj.get("parent")
                            .getAsString() : "",
                        id,
                        cubes));
            }
            Map<String, List<Bone>> children = new HashMap<>();
            for (Bone bone : bones.values()) {
                String parent = bones.containsKey(bone.parent) ? bone.parent : "";
                children.computeIfAbsent(parent, ignored -> new ArrayList<>())
                    .add(bone);
            }
            Map<String, Clip> clips = animations(name);
            Model model = new Model(
                description.get("texture_width")
                    .getAsInt(),
                description.get("texture_height")
                    .getAsInt(),
                children,
                clips,
                clips.values()
                    .stream()
                    .findFirst()
                    .orElse(null));
            MODELS.put(name, model);
            return model;
        } catch (IOException | RuntimeException e) {
            MISSING.add(name);
            CointUiMod.LOGGER.warn("Cannot render cosmetic {}: {}", name, e.getMessage());
            return null;
        }
    }

    private static Map<String, Clip> animations(String name) {
        try {
            return CosmeticAnimation.read(read("animations/" + name + ".animation.json").getAsJsonObject("animations"));
        } catch (IOException | RuntimeException e) {
            CointUiMod.LOGGER.warn("Cannot load cosmetic animation {}: {}", name, e.getMessage());
            return Map.of();
        }
    }

    private static JsonObject read(String file) throws IOException {
        Minecraft mc = Minecraft.getMinecraft();
        try (InputStreamReader reader = new InputStreamReader(
            mc.getResourceManager()
                .getResource(new ResourceLocation(DOMAIN, file))
                .getInputStream(),
            StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader)
                .getAsJsonObject();
        }
    }

    private static final String[] FACES = { "north", "east", "south", "west", "up", "down" };
    private static final int[][] POSITIONS = { { 3, 2, 1, 0 }, { 2, 6, 5, 1 }, { 6, 7, 4, 5 }, { 7, 3, 0, 4 },
        { 7, 6, 2, 3 }, { 0, 1, 5, 4 } };

    private static Cube cube(JsonObject obj, float boneInflate) {
        Vec origin = Vec.read(obj.get("origin"), Vec.ZERO);
        Vec size = Vec.read(obj.get("size"), Vec.ZERO);
        float inflate = number(obj.get("inflate"), boneInflate);
        float x = -origin.x() - size.x() - inflate, y = origin.y() - inflate, z = origin.z() - inflate;
        float xx = -origin.x() + inflate, yy = origin.y() + size.y() + inflate, zz = origin.z() + size.z() + inflate;
        Vec[] vertices = { new Vec(x, y, z), new Vec(xx, y, z), new Vec(xx, yy, z), new Vec(x, yy, z),
            new Vec(x, y, zz), new Vec(xx, y, zz), new Vec(xx, yy, zz), new Vec(x, yy, zz) };
        List<Face> faces = new ArrayList<>();
        boolean mirror = obj.has("mirror") && obj.get("mirror")
            .getAsBoolean();
        JsonElement uv = obj.get("uv");
        if (uv != null && uv.isJsonObject()) {
            JsonObject faceUv = uv.getAsJsonObject();
            for (int i = 0; i < FACES.length; i++) {
                JsonObject side = faceUv.getAsJsonObject(FACES[i]);
                if (side == null) continue;
                Vec xy = Vec.read(side.get("uv"), Vec.ZERO);
                Vec bounds = Vec.read(side.get("uv_size"), Vec.ONE);
                int rotation = Math.floorMod((int) number(side.get("uv_rotation"), 0F) / 90, 4);
                int axis = mirror && i >= 4 ? 9 - i : i;
                faces.add(face(axis, xy.x(), xy.y(), bounds.x(), bounds.y(), rotation, mirror));
            }
        } else {
            Vec start = Vec.read(uv, Vec.ZERO);
            float u = start.x(), v = start.y();
            float w = MathHelper.floor_float(size.x()), h = MathHelper.floor_float(size.y());
            float d = MathHelper.floor_float(size.z());
            faces.add(face(0, u + d, v + d, w, h, 0, mirror));
            faces.add(face(1, u, v + d, d, h, 0, mirror));
            faces.add(face(2, u + w + d * 2, v + d, w, h, 0, mirror));
            faces.add(face(3, u + d + w, v + d, d, h, 0, mirror));
            faces.add(face(4, u + d, v, w, d, 0, mirror));
            faces.add(face(5, u + d + w, v + d, w, -d, 0, mirror));
        }
        return new Cube(vertices, Vec.read(obj.get("pivot"), Vec.ZERO), Vec.read(obj.get("rotation"), Vec.ZERO), faces);
    }

    private static Face face(int side, float u, float v, float width, float height, int rotation, boolean mirror) {
        int position = mirror && (side == 1 || side == 3) ? 4 - side : side;
        return mirror ? new Face(POSITIONS[position], u, v, width, height, rotation)
            : new Face(POSITIONS[position], u + width, v, -width, height, rotation);
    }
}
