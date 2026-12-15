package com.coint.recipes;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gtolib.api.machine.mana.feature.IManaMultiblock;
import com.gtolib.api.machine.mana.trait.ManaTrait;
import com.gtolib.api.machine.multiblock.NoEnergyMultiblockMachine;
import com.gtolib.api.misc.ManaContainerList;

/**
 * Mana-powered COINT multiblock controller.
 *
 * <p>Mirrors GTOCore's {@code ManaMultiblockMachine}: no EU energy hatch is
 * needed; mana is pulled from {@code GTOPartAbility.INPUT_MANA} hatches through
 * the multiblock's {@link ManaTrait} and spent by the recipe's
 * {@code MANARecipeExtension}.</p>
 */
public class CointManaMultiblockMachine extends NoEnergyMultiblockMachine implements IManaMultiblock {
    private final ManaTrait manaTrait;

    public CointManaMultiblockMachine(MetaMachineBlockEntity holder, Object... args) {
        super(holder);
        this.manaTrait = new ManaTrait(this);
    }

    @Override
    public ManaContainerList getManaContainer() {
        return manaTrait.getManaContainers();
    }

    @Override
    public boolean isGeneratorMana() {
        return false;
    }
}
