package dev.waterclient.mixin;

import dev.waterclient.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Swaps your own name in drawn text. Nothing sent to the server changes. */
@Mixin(StringDecomposer.class)
public abstract class StringDecomposerMixin {
    @ModifyVariable(method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String waterclient$fakeName(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getUser() == null || !Config.on("name.spoof")) return text;
        String real = mc.getUser().getName();
        return real.isEmpty() ? text : text.replace(real, Config.text("name.text"));
    }
}
