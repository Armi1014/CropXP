package net.laslow.cropxp.forge.client;

import java.util.List;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.config.ConfigEditorModel;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.laslow.cropxp.forge.ForgeCropXPNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = CropXPCommon.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForgeCropXPClient implements ForgeCropXPNetwork.ClientReceiver {
    static final ForgeCropXPClient INSTANCE = new ForgeCropXPClient();

    private ForgeCropXPClient() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ForgeCropXPNetwork.setClientReceiver(INSTANCE);
        ModList.get().getModContainerById(CropXPCommon.MOD_ID).orElseThrow()
            .registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                    (minecraft, parent) -> INSTANCE.createScreen(parent)
                )
            );
    }

    public ForgeCropXPConfigScreen createScreen(Screen parent) {
        try {
            CropXPConfigManager.Snapshot snapshot = ForgeLocalConfig.snapshot();
            ConfigEditorModel model = ConfigEditorModel.fromSnapshot(snapshot);
            return new ForgeCropXPConfigScreen(parent, model, snapshot.warnings(), false);
        } catch (RuntimeException exception) {
            return new ForgeCropXPConfigScreen(
                parent,
                ConfigEditorModel.unavailable("Could not load the local CropXP configuration: " + safeMessage(exception)),
                List.of(),
                false
            );
        }
    }

    public void requestSnapshot() {
        if (serverSupportsConfig()) {
            ForgeCropXPNetwork.sendToServer(new ForgeCropXPNetwork.RequestPacket());
        }
    }

    public void save(long revision, String json) {
        if (!serverSupportsConfig()) {
            ForgeCropXPConfigScreen current = currentConfigScreen();
            if (current != null) {
                current.showResult(false, "The server no longer exposes the CropXP configuration channel.");
            }
            return;
        }
        ForgeCropXPNetwork.sendToServer(new ForgeCropXPNetwork.UpdatePacket(revision, json));
    }

    @Override
    public void receiveSnapshot(ForgeCropXPNetwork.SnapshotPacket packet) {
        ConfigEditorModel model;
        try {
            model = ConfigEditorModel.fromSnapshot(new CropXPConfigManager.Snapshot(
                packet.json(),
                packet.revision(),
                packet.canEdit(),
                packet.warnings(),
                packet.unavailableReason()
            ));
        } catch (RuntimeException exception) {
            model = ConfigEditorModel.unavailable("The server sent an invalid CropXP configuration: " + safeMessage(exception));
        }

        ForgeCropXPConfigScreen current = currentConfigScreen();
        if (current != null && current.isRemoteMode()) {
            current.acceptModel(model, packet.warnings(), null);
        } else {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.setScreen(new ForgeCropXPConfigScreen(minecraft.screen, model, packet.warnings(), true));
        }
    }

    @Override
    public void receiveResult(ForgeCropXPNetwork.ResultPacket packet) {
        ForgeCropXPConfigScreen current = currentConfigScreen();
        if (current == null || !current.isRemoteMode()) {
            return;
        }
        if (!packet.success() || packet.json() == null) {
            current.showResult(false, packet.message());
            return;
        }

        try {
            ConfigEditorModel model = ConfigEditorModel.fromSnapshot(new CropXPConfigManager.Snapshot(
                packet.json(),
                packet.revision(),
                true,
                packet.warnings(),
                null
            ));
            current.acceptModel(model, packet.warnings(), packet.message());
        } catch (RuntimeException exception) {
            current.showResult(false, "Saved, but the returned configuration was invalid: " + safeMessage(exception));
        }
    }

    private static boolean serverSupportsConfig() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection != null && ForgeCropXPNetwork.canSend(connection.getConnection());
    }

    private static ForgeCropXPConfigScreen currentConfigScreen() {
        Screen screen = Minecraft.getInstance().screen;
        return screen instanceof ForgeCropXPConfigScreen configScreen ? configScreen : null;
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}
