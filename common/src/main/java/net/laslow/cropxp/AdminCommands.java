package net.laslow.cropxp;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

public final class AdminCommands {
    private AdminCommands() {}

    public static <S> LiteralArgumentBuilder<S> attach(
        LiteralArgumentBuilder<S> root, Predicate<S> owner,
        BiConsumer<S, String> feedback, BiConsumer<S, String> failure
    ) {
        return root.then(LiteralArgumentBuilder.<S>literal("reload").requires(owner).executes(context -> {
            var config = CropXPServices.config();
            if (!config.reload()) {
                failure.accept(context.getSource(),
                    "CropXP could not reload config/cropxp.json. Active settings unchanged. Check the server log.");
                return 0;
            }
            feedback.accept(context.getSource(), "Reloaded config/cropxp.json. " + config.diagnostics());
            return 1;
        })).then(LiteralArgumentBuilder.<S>literal("debug").requires(owner).executes(context -> {
            feedback.accept(context.getSource(), CropXPServices.config().diagnostics());
            return 1;
        }));
    }
}
