package net.laslow.cropxp.forge.client;

import java.util.ArrayList;
import java.util.List;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.client.ScreenAccess;
import net.laslow.cropxp.config.ConfigEditorModel;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ForgeCropXPConfigScreen extends Screen {
    private static final int TEXT_COLOR = 0xFFFFFF;
    private static final int MUTED_TEXT_COLOR = 0xA0A0A0;
    private static final int ERROR_COLOR = 0xFF7777;
    private static final int SUCCESS_COLOR = 0x77FF77;

    private final Screen parent;
    private final boolean remoteMode;
    private ConfigEditorModel model;
    private List<String> warnings;
    private EditBox minimumXp;
    private EditBox maximumXp;
    private EditBox chance;
    private MultiLineEditBox cropOverrides;
    private Button saveButton;
    private StringWidget statusWidget;
    private String status;
    private int statusColor = MUTED_TEXT_COLOR;

    public ForgeCropXPConfigScreen(Screen parent, ConfigEditorModel model, List<String> warnings) {
        this(parent, model, warnings, true);
    }

    public ForgeCropXPConfigScreen(Screen parent, ConfigEditorModel model, List<String> warnings, boolean remoteMode) {
        super(Component.literal("CropXP Configuration"));
        this.parent = parent;
        this.remoteMode = remoteMode;
        this.model = model;
        this.warnings = List.copyOf(warnings);
        this.status = model.unavailableReason();
        if (status == null && !warnings.isEmpty()) {
            status = warnings.get(0);
        } else if (status == null && remoteMode && !model.canEdit()) {
            status = "Read-only. Edit config/cropxp.json on the dedicated server, then run /cropxp reload.";
        }
    }

    @Override
    protected void init() {
        int contentWidth = Math.min(440, Math.max(280, width - 32));
        int left = (width - contentWidth) / 2;
        int gap = 6;
        int halfWidth = (contentWidth - gap) / 2;
        boolean editable = model.canEdit();

        int titleWidth = font.width(title);
        addRenderableWidget(new StringWidget((width - titleWidth) / 2, 10, titleWidth, 9, title, font));
        if (status != null && !status.isBlank()) {
            String visibleStatus = font.plainSubstrByWidth(status, Math.max(40, width - 32));
            int statusWidth = font.width(visibleStatus);
            statusWidget = new StringWidget((width - statusWidth) / 2, 25, statusWidth, 9,
                Component.literal(visibleStatus), font);
            addRenderableWidget(statusWidget);
        }

        CycleButton<Boolean> enabled = CycleButton.onOffBuilder(model.draft().enabled)
            .create(left, 40, halfWidth, 20, Component.literal("Enabled"),
                (button, value) -> model.draft().enabled = value);
        CycleButton<Boolean> allowCreative = CycleButton.onOffBuilder(model.draft().allowCreative)
            .create(left + halfWidth + gap, 40, halfWidth, 20, Component.literal("Creative players"),
                (button, value) -> model.draft().allowCreative = value);
        CycleButton<Boolean> awardOnBreak = CycleButton.onOffBuilder(model.draft().awardOnBreak)
            .create(left, 64, halfWidth, 20, Component.literal("Break harvesting"),
                (button, value) -> model.draft().awardOnBreak = value);
        CycleButton<Boolean> awardOnRightClick = CycleButton.onOffBuilder(model.draft().awardOnRightClick)
            .create(left + halfWidth + gap, 64, halfWidth, 20, Component.literal("Right-click harvesting"),
                (button, value) -> model.draft().awardOnRightClick = value);
        CycleButton<Boolean> automaticDetection = CycleButton.onOffBuilder(model.draft().automaticCropBlockDetection)
            .create(left, 88, contentWidth, 20, Component.literal("Automatic CropBlock detection"),
                (button, value) -> model.draft().automaticCropBlockDetection = value);
        enabled.active = editable;
        allowCreative.active = editable;
        awardOnBreak.active = editable;
        awardOnRightClick.active = editable;
        automaticDetection.active = editable;
        addRenderableWidget(enabled);
        addRenderableWidget(allowCreative);
        addRenderableWidget(awardOnBreak);
        addRenderableWidget(awardOnRightClick);
        addRenderableWidget(automaticDetection);

        int fieldGap = 6;
        int fieldWidth = (contentWidth - fieldGap * 2) / 3;
        addRenderableWidget(label(left, 115, "Minimum XP"));
        addRenderableWidget(label(left + fieldWidth + fieldGap, 115, "Maximum XP"));
        addRenderableWidget(label(left + (fieldWidth + fieldGap) * 2, 115, "Chance (0-100%)"));
        minimumXp = numericField(left, 126, fieldWidth, Integer.toString(model.draft().xp.min), editable);
        maximumXp = numericField(left + fieldWidth + fieldGap, 126, fieldWidth,
            Integer.toString(model.draft().xp.max), editable);
        chance = numericField(left + (fieldWidth + fieldGap) * 2, 126, fieldWidth,
            formatPercentage(model.draft().chance), editable);

        int overrideTop = 164;
        int overrideHeight = Math.max(36, height - overrideTop - 54);
        addRenderableWidget(label(left, 151, "Crop overrides JSON (chance uses 0-1)"));
        cropOverrides = MultiLineEditBox.builder()
            .setX(left)
            .setY(overrideTop)
            .setPlaceholder(Component.literal("{}"))
            .build(font, contentWidth, overrideHeight, Component.literal("Per-block crop overrides JSON"));
        cropOverrides.setCharacterLimit(CropXPCommon.MAX_CONFIG_BYTES);
        cropOverrides.setValue(model.overridesJson());
        cropOverrides.active = editable;
        addRenderableWidget(cropOverrides);

        int buttonY = height - 28;
        saveButton = Button.builder(Component.literal("Save"), button -> save())
            .bounds(left, buttonY, halfWidth, 20)
            .build();
        saveButton.active = editable;
        addRenderableWidget(saveButton);
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
            .bounds(left + halfWidth + gap, buttonY, halfWidth, 20)
            .build());
    }

    private EditBox numericField(int x, int y, int width, String value, boolean editable) {
        EditBox field = new EditBox(font, x, y, width, 20, Component.empty());
        field.setMaxLength(16);
        field.setValue(value);
        field.setEditable(editable);
        addRenderableWidget(field);
        return field;
    }

    private StringWidget label(int x, int y, String text) {
        Component component = Component.literal(text);
        return new StringWidget(x, y, font.width(component), 9, component, font);
    }

    private void save() {
        if (!model.canEdit()) {
            showResult(false, "This configuration is read-only.");
            return;
        }

        List<String> errors = new ArrayList<>();
        try {
            model.draft().xp.min = Integer.parseInt(minimumXp.getValue().trim());
        } catch (NumberFormatException exception) {
            errors.add("Minimum XP must be a whole number.");
        }
        try {
            model.draft().xp.max = Integer.parseInt(maximumXp.getValue().trim());
        } catch (NumberFormatException exception) {
            errors.add("Maximum XP must be a whole number.");
        }
        try {
            model.draft().chance = Double.parseDouble(chance.getValue().trim()) / 100.0D;
        } catch (NumberFormatException exception) {
            errors.add("Chance must be a percentage from 0 to 100.");
        }
        errors.addAll(model.replaceOverrides(cropOverrides.getValue()));
        if (errors.isEmpty()) {
            errors.addAll(model.validate());
        }
        if (!errors.isEmpty()) {
            showResult(false, errors.get(0));
            return;
        }

        String json;
        try {
            json = model.canonicalJson();
        } catch (RuntimeException exception) {
            showResult(false, safeMessage(exception));
            return;
        }
        status = remoteMode ? "Saving to the server..." : "Saving local configuration...";
        statusColor = MUTED_TEXT_COLOR;
        saveButton.active = false;
        if (remoteMode) {
            ForgeCropXPClient.INSTANCE.save(model.revision(), json);
            return;
        }

        CropXPConfigManager.UpdateResult result = ForgeLocalConfig.save(model.revision(), json);
        if (!result.success() || result.json() == null) {
            showResult(false, result.message());
            return;
        }
        try {
            ConfigEditorModel savedModel = ConfigEditorModel.fromSnapshot(new CropXPConfigManager.Snapshot(
                result.json(),
                result.revision(),
                true,
                result.warnings(),
                null
            ));
            acceptModel(savedModel, result.warnings(), result.message());
        } catch (RuntimeException exception) {
            showResult(false, "Saved, but could not refresh the editor: " + safeMessage(exception));
        }
    }

    public void acceptModel(ConfigEditorModel newModel, List<String> newWarnings, String resultMessage) {
        model = newModel;
        warnings = List.copyOf(newWarnings);
        if (resultMessage != null) {
            status = resultMessage;
            statusColor = SUCCESS_COLOR;
        } else if (model.unavailableReason() != null) {
            status = model.unavailableReason();
            statusColor = ERROR_COLOR;
        } else if (!warnings.isEmpty()) {
            status = warnings.get(0);
            statusColor = MUTED_TEXT_COLOR;
        } else {
            status = model.canEdit()
                ? "Singleplayer configuration loaded. You can edit and save."
                : "Read-only. Edit config/cropxp.json on the dedicated server, then run /cropxp reload.";
            statusColor = MUTED_TEXT_COLOR;
        }
        rebuildWidgets();
    }

    public void showResult(boolean success, String message) {
        status = message;
        statusColor = success ? SUCCESS_COLOR : ERROR_COLOR;
        if (statusWidget != null) {
            statusWidget.setMessage(Component.literal(font.plainSubstrByWidth(message, Math.max(40, width - 32))));
        }
        if (saveButton != null) {
            saveButton.active = model.canEdit();
        }
    }

    public boolean isRemoteMode() {
        return remoteMode;
    }

    @Override
    public void onClose() {
        ScreenAccess.open(minecraft, parent);
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private static String formatPercentage(double chance) {
        double percentage = chance * 100.0D;
        return percentage == Math.rint(percentage)
            ? Long.toString(Math.round(percentage))
            : Double.toString(percentage);
    }
}
