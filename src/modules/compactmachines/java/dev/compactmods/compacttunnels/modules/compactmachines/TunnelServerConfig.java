package dev.compactmods.compacttunnels.modules.compactmachines;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class TunnelServerConfig {
  public static final ModConfigSpec SPEC;

  private static final ModConfigSpec.BooleanValue ALLOW_RADIOACTIVE_CHEMICALS;

  static {
    final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

    builder.translation("config.compacttunnels.chemicals").push("chemicals");
    ALLOW_RADIOACTIVE_CHEMICALS =
        builder
            .translation("config.compacttunnels.chemicals.allow_radioactive")
            .comment(
                "Allow radioactive Mekanism chemicals to pass through a tunnel.",
                "Default disallows radioactive chemicals; radioactive items are unaffected.")
            .define("allow_radioactive", false);
    builder.pop();

    SPEC = builder.build();
  }

  private TunnelServerConfig() {}

  public static boolean allowRadioactiveChemicals() {
    return ALLOW_RADIOACTIVE_CHEMICALS.get();
  }

  public static void setAllowRadioactiveChemicals(boolean allow) {
    ALLOW_RADIOACTIVE_CHEMICALS.set(allow);
    ALLOW_RADIOACTIVE_CHEMICALS.save();

  }
}
