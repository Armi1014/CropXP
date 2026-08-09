package net.laslow.cropxp.neoforge.client.gui;

import java.util.Arrays;
import java.util.List;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.config.ConfigEditorModel;
import net.laslow.cropxp.config.CropXPConfig;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.laslow.cropxp.neoforge.client.NeoForgeClientTransport;
import net.laslow.cropxp.neoforge.client.NeoForgeLocalConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CropXPConfigScreen extends Screen {
    private static final Component TITLE = Component.literal("CropXP Configuration");
    private static final int FIELD_HEIGHT = 20;

    private final Screen parent;
    private final boolean localMode;
    private ConfigEditorModel model = ConfigEditorModel.unavailable("Requesting the server configuration...");
    private boolean requested;
    private String status = "Requesting the server configuration...";

    private EditBox minimumXp;
    private EditBox maximumXp;
    private EditBox chance;
    private EditBox overrides;
    private Button saveButton;

    public CropXPConfigScreen(Screen parent) {
        this(parent, false);
    }

    private CropXPConfigScreen(Screen parent, boolean localMode) {
        super(TITLE);
        this.parent = parent;
        this.localMode = localMode;
        if (localMode) {
            loadLocalSnapshot();
        }
    }

    public static CropXPConfigScreen local(Screen parent) {
        return new CropXPConfigScreen(parent, true);
    }

    @Override
    protected void init() {
        int top = contentTop();
        int left = Math.max(12, width / 2 - 155);
        int right = width / 2 + 8;
        int halfWidth = 147;

        CropXPConfig draft = model.draft();
        addToggle("Enabled", left, top + 24, halfWidth, draft.enabled, value -> draft.enabled = value);
        addToggle(
            "Automatic CropBlock detection",
            right,
            top + 24,
            halfWidth,
            draft.automaticCropBlockDetection,
            value -> draft.automaticCropBlockDetection = value
        );
        addToggle("XP on break", left, top + 48, halfWidth, draft.awardOnBreak, value -> draft.awardOnBreak = value);
        addToggle(
            "XP on right-click harvest",
            right,
            top + 48,
            halfWidth,
            draft.awardOnRightClick,
            value -> draft.awardOnRightClick = value
        );
        addToggle("Allow Creative players", left, top + 72, halfWidth, draft.allowCreative, value -> draft.allowCreative = value);

        minimumXp = addField(left, top + 107, 70, Integer.toString(draft.xp.min), 6);
        maximumXp = addField(left + 84, top + 107, 70, Integer.toString(draft.xp.max), 6);
        chance = addField(right, top + 107, halfWidth, formatPercentage(draft.chance), 16);
        overrides = addField(left, top + 150, halfWidth * 2 + 16, model.overridesJson(), CropXPCommon.MAX_CONFIG_BYTES);

        int buttonsY = Math.min(height - 30, top + 189);
        saveButton = addRenderableWidget(Button.builder(Component.literal("Save"), ignored -> save())
            .bounds(width / 2 - 102, buttonsY, 98, FIELD_HEIGHT)
            .build());
        addRenderableWidget(Button.builder(Component.literal("Done"), ignored -> onClose())
            .bounds(width / 2 + 4, buttonsY, 98, FIELD_HEIGHT)
            .build());

        updateEditability();
        if (!localMode) {
            requestSnapshotIfNeeded();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.21.11 renders the screen blur before calling render(); requesting it
        // again throws "Can only blur once per frame". A plain backdrop works on
        // both supported NeoForge GUI generations.
        graphics.fill(0, 0, width, height, 0xC0101010);
        super.render(graphics, mouseX, mouseY, partialTick);
        int top = contentTop();
        graphics.drawCenteredString(font, title, width / 2, top, 0xFFFFFFFF);

        int left = Math.max(12, width / 2 - 155);
        int right = width / 2 + 8;
        graphics.drawString(font, Component.literal("Minimum XP"), left, top + 94, 0xFFA0A0A0);
        graphics.drawString(font, Component.literal("Maximum XP"), left + 84, top + 94, 0xFFA0A0A0);
        graphics.drawString(font, Component.literal("Reward chance (0–100%)"), right, top + 94, 0xFFA0A0A0);
        graphics.drawString(
            font,
            Component.literal("Advanced per-crop overrides (JSON chance uses 0–1)"),
            left,
            top + 137,
            0xFFA0A0A0
        );

        if (status != null && !status.isBlank()) {
            int color = status.startsWith("Saved") ? 0xFF55FF55 : 0xFFFFAA55;
            graphics.drawCenteredString(font, status, width / 2, Math.min(height - 44, top + 176), color);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private void requestSnapshotIfNeeded() {
        if (requested) {
            return;
        }
        requested = true;

        if (Minecraft.getInstance().getConnection() == null) {
            setUnavailable("Join a world or server to view the authoritative CropXP configuration.");
        } else if (!NeoForgeClientTransport.requestConfig()) {
            setUnavailable("This server does not expose the CropXP configuration channel.");
        }
    }

    private void save() {
        if (!model.canEdit()) {
            status = model.unavailableReason() == null
                ? "This configuration is read-only."
                : model.unavailableReason();
            return;
        }

        try {
            CropXPConfig draft = model.draft();
            draft.xp.min = Integer.parseInt(minimumXp.getValue().trim());
            draft.xp.max = Integer.parseInt(maximumXp.getValue().trim());
            draft.chance = Double.parseDouble(chance.getValue().trim()) / 100.0D;

            List<String> overrideErrors = model.replaceOverrides(overrides.getValue());
            if (!overrideErrors.isEmpty()) {
                status = overrideErrors.getFirst();
                return;
            }
            List<String> errors = model.validate();
            if (!errors.isEmpty()) {
                status = errors.getFirst();
                return;
            }

            String json = model.canonicalJson();
            if (localMode) {
                CropXPConfigManager.UpdateResult result = NeoForgeLocalConfig.save(model.revision(), json);
                applyResult(
                    result.success(),
                    result.revision(),
                    result.json(),
                    result.message(),
                    String.join("\n", result.warnings())
                );
                return;
            }
            if (!NeoForgeClientTransport.sendUpdate(model.revision(), json)) {
                status = "The server no longer exposes the CropXP update channel.";
                return;
            }
            status = "Saving...";
            saveButton.active = false;
        } catch (NumberFormatException exception) {
            status = "XP values must be whole numbers and chance must be from 0 to 100%.";
        } catch (RuntimeException exception) {
            status = safeMessage(exception);
        }
    }

    private void addToggle(String label, int x, int y, int maxWidth, boolean selected, BooleanSetter setter) {
        Checkbox checkbox = Checkbox.builder(Component.literal(label), font)
            .pos(x, y)
            .maxWidth(maxWidth)
            .selected(selected)
            .onValueChange((ignored, value) -> setter.set(value))
            .build();
        checkbox.active = model.canEdit();
        addRenderableWidget(checkbox);
    }

    private EditBox addField(int x, int y, int fieldWidth, String value, int maxLength) {
        EditBox field = new EditBox(font, x, y, fieldWidth, FIELD_HEIGHT, Component.empty());
        field.setMaxLength(maxLength);
        field.setValue(value);
        field.setEditable(model.canEdit());
        addRenderableWidget(field);
        return field;
    }

    private void updateEditability() {
        boolean editable = model.canEdit();
        if (minimumXp != null) {
            minimumXp.setEditable(editable);
            maximumXp.setEditable(editable);
            chance.setEditable(editable);
            overrides.setEditable(editable);
        }
        if (saveButton != null) {
            saveButton.active = editable;
        }
    }

    private void setUnavailable(String reason) {
        model = ConfigEditorModel.unavailable(reason);
        status = reason;
        updateEditability();
    }

    private void loadLocalSnapshot() {
        try {
            CropXPConfigManager.Snapshot snapshot = NeoForgeLocalConfig.snapshot();
            model = ConfigEditorModel.fromSnapshot(snapshot);
            status = snapshot.unavailableReason() == null
                ? "Local configuration loaded. Changes apply to singleplayer worlds."
                : snapshot.unavailableReason();
            requested = true;
        } catch (RuntimeException exception) {
            setUnavailable("Could not load the local CropXP configuration: " + safeMessage(exception));
        }
    }

    private void applySnapshot(long revision, boolean canEdit, String json, String warnings, String unavailableReason) {
        try {
            String reason = emptyToNull(unavailableReason);
            CropXPConfigManager.Snapshot snapshot = new CropXPConfigManager.Snapshot(
                json,
                revision,
                canEdit,
                splitWarnings(warnings),
                reason
            );
            model = ConfigEditorModel.fromSnapshot(snapshot);
            status = reason != null
                ? reason
                : warnings == null || warnings.isBlank()
                    ? canEdit
                        ? "Singleplayer configuration loaded. You may edit and save."
                        : "Read-only. Edit config/cropxp.json on the dedicated server, then restart it."
                    : warnings.lines().findFirst().orElse("");
            requested = true;
            rebuildWidgets();
        } catch (RuntimeException exception) {
            setUnavailable("The server sent an invalid CropXP configuration: " + safeMessage(exception));
        }
    }

    private void applyResult(boolean success, long revision, String json, String message, String warnings) {
        if (!success) {
            status = message == null || message.isBlank() ? "The server rejected the configuration." : message;
            updateEditability();
            return;
        }
        applySnapshot(revision, true, json, warnings, "");
        status = message == null || message.isBlank() ? "Saved." : "Saved: " + message;
    }

    public static void receiveSnapshot(long revision, boolean canEdit, String json, String warnings, String unavailableReason) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof CropXPConfigScreen screen && !screen.localMode) {
            screen.applySnapshot(revision, canEdit, json, warnings, unavailableReason);
            return;
        }

        CropXPConfigScreen screen = new CropXPConfigScreen(minecraft.screen);
        minecraft.setScreen(screen);
        screen.applySnapshot(revision, canEdit, json, warnings, unavailableReason);
    }

    public static void receiveResult(boolean success, long revision, String json, String message, String warnings) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof CropXPConfigScreen screen && !screen.localMode) {
            screen.applyResult(success, revision, json, message, warnings);
        }
    }

    private static List<String> splitWarnings(String warnings) {
        return warnings == null || warnings.isBlank() ? List.of() : Arrays.asList(warnings.split("\\R"));
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private int contentTop() {
        return Math.max(14, (height - 230) / 2);
    }

    private static String formatPercentage(double chance) {
        double percentage = chance * 100.0D;
        return percentage == Math.rint(percentage)
            ? Long.toString(Math.round(percentage))
            : Double.toString(percentage);
    }

    @FunctionalInterface
    private interface BooleanSetter {
        void set(boolean value);
    }
}
