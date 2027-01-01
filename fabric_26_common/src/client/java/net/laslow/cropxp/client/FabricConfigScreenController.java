package net.laslow.cropxp.client;

import java.util.List;
import java.util.Optional;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.laslow.cropxp.FabricCropRules;
import net.laslow.cropxp.FabricCropXPClientNetworking;
import net.laslow.cropxp.config.ConfigEditorModel;
import net.laslow.cropxp.config.CropXPLocalConfig;
import net.laslow.cropxp.config.CropXPConfig;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class FabricConfigScreenController {
    private static final CropXPLocalConfig LOCAL = new CropXPLocalConfig(
        FabricLoader.getInstance().getConfigDir(),
        FabricCropRules::inspect,
        message -> System.err.println("[CropXP] " + message)
    );
    private static Screen requestedParent;
    private static Screen activeParent;
    private static Runnable pendingError;

    static void showPendingError() {
        if (pendingError != null) {
            Runnable show = pendingError;
            pendingError = null;
            show.run();
        }
    }

    // Cloth closes the editor after running the save callback. Reopen the draft
    // on the next client tick so errors are also visible from the title screen.
    private static void localError(Screen parent, ConfigEditorModel model, String message) {
        pendingError = () -> {
            Minecraft client = Minecraft.getInstance();
            ScreenAccess.open(client, build(parent, model, List.of("Save failed: " + message), true));
        };
    }

    private FabricConfigScreenController() {
    }

    public static void clear() {
        requestedParent = null;
        activeParent = null;
        pendingError = null;
    }

    public static Screen createRequestingScreen(Screen parent) {
        requestedParent = parent;
        activeParent = parent;
        String reason;
        if (Minecraft.getInstance().getConnection() == null) {
            reason = "Join a world or server to view its authoritative CropXP configuration.";
        } else if (!FabricCropXPClientNetworking.requestSnapshot()) {
            reason = "The connected server does not provide the CropXP configuration channel.";
        } else {
            reason = "Requesting the authoritative configuration from the server...";
        }
        return build(parent, ConfigEditorModel.unavailable(reason), List.of(), false);
    }

    public static Screen createLocalScreen(Screen parent) {
        activeParent = parent;
        try {
            CropXPConfigManager.Snapshot snapshot = LOCAL.snapshot();
            return build(parent, ConfigEditorModel.fromSnapshot(snapshot), snapshot.warnings(), true);
        } catch (RuntimeException exception) {
            String message = exception.getMessage();
            return build(
                parent,
                ConfigEditorModel.unavailable(
                    "Could not load the local CropXP configuration: "
                        + (message == null || message.isBlank() ? exception.getClass().getSimpleName() : message)
                ),
                List.of(),
                true
            );
        }
    }

    public static void openSnapshot(String json, long revision, boolean canEdit, String warningText, String unavailableReason) {
        Minecraft client = Minecraft.getInstance();
        Screen parent = requestedParent != null ? requestedParent : ScreenAccess.current(client);
        requestedParent = null;
        activeParent = parent;
        CropXPConfigManager.Snapshot snapshot = new CropXPConfigManager.Snapshot(
                json,
                revision,
                canEdit,
                warningText == null || warningText.isBlank() ? List.of() : List.of(warningText),
                unavailableReason == null || unavailableReason.isBlank() ? null : unavailableReason
            );
        ConfigEditorModel model;
        try {
            model = ConfigEditorModel.fromSnapshot(snapshot);
        } catch (RuntimeException exception) {
            String message = exception.getMessage();
            model = ConfigEditorModel.unavailable(
                "The server sent an invalid CropXP configuration: "
                    + (message == null || message.isBlank() ? exception.getClass().getSimpleName() : message)
            );
        }
        ScreenAccess.open(client, build(parent, model, snapshot.warnings(), false));
    }

    public static void handleSaveResult(boolean success, String message) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.sendSystemMessage(Component.literal(message));
        }
        if (success) {
            requestedParent = activeParent;
            FabricCropXPClientNetworking.requestSnapshot();
        }
    }

    private static Screen build(Screen parent, ConfigEditorModel model, List<String> warnings, boolean localMode) {
        CropXPConfig draft = model.draft();
        ConfigBuilder builder = ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Component.literal("CropXP Configuration"))
            .setEditable(model.canEdit());
        ConfigEntryBuilder entries = builder.entryBuilder();
        ConfigCategory general = builder.getOrCreateCategory(Component.literal("General"));

        if (model.unavailableReason() != null) {
            general.addEntry(entries.startTextDescription(Component.literal(model.unavailableReason())).build());
        } else if (!model.canEdit()) {
            general.addEntry(entries.startTextDescription(Component.literal(
                "Read-only on dedicated servers. Edit config/cropxp.json on the server, then run /cropxp reload."
            )).build());
        }
        for (String warning : warnings) {
            general.addEntry(entries.startTextDescription(Component.literal("Warning: " + warning)).build());
        }

        general.addEntry(entries.startBooleanToggle(Component.literal("Enabled"), draft.enabled)
            .setDefaultValue(true)
            .setSaveConsumer(value -> draft.enabled = value)
            .build());
        var minimum = entries.startIntField(Component.literal("Minimum XP"), draft.xp.min)
            .setDefaultValue(1)
            .setMin(1)
            .setMax(1_000)
            .setSaveConsumer(value -> draft.xp.min = value)
            .build();
        general.addEntry(minimum);
        var maximum = entries.startIntField(Component.literal("Maximum XP"), draft.xp.max)
            .setDefaultValue(3)
            .setMin(1)
            .setMax(1_000)
            .setErrorSupplier(value -> value != null && minimum.getValue() != null && value < minimum.getValue() ? Optional.of(Component.literal("Maximum XP cannot be below minimum XP.")) : Optional.empty())
            .setSaveConsumer(value -> draft.xp.max = value)
            .build();
        general.addEntry(maximum);
        general.addEntry(entries.startDoubleField(Component.literal("Reward chance (%)"), draft.chance * 100.0D)
            .setDefaultValue(100.0D)
            .setMin(0.0D)
            .setMax(100.0D)
            .setTooltip(Component.literal("0% never rewards; 100% always rewards."))
            .setSaveConsumer(value -> draft.chance = value / 100.0D)
            .build());
        general.addEntry(entries.startBooleanToggle(Component.literal("Reward Creative players"), draft.allowCreative)
            .setDefaultValue(false)
            .setSaveConsumer(value -> draft.allowCreative = value)
            .build());
        general.addEntry(entries.startBooleanToggle(Component.literal("Reward crop breaking"), draft.awardOnBreak)
            .setDefaultValue(true)
            .setSaveConsumer(value -> draft.awardOnBreak = value)
            .build());
        general.addEntry(entries.startBooleanToggle(Component.literal("Reward right-click harvesting"), draft.awardOnRightClick)
            .setDefaultValue(true)
            .setSaveConsumer(value -> draft.awardOnRightClick = value)
            .build());
        general.addEntry(entries.startBooleanToggle(Component.literal("Detect CropBlock crops automatically"), draft.automaticCropBlockDetection)
            .setDefaultValue(true)
            .setSaveConsumer(value -> draft.automaticCropBlockDetection = value)
            .build());

        ConfigCategory crops = builder.getOrCreateCategory(Component.literal("Crop Overrides"));
        crops.addEntry(entries.startTextDescription(Component.literal(
            "JSON keyed by block ID. Fields: enabled, xpMin, xpMax, chance (0-1), matureState."
        )).build());
        crops.addEntry(entries.startStrField(Component.literal("Overrides JSON"), model.overridesJson())
            .setDefaultValue("{}")
            .setErrorSupplier(value -> {
                List<String> errors = ConfigEditorModel.validateOverrides(value, minimum.getValue(), maximum.getValue());
                return errors.isEmpty() ? Optional.empty() : Optional.of(Component.literal(errors.get(0)));
            })
            .setSaveConsumer(model::replaceOverrides)
            .build());

        builder.setSavingRunnable(() -> {
            if (!model.canEdit()) {
                return;
            }
            try {
                String json = model.canonicalJson();
                if (localMode) {
                    CropXPConfigManager.UpdateResult result = LOCAL.save(model.revision(), json);
                    if (!result.success()) {
                        localError(parent, model, result.message());
                    }
                } else {
                    FabricCropXPClientNetworking.sendUpdate(model.revision(), json);
                }
            } catch (RuntimeException exception) {
                if (localMode) {
                    localError(parent, model, exception.getMessage());
                } else {
                    handleSaveResult(false, exception.getMessage());
                }
            }
        });
        return builder.build();
    }
}
