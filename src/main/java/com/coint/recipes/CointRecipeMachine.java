package com.coint.recipes;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;

/** Generic GT-style multiblock controller for the COINT recipe machines. */
public class CointRecipeMachine extends WorkableElectricMultiblockMachine {
    public CointRecipeMachine(MetaMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }
}
