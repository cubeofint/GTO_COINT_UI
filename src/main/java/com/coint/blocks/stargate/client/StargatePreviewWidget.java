package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateMachineBlockEntity;
import com.coint.blocks.stargate.StargateRegistration;
import com.coint.blocks.stargate.StargateStructure;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.lowdragmc.lowdraglib.gui.editor.ColorPattern;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.SceneWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.utils.BlockInfo;
import com.lowdragmc.lowdraglib.utils.TrackedDummyWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI preview of the Stargate multiblock in the style of GT's multiblock info page.
 *
 * <p>Same controls as the Trading Automaton preview: the {@code 3D} button toggles between the
 * GeckoLib gate model (default) and the plain construction blocks, while the second button
 * steps through the structure layers (ALL / 1..10).</p>
 */
public final class StargatePreviewWidget extends WidgetGroup {
    private static final Direction FACING = Direction.NORTH;
    private static final BlockPos K = new BlockPos(0, 16, 0);
    private static final Vector3f CENTER = new Vector3f(0.5F, 15.0F, 0.5F);
    private static final float ZOOM = 22.0F;

    private final TrackedDummyWorld backing = new TrackedDummyWorld();
    private final List<Cell> cells = new ArrayList<>();
    private final SceneWidget scene;
    private BlockState controllerState;
    private boolean showModel = true;
    private int layer = -1;
    private int minUp;
    private int maxUp;

    public StargatePreviewWidget() {
        super(0, 0, 160, 160);
        setClientSideWidget();
        collectStructure();

        scene = new SceneWidget(3, 3, 150, 150, backing, true);
        scene.setRenderFacing(false);
        scene.setRenderSelect(false);
        scene.setHoverTips(false);
        scene.setClearColor(0x00000000);
        scene.useCacheBuffer();
        addWidget(scene);

        MultiblockMachineDefinition gate = StargateRegistration.gate();
        String title = gate == null ? "Stargate"
                : Component.translatable(gate.getDescriptionId()).getString();
        TextTexture titleTex = new TextTexture(title, -1)
                .setType(TextTexture.TextType.NORMAL)
                .setWidth(150)
                .setDropShadow(true);
        addWidget(new ImageWidget(3, 2, 150, 10, titleTex));

        ButtonWidget modelButton = new ButtonWidget(132, 16, 25, 18,
                new GuiTextureGroup(ColorPattern.T_GRAY.rectTexture(),
                        new TextTexture("3D").setSupplier(this::modelLabel)),
                data -> {
                    showModel = !showModel;
                    refreshScene();
                });
        modelButton.setHoverBorderTexture(1, -1);
        modelButton.setHoverTooltips(Component.literal(
                "3D-модель: вкл/выкл (OFF — показать блоки структуры)"));
        addWidget(modelButton);

        int layers = Math.max(1, maxUp - minUp + 1);
        ButtonWidget layerButton = new ButtonWidget(132, 36, 25, 18,
                new GuiTextureGroup(ColorPattern.T_GRAY.rectTexture(),
                        new TextTexture("ALL").setSupplier(this::layerLabel)),
                data -> {
                    if (showModel) {
                        showModel = false;
                        layer = 0;
                    } else {
                        layer = layer >= layers - 1 ? -1 : layer + 1;
                    }
                    refreshScene();
                });
        layerButton.setHoverBorderTexture(1, -1);
        layerButton.setHoverTooltips(Component.literal("Слои: все / 1.." + layers));
        addWidget(layerButton);

        addWidget(new ImageWidget(3, 142, 150, 10,
                new TextTexture("Контроллер + каркас + корпус", 0xFFB8C6DC)
                        .setType(TextTexture.TextType.NORMAL)
                        .setWidth(150)
                        .setDropShadow(true)));

        refreshScene();
    }

    private void collectStructure() {
        BlockState fallback = net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState();
        minUp = Integer.MAX_VALUE;
        maxUp = Integer.MIN_VALUE;
        for (Object[] entry : StargateStructure.CELLS) {
            int right = (Integer) entry[0];
            int up = (Integer) entry[1];
            int forward = (Integer) entry[2];
            ResourceLocation id = ResourceLocation.tryParse((String) entry[3]);
            Block block = id == null ? null : ForgeRegistries.BLOCKS.getValue(id);
            BlockState state = block == null ? fallback : block.defaultBlockState();
            BlockPos pos = cell(right, up, forward);
            cells.add(new Cell(pos, state, up));
            minUp = Math.min(minUp, up);
            maxUp = Math.max(maxUp, up);
        }
        if (cells.isEmpty()) {
            minUp = 0;
            maxUp = 0;
        }
        MultiblockMachineDefinition gate = StargateRegistration.gate();
        controllerState = gate == null ? fallback : withFacing(gate.defaultBlockState(), FACING);
    }

    private static BlockPos cell(int right, int up, int forward) {
        return K.relative(FACING.getClockWise(), right).above(up).relative(FACING, forward);
    }

    private static BlockState withFacing(BlockState state, Direction facing) {
        for (Property<?> property : state.getProperties()) {
            if ("facing".equals(property.getName()) && property instanceof DirectionProperty dir) {
                return state.setValue(dir, facing);
            }
        }
        return state;
    }

    private String modelLabel() {
        return showModel ? "3D" : "OFF";
    }

    private String layerLabel() {
        return layer < 0 ? "ALL" : String.valueOf(layer + 1);
    }

    private void refreshScene() {
        backing.renderedBlocks.clear();
        backing.blockEntities.clear();
        List<BlockPos> visible = new ArrayList<>();
        if (showModel) {
            backing.addBlock(K, BlockInfo.fromBlockState(controllerState));
            visible.add(K);
            attachPreviewBe(controllerState, true);
        } else {
            for (Cell cell : cells) {
                if (layer < 0 || cell.up - minUp == layer) {
                    backing.addBlock(cell.pos, BlockInfo.fromBlockState(cell.state));
                    visible.add(cell.pos);
                }
            }
            boolean controllerVisible = layer < 0 || (0 - minUp) == layer;
            if (controllerVisible) {
                backing.addBlock(K, BlockInfo.fromBlockState(controllerState));
                visible.add(K);
                attachPreviewBe(controllerState, false);
            }
        }
        try {
            if (scene.getRenderer() != null) {
                scene.getRenderer().renderedBlocksMap.clear();
            }
            scene.setRenderedCore(visible);
            scene.setCenter(CENTER);
            scene.setZoom(ZOOM);
            scene.needCompileCache();
        } catch (Throwable ignored) {
            // scene not initialised yet; next draw retries
        }
    }

    private void attachPreviewBe(BlockState state, boolean formed) {
        MultiblockMachineDefinition gate = StargateRegistration.gate();
        if (gate == null) return;
        try {
            BlockEntityType<?> type = gate.getBlockEntityType();
            PreviewBlockEntity be = new PreviewBlockEntity(type, K, state);
            be.setPreviewFormed(formed);
            be.setLevel(backing);
            backing.blockEntities.put(K, be);
        } catch (Throwable ignored) {
            // block preview still works without the gate model
        }
    }

    private record Cell(BlockPos pos, BlockState state, int up) {
    }

    /** Dummy-world-only Stargate BE: lets the 3D toggle show/hide the GeckoLib gate model. */
    private static final class PreviewBlockEntity extends StargateMachineBlockEntity {
        private boolean previewFormed = true;

        PreviewBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        void setPreviewFormed(boolean formed) {
            this.previewFormed = formed;
        }

        @Override
        public boolean isGateFormed() {
            return previewFormed;
        }
    }
}
