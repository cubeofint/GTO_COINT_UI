package com.coint.ui.client;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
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

import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.cosmetics.api.CosmeticOwnership.Cosmetic;
import com.coint.cosmetics.api.CosmeticOwnership.Slot;
import com.coint.ui.CointUiMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Renders the cube meshes and numeric bone keyframes of the bundled cosmetics. */
public final class CosmeticRenderer implements IResourceManagerReloadListener {

    private static final String DOMAIN = "coint_cosmetics";
    private static final Map<String, Model> MODELS = new HashMap<>();
    private static final Set<String> MISSING = new HashSet<>();

    private record Vec(float x, float y, float z) {

        static final Vec ZERO = new Vec(0, 0, 0);
        static final Vec ONE = new Vec(1, 1, 1);

        Vec add(Vec other) {
            return new Vec(x + other.x, y + other.y, z + other.z);
        }

        Vec lerp(Vec other, float t) {
            return new Vec(blend(x, other.x, t), blend(y, other.y, t), blend(z, other.z, t));
        }

        void translate() {
            GL11.glTranslatef(x, y, z);
        }

        void rotate() {
            GL11.glRotatef(z, 0, 0, 1);
            GL11.glRotatef(y, 0, 1, 0);
            GL11.glRotatef(x, 1, 0, 0);
        }
    }

    private record Face(int[] positions, float u, float v, float width, float height, int rotate) {}

    private record Cube(Vec[] points, Vec pivot, Vec rotation, List<Face> faces) {}

    private record Bone(Vec pivot, Vec rotation, String parent, String name, List<Cube> cubes) {}

    private record Key(float time, Vec pre, Vec post) {}

    private record Track(Vec constant, List<Key> frames) {

        Vec at(float time) {
            if (frames.isEmpty() || time < frames.get(0).time) return frames.isEmpty() ? constant : frames.get(0).pre;
            Key prev = frames.get(0);
            for (int i = 1; i < frames.size(); i++) {
                Key next = frames.get(i);
                if (time < next.time) return prev.post.lerp(next.pre, (time - prev.time) / (next.time - prev.time));
                prev = next;
            }
            return prev.post;
        }
    }

    private record Motion(Track rotation, Track position, Track scale) {}

    private record Animation(float seconds, Map<String, Motion> bones) {}

    private record Model(int width, int height, Map<String, List<Bone>> children, Animation animation) {}

    @Override
    public void onResourceManagerReload(IResourceManager resources) {
        MODELS.clear();
        MISSING.clear();
    }

    @SubscribeEvent
    public void render(RenderPlayerEvent.Post event) {
        EntityPlayer player = event.entityPlayer;
        if (player.isInvisible()) return;
        NBTTagCompound props = ClientProxy.equipment(player.getUniqueID());
        if (props == null || props.hasNoTags()) return;
        float delta = event.partialRenderTick;
        float yaw = player.prevRenderYawOffset
            + MathHelper.wrapAngleTo180_float(player.renderYawOffset - player.prevRenderYawOffset) * delta;
        double x = blend(player.lastTickPosX, player.posX, delta) - RenderManager.renderPosX;
        double y = blend(player.lastTickPosY, player.posY, delta) - RenderManager.renderPosY - player.yOffset;
        double z = blend(player.lastTickPosZ, player.posZ, delta) - RenderManager.renderPosZ;
        push();
        try {
            GL11.glTranslated(x, y, z);
            GL11.glRotatef(180F - yaw, 0f, 1f, 0f);
            if (player.isSneaking()) GL11.glTranslatef(0F, -0.15F, 0.04F);
            GL11.glScalef(1F / 16F, 1F / 16F, 1F / 16F);
            for (Slot slot : Slot.values()) {
                NBTTagCompound item = props.getCompoundTag(slot.name());
                Cosmetic cosmetic = CosmeticOwnership.get(item.getString("id"));
                if (cosmetic == null) continue;
                GL11.glPushMatrix();
                try {
                    boolean head = slot == Slot.HEAD || slot == Slot.ANTLERS;
                    if (head) {
                        GL11.glTranslatef(0F, 24F, 0F);
                        GL11.glRotatef(-MathHelper.wrapAngleTo180_float(player.rotationYawHead - yaw), 0F, 1F, 0F);
                        GL11.glRotatef(-player.rotationPitch, 1F, 0F, 0F);
                        GL11.glTranslatef(0F, -24F, 0F);
                    }
                    switch (slot) {
                        case HEAD -> GL11.glTranslatef(0F, 22F, 0F);
                        case BACK -> GL11.glTranslatef(0F, 3F, 3F);
                        case MEDAL -> GL11.glTranslatef(2F, 21F, -2.6F);
                        case PET -> {
                            if ("robot_valera".equals(cosmetic.id())) GL11.glTranslatef(11F, 10F, 3F);
                        }
                        default -> {}
                    }
                    draw(cosmetic, item.getInteger("variant"), (player.ticksExisted + delta) / 20F);
                } finally {
                    GL11.glPopMatrix();
                }
            }
        } finally {
            pop();
        }
    }

    static void preview(String id, int variant, int x, int y) {
        Cosmetic cosmetic = CosmeticOwnership.get(id);
        if (cosmetic == null) return;
        push();
        try {
            GL11.glTranslatef(x, y + 23F, 120F);
            float scale = cosmetic.slot() == Slot.MEDAL ? 14F : cosmetic.slot() == Slot.AURA ? 2F : 4F;
            GL11.glScalef(scale, -scale, scale);
            float time = (System.currentTimeMillis() % 600_000L) / 1000F;
            GL11.glRotatef(20F, 1, 0, 0);
            GL11.glRotatef(time * 16F, 0, 1, 0);
            float center = switch (cosmetic.slot()) {
                case HEAD -> 8F;
                case ANTLERS, PET, NECK -> "robot_valera".equals(id) ? 13F : 24F;
                case AURA -> 32F;
                case MEDAL -> 0F;
                default -> 16F;
            };
            GL11.glTranslatef(0, -center, 0);
            draw(cosmetic, variant, time);
        } finally {
            pop();
        }
    }

    private static void push() {
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static void pop() {
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private static void draw(Cosmetic cosmetic, int variant, float time) {
        Model model = get(cosmetic.geometry());
        if (model == null) return;
        int palette = Math.max(
            0,
            Math.min(
                variant,
                cosmetic.textures()
                    .size() - 1));
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(
                new ResourceLocation(
                    DOMAIN,
                    "textures/models/" + cosmetic.textures()
                        .get(palette) + ".png"));
        Animation animation = model.animation;
        float position = animation == null || animation.seconds <= 0F ? 0F : time % animation.seconds;
        drawChildren(model, "", position, 0);
    }

    private static void drawChildren(Model model, String parent, float time, int depth) {
        if (depth > 32) return;
        for (Bone bone : model.children.getOrDefault(parent, List.of())) {
            Motion motion = model.animation == null ? null : model.animation.bones.get(bone.name);
            GL11.glPushMatrix();
            try {
                bone.pivot.translate();
                if (motion != null) {
                    motion.position.at(time)
                        .translate();
                    bone.rotation.add(motion.rotation.at(time))
                        .rotate();
                    Vec scale = motion.scale.at(time);
                    GL11.glScalef(scale.x, scale.y, scale.z);
                } else {
                    bone.rotation.rotate();
                }
                GL11.glTranslatef(-bone.pivot.x, -bone.pivot.y, -bone.pivot.z);
                for (Cube cube : bone.cubes) drawCube(model, cube);
                drawChildren(model, bone.name, time, depth + 1);
            } finally {
                GL11.glPopMatrix();
            }
        }
    }

    private static void drawCube(Model model, Cube cube) {
        GL11.glPushMatrix();
        cube.pivot.translate();
        cube.rotation.rotate();
        GL11.glTranslatef(-cube.pivot.x, -cube.pivot.y, -cube.pivot.z);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        for (Face face : cube.faces) {
            for (int i = 0; i < 4; i++) {
                int uv = (i + face.rotate) % 4;
                double u = (face.u + (uv == 1 || uv == 2 ? face.width : 0F)) / model.width;
                double v = (face.v + (uv >= 2 ? face.height : 0F)) / model.height;
                Vec point = cube.points[face.positions[i]];
                tess.addVertexWithUV(point.x, point.y, point.z, u, v);
            }
        }
        tess.draw();
        GL11.glPopMatrix();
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
                if (obj.has("cubes"))
                    for (JsonElement c : obj.getAsJsonArray("cubes")) cubes.add(cube(c.getAsJsonObject()));
                bones.put(
                    id,
                    new Bone(
                        vec(obj.get("pivot"), Vec.ZERO),
                        vec(obj.get("rotation"), Vec.ZERO),
                        obj.has("parent") ? obj.get("parent")
                            .getAsString() : "",
                        id,
                        cubes));
            }
            Map<String, List<Bone>> children = new HashMap<>();
            for (Bone bone : bones.values()) {
                String parent = bones.containsKey(bone.parent) ? bone.parent : "";
                children.computeIfAbsent(parent, k -> new ArrayList<>())
                    .add(bone);
            }
            Model model = new Model(
                description.get("texture_width")
                    .getAsInt(),
                description.get("texture_height")
                    .getAsInt(),
                children,
                animation(name));
            MODELS.put(name, model);
            return model;
        } catch (IOException | RuntimeException e) {
            MISSING.add(name);
            CointUiMod.LOGGER.warn("Cannot render cosmetic {}: {}", name, e.getMessage());
            return null;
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

    private static Cube cube(JsonObject obj) {
        Vec origin = vec(obj.get("origin"), Vec.ZERO);
        Vec size = vec(obj.get("size"), Vec.ZERO);
        float inflate = num(obj.get("inflate"), 0F);
        float x = origin.x - inflate, y = origin.y - inflate, z = origin.z - inflate;
        float xx = origin.x + size.x + inflate, yy = origin.y + size.y + inflate, zz = origin.z + size.z + inflate;
        Vec[] vertices = { new Vec(x, y, z), new Vec(xx, y, z), new Vec(xx, yy, z), new Vec(x, yy, z),
            new Vec(x, y, zz), new Vec(xx, y, zz), new Vec(xx, yy, zz), new Vec(x, yy, zz) };
        List<Face> faces = new ArrayList<>();
        JsonElement uv = obj.get("uv");
        if (uv != null && uv.isJsonObject()) {
            for (int i = 0; i < FACES.length; i++) {
                JsonObject face = uv.getAsJsonObject()
                    .getAsJsonObject(FACES[i]);
                if (face == null) continue;
                Vec xy = vec(face.get("uv"), Vec.ZERO);
                Vec bounds = vec(face.get("uv_size"), Vec.ONE);
                int rotate = Math.floorMod((int) num(face.get("uv_rotation"), 0F) / 90, 4);
                faces.add(new Face(POSITIONS[i], xy.x, xy.y, bounds.x, bounds.y, rotate));
            }
        } else {
            Vec start = vec(uv, Vec.ZERO);
            faces.add(new Face(POSITIONS[0], start.x + size.z, start.y + size.z, size.x, size.y, 0));
            faces.add(new Face(POSITIONS[1], start.x + size.z + size.x, start.y + size.z, size.z, size.y, 0));
            faces.add(new Face(POSITIONS[2], start.x + 2 * size.z + size.x, start.y + size.z, size.x, size.y, 0));
            faces.add(new Face(POSITIONS[3], start.x, start.y + size.z, size.z, size.y, 0));
            faces.add(new Face(POSITIONS[4], start.x + size.z, start.y, size.x, size.z, 0));
            faces.add(new Face(POSITIONS[5], start.x + size.z + size.x, start.y, size.x, size.z, 0));
        }
        return new Cube(vertices, vec(obj.get("pivot"), Vec.ZERO), vec(obj.get("rotation"), Vec.ZERO), faces);
    }

    private static Animation animation(String name) {
        try {
            JsonObject source = read("animations/" + name + ".animation.json").getAsJsonObject("animations");
            if (source == null || source.entrySet()
                .isEmpty()) return null;
            JsonObject animation = source.entrySet()
                .iterator()
                .next()
                .getValue()
                .getAsJsonObject();
            JsonObject bones = animation.getAsJsonObject("bones");
            Map<String, Motion> tracks = new HashMap<>();
            if (bones != null) for (Map.Entry<String, JsonElement> b : bones.entrySet()) {
                JsonObject bone = b.getValue()
                    .getAsJsonObject();
                tracks.put(
                    b.getKey(),
                    new Motion(
                        track(bone.get("rotation"), Vec.ZERO),
                        track(bone.get("position"), Vec.ZERO),
                        track(bone.get("scale"), Vec.ONE)));
            }
            return new Animation(num(animation.get("animation_length"), 1F), tracks);
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static Track track(JsonElement data, Vec def) {
        if (data == null || !data.isJsonObject()) return new Track(vec(data, def), List.of());
        List<Key> keys = new ArrayList<>();
        for (Map.Entry<String, JsonElement> frame : data.getAsJsonObject()
            .entrySet()) {
            try {
                float t = Float.parseFloat(frame.getKey());
                JsonElement value = frame.getValue();
                Vec pre = value.isJsonObject() ? vec(
                    value.getAsJsonObject()
                        .get("pre"),
                    def) : vec(value, def);
                Vec post = value.isJsonObject() ? vec(
                    value.getAsJsonObject()
                        .get("post"),
                    pre) : pre;
                if (value.isJsonObject() && !value.getAsJsonObject()
                    .has("pre")) pre = post;
                keys.add(new Key(t, pre, post));
            } catch (NumberFormatException ignored) {}
        }
        keys.sort(java.util.Comparator.comparingDouble(Key::time));
        return new Track(def, keys);
    }

    private static Vec vec(JsonElement e, Vec def) {
        if (e == null || !e.isJsonArray()) return def;
        JsonArray array = e.getAsJsonArray();
        return new Vec(
            array.size() > 0 ? num(array.get(0), def.x) : def.x,
            array.size() > 1 ? num(array.get(1), def.y) : def.y,
            array.size() > 2 ? num(array.get(2), def.z) : def.z);
    }

    private static float num(JsonElement e, float def) {
        try {
            float n = e == null ? def : e.getAsFloat();
            return Float.isFinite(n) ? n : def;
        } catch (RuntimeException ignored) {
            return def;
        }
    }

    private static float blend(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static double blend(double a, double b, float t) {
        return a + (b - a) * t;
    }
}
