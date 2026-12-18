package com.coint.economy.trade;

import com.coint.economy.CointEconomyMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registration of the trading console block, its item and block entity.
 *
 * <p>The block is a console to the server trade network, linked to the owner's ME network. It has
 * no container menu: the whole UI is the ModernUI terminal fed by packets.</p>
 */
public final class TradeRegistry {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, CointEconomyMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CointEconomyMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CointEconomyMod.MOD_ID);

    public static final RegistryObject<Block> EXCHANGER = BLOCKS.register("exchanger",
            () -> new ExchangerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final RegistryObject<Item> EXCHANGER_ITEM = ITEMS.register("exchanger",
            () -> new BlockItem(EXCHANGER.get(), new Item.Properties()));

    /** Bought from the Engineer NPC; consumed by the controller crafting recipe. */
    public static final RegistryObject<Item> TRADE_TOKEN = ITEMS.register("trade_token",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack,
                                            @javax.annotation.Nullable net.minecraft.world.level.Level level,
                                            java.util.List<Component> tooltip,
                                            net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, level, tooltip, flag);
                    tooltip.add(Component.translatable("item.coint_economy.trade_token.desc")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                    tooltip.add(Component.translatable("item.coint_economy.trade_token.source")
                            .withStyle(net.minecraft.ChatFormatting.YELLOW));
                }
            });

    public static final RegistryObject<BlockEntityType<ExchangerBlockEntity>> EXCHANGER_BE =
            BLOCK_ENTITIES.register("exchanger",
                    () -> BlockEntityType.Builder.of(ExchangerBlockEntity::new, EXCHANGER.get())
                            .build(null));

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CointEconomyMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.coint_economy"))
                    .icon(() -> new ItemStack(EXCHANGER_ITEM.get()))
                    .displayItems((params, output) -> {
                        output.accept(EXCHANGER_ITEM.get());
                        output.accept(TRADE_TOKEN.get());
                    })
                    .build());

    private TradeRegistry() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
    }
}
