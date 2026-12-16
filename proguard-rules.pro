#
# COINT — ProGuard rules for the release jar.
#
# The obfuscated jar is produced *after* the normal `jar` task: sources, `runClient`
# and debug builds keep the plain, readable jar. Only what is copied into the
# modpack (dev33 / dev33TEST) is processed by these rules.
#
# Keep rules below exist because the mod resolves some of its own classes and
# members by name (reflection bridges between the three former modules), because
# Forge looks up event handlers by method name, and because Gson serialises
# contract fields by name into config/coint_ui/contracts.json.
#

# Shrinking/optimising would remove classes only reachable through reflection.
-dontshrink
-dontoptimize

# NOTE: do not add -dontpreverify here. Java 7+ class files must keep valid
# StackMapTable frames; without them Forge dies with
# "VerifyError: Expecting a stackmap frame at branch target".

-dontnote
-dontwarn **
-ignorewarnings
-verbose

# The jar is opened on Windows too: a.class / A.class would collide there.
-dontusemixedcaseclassnames

-printmapping build/proguard/mapping.txt
-printseeds build/proguard/seeds.txt

# Annotations and generic signatures are read by Forge, Mixin, GeckoLib and Gson.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions,MethodParameters,Record,PermittedSubclasses,SourceFile,LineNumberTable

# ------------------------------------------------------------------ Forge entry points

# The single @Mod class. Forge instantiates it reflectively.
-keep class com.coint.ui.CointUiMod { *; }
-keep @net.minecraftforge.fml.common.Mod class * { public <init>(); }

# Forge's event bus finds handlers by method name via reflection.
-keepclassmembers class * {
    @net.minecraftforge.eventbus.api.SubscribeEvent <methods>;
}

# Mixin config (coint_ui.mixins.json) refers to classes by their exact name.
-keep class com.coint.ui.mixin.** { *; }

# ------------------------------------------------------------------ public API

# Documented integration points; other plugins load these with Class.forName.
-keep class com.coint.ui.api.** { *; }
# CointCoreGTO hooks this method to attach its lobby login marker.
-keep class com.coint.ui.client.menu.CointServerStatus {
    public static void connect(boolean, net.minecraft.client.gui.screens.Screen);
}
-keep class com.coint.economy.api.** { *; }
-keep class com.coint.cosmetics.api.** { *; }

# ------------------------------------------------------------------ reflective bridges

# CointCommand#protocolOf and the /coint status output address these classes by name.
-keep class com.coint.ui.network.BpNetwork { *; }
-keep class com.coint.ui.network.NpcNetwork { *; }
-keep class com.coint.economy.network.EconomyNetwork { *; }
-keep class com.coint.cosmetics.network.CosmeticNetwork { *; }

# CointCommand#attach, /coint status, NpcTiers and the cosmetics/economy bridges
# resolve these classes and their static members by name.
-keep class com.coint.economy.command.EconomyCommands { *; }
-keep class com.coint.economy.pricecalc.PriceCalcCommands { *; }
-keep class com.coint.cosmetics.command.CosmeticCommands { *; }
-keep class com.coint.economy.economy.EconomyConfig { *; }
-keep class com.coint.economy.economy.PriceRegistry { *; }
-keep class com.coint.economy.trade.TradeTiers { *; }
-keep class com.coint.cosmetics.client.ClientCosmeticCache { *; }

# ------------------------------------------------------------------ enums

# Enum constants are persisted by name: ledger rows (LedgerEntry.Type.valueOf),
# achievements, quests and cosmetic rarity all call name() and write it to NBT/JSON.
# Renaming the constants would silently corrupt saved player data.
-keepclassmembers enum * { *; }

# ------------------------------------------------------------------ radio natives\n# LavaPlayer ADTS reader + native fdk-aac decoder used by the radio player.\n-keep class com.sedmelluq.** { *; }\n\n# ------------------------------------------------------------------ Gson data model

# Field names are the on-disk JSON schema of config/coint_ui/contracts.json.
# Class names may still be obfuscated, but fields must keep their names.
-keepclassmembers class com.coint.ui.npc.ContractStore$Payload { <fields>; }
-keepclassmembers class com.coint.ui.npc.ContractDef { <fields>; }
-keepclassmembers class com.coint.ui.npc.ContractDef$* { <fields>; }

# config/coint_ui-client.json is also read by the economy/cosmetics modules by key name
# (font, uiScalePct, textSize, ...). Renaming these fields silently reset every setting.
-keepclassmembers class com.coint.ui.client.ClientPrefs$Data { <fields>; }
