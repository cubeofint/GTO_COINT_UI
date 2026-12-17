package com.coint.economy.trade.client;

import com.coint.economy.trade.ExchangerBlock;
import com.coint.economy.trade.ExchangerBlockEntity;
import com.coint.economy.trade.TradeRegistry;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI preview of the 2×3×1 Trading Automaton in the style of GT's multiblock info page.
 *
 * <p>Shows the assembled machine as a rotatable scene. The {@code 3D} button (on by default)
 * toggles between the full GeckoLib terminal model and the plain blocks so players can see
 * exactly where the controller and the five casings go; the second button cycles layers
 * (ALL / 1 / 2 / 3) like GT's pattern preview.</p>
 */
public final class TradeMachinePreviewWidget extends WidgetGroup {
    private static final BlockPos K = new BlockPos(1, 16, 0);
    private static final Direction FACING = Direction.NORTH;
    private static final Vector3f CENTER = new Vector3f(1.0F, 16.5F, 0.5F);

    private final TrackedDummyWorld backing = new TrackedDummyWorld();
    private final List<BlockPos> casings = new ArrayList<>();
    private final SceneWidget scene;
    private boolean showModel = true;
    private int layer = -1;

    public TradeMachinePreviewWidget() {
        super(0, 0, 160, 160);
        setClientSideWidget();
        Direction right = FACING.getCounterClockWise();
        casings.add(K.above());
        casings.add(K.above().relative(right));
        casings.add(K.relative(right));
        casings.add(K.below());
        casings.add(K.below().relative(right));

        // FBO scene: transparent clear lets EMI's own background show through.
        scene = new SceneWidget(3, 3, 150, 150, backing, true);
        scene.setRenderFacing(false);
        scene.setRenderSelect(false);
        scene.setHoverTips(false);
        scene.setClearColor(0x00000000);
        scene.useCacheBuffer();
        addWidget(scene);

        String title = Component.translatable("block.coint_economy.exchanger").getString();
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
                "3D модель: вкл/выкл (OFF — показать блоки для постройки)"));
        addWidget(modelButton);

        ButtonWidget layerButton = new ButtonWidget(132, 36, 25, 18,
                new GuiTextureGroup(ColorPattern.T_GRAY.rectTexture(),
                        new TextTexture("ALL").setSupplier(this::layerLabel)),
                data -> {
                    if (showModel) {
                        showModel = false;
                        layer = 0;
                    } else {
                        layer = layer >= 2 ? -1 : layer + 1;
                    }
                    refreshScene();
                });
        layerButton.setHoverBorderTexture(1, -1);
        layerButton.setHoverTooltips(Component.literal("Слои: все / 1 / 2 / 3"));
        addWidget(layerButton);

        addWidget(new ImageWidget(3, 142, 150, 10,
                new TextTexture("Контроллер ×1 · Корпус (MV) ×5", 0xFFB8C6DC)
                        .setType(TextTexture.TextType.NORMAL)
                        .setWidth(150)
                        .setDropShadow(true)));

        refreshScene();
    }

    private String modelLabel() {
        return showModel ? "3D" : "OFF";
    }

    private String layerLabel() {
        return layer < 0 ? "ALL" : String.valueOf(layer + 1);
    }

    private void refreshScene() {
        Block hull = ExchangerBlock.mvHull();
        BlockState hullState = hull != null ? hull.defaultBlockState()
                : Blocks.IRON_BLOCK.defaultBlockState();
        BlockState controllerState = TradeRegistry.EXCHANGER.get().defaultBlockState()
                .setValue(ExchangerBlock.FACING, FACING)
                .setValue(ExchangerBlock.FORMED, showModel);

        backing.renderedBlocks.clear();
        backing.blockEntities.clear();
        for (BlockPos pos : casings) {
            backing.addBlock(pos, BlockInfo.fromBlockState(hullState));
        }
        backing.addBlock(K, BlockInfo.fromBlockState(controllerState));
        try {
            ExchangerBlockEntity be = new ExchangerBlockEntity(K, controllerState);
            be.setLevel(backing);
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("DispSync", true);
            tag.putString("OwnerName", "COINT");
            tag.putBoolean("MeOnline", true);
            tag.putLong("GluonBalance", 150_000L);
            tag.putLong("GoodsCount", 6L);
            be.load(tag);
            backing.blockEntities.put(K, be);
        } catch (Throwable ignored) {
            // preview still works without the terminal board
        }

        List<BlockPos> visible = new ArrayList<>();
        if (showModel) {
            visible.add(K);
        } else {
            int baseY = K.getY() - 1;
            // controller sits in the middle layer (index 1)
            if (layer < 0 || layer == 1) {
                visible.add(K);
            }
            for (BlockPos pos : casings) {
                if (layer < 0 || pos.getY() == baseY + layer) {
                    visible.add(pos);
                }
            }
        }
        try {
            if (scene.getRenderer() != null) {
                scene.getRenderer().renderedBlocksMap.clear();
            }
            scene.setRenderedCore(visible);
            scene.setCenter(CENTER);
            scene.setZoom(6.1F);
            scene.needCompileCache();
        } catch (Throwable ignored) {
            // scene not initialised yet; next draw retries
        }
    }
}
