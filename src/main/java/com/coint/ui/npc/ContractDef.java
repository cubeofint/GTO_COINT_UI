package com.coint.ui.npc;

import java.util.ArrayList;
import java.util.List;

/**
 * Editable contract definition stored in {@code config/coint_ui/contracts.json}.
 *
 * <p>Item requirements and rewards keep the full item NBT as an SNBT string, so enchanted books,
 * GT data items and damaged tools survive a round-trip. Fluid requirements store the fluid id and
 * the required amount in mB.</p>
 */
public final class ContractDef {
    public String id = "";
    public String npc = "Engineer";
    /** Generator kind of a seeded built-in (e.g. {@code chem_acid}); custom entries use "custom". */
    public String kind = "custom";
    /** {@code SYSTEM} for seeded built-ins, {@code CUSTOM} for admin-added entries. */
    public String origin = "";
    public String title = "";
    public String description = "";
    public String minEra = "LV";
    public boolean enabled = true;
    public int weight = 1;
    public int xp = 100;
    public int gluons = 50;
    public List<Requirement> requirements = new ArrayList<>();
    public List<String> rewardItems = new ArrayList<>();

    public static final class Requirement {
        /** Full ItemStack as SNBT, empty for fluid requirements. */
        public String stack = "";
        /** Fluid id (e.g. {@code gtceu:sulfuric_acid}), empty for item requirements. */
        public String fluid = "";
        /** Item count or fluid amount in mB. */
        public int amount = 1;
    }

    public boolean isSystem() {
        if ("SYSTEM".equalsIgnoreCase(origin)) return true;
        if ("CUSTOM".equalsIgnoreCase(origin)) return false;
        return id != null && id.startsWith("builtin_");
    }

    public ContractDef copy() {        ContractDef out = new ContractDef();
        out.id = id;
        out.npc = npc;
        out.kind = kind;
        out.origin = origin;
        out.title = title;
        out.description = description;
        out.minEra = minEra;
        out.enabled = enabled;
        out.weight = weight;
        out.xp = xp;
        out.gluons = gluons;
        for (Requirement req : requirements) {
            Requirement copy = new Requirement();
            copy.stack = req.stack;
            copy.fluid = req.fluid;
            copy.amount = req.amount;
            out.requirements.add(copy);
        }
        out.rewardItems = new ArrayList<>(rewardItems);
        return out;
    }
}
