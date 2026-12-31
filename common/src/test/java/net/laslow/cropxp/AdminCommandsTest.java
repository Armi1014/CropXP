package net.laslow.cropxp;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import net.laslow.cropxp.config.CropConfigEnvironment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

final class AdminCommandsTest {
    @Test
    void permissionChecksAreScopedToAdminCommands(@TempDir Path dir) throws Exception {
        var config = CropXPServices.initialize(dir, CropConfigEnvironment.NONE, ignored -> {});
        var dispatcher = new CommandDispatcher<Boolean>();
        var messages = new ArrayList<String>();
        var failures = new ArrayList<String>();
        dispatcher.register(AdminCommands.attach(LiteralArgumentBuilder.<Boolean>literal("cropxp"),
            source -> source, (source, text) -> messages.add(text), (source, text) -> failures.add(text))
            .then(LiteralArgumentBuilder.<Boolean>literal("config").executes(context -> 1)));

        assertEquals(1, dispatcher.execute("cropxp config", false));
        for (String command : java.util.List.of("cropxp reload", "cropxp debug")) {
            assertThrows(CommandSyntaxException.class, () -> dispatcher.execute(command, false));
        }
        assertTrue(messages.isEmpty());
        assertTrue(failures.isEmpty());

        Files.writeString(config.path(), "{\"enabled\":false}");
        assertEquals(1, dispatcher.execute("cropxp debug", true));
        assertTrue(config.current().enabled, "debug must not reload the file");
        assertEquals(1, dispatcher.execute("cropxp reload", true));
        assertFalse(config.current().enabled);
        Files.writeString(config.path(), "{bad");
        assertEquals(0, dispatcher.execute("cropxp reload", true));
        assertEquals(1, failures.size());
        assertEquals(2, messages.size());
        assertFalse(config.current().enabled);
    }
}
