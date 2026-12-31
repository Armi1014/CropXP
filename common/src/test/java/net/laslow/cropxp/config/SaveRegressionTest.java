package net.laslow.cropxp.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

final class SaveRegressionTest {
    @TempDir Path directory;

    private CropXPConfigManager open() {
        var manager = new CropXPConfigManager(directory.resolve("cropxp.json"), CropConfigEnvironment.NONE, ignored -> {});
        manager.load();
        return manager;
    }

    @Test
    void reloadActivatesValidChangesAndInvalidatesOpenEditors() throws IOException {
        var manager = open();
        var original = manager.snapshot(true);
        var edit = "{\"enabled\":false,\"chance\":0.125}";
        Files.writeString(manager.path(), edit);
        assertTrue(manager.reload());
        assertFalse(manager.current().enabled);
        assertTrue(manager.diagnostics().contains("12.5%"));
        assertFalse(manager.applyUpdate(original.revision(), original.json()).success());
        assertEquals(edit, Files.readString(manager.path()));
    }

    @Test
    void reloadFailurePreservesRuntimeAndRecoversAfterRepair() throws IOException {
        var manager = open();
        Files.writeString(manager.path(), "{\"enabled\":false}");
        assertTrue(manager.reload());
        var valid = manager.snapshot(true);
        for (String invalid : List.of("{broken", "{\"chance\":2}", "x".repeat(65537))) {
            Files.writeString(manager.path(), invalid);
            assertFalse(manager.reload());
            assertEquals(valid.json(), manager.snapshot(true).json());
            assertEquals(valid.revision(), manager.snapshot(true).revision());
            assertFalse(manager.snapshot(true).canEdit());
            assertEquals(invalid, Files.readString(manager.path()));
        }
        Files.delete(manager.path());
        assertFalse(manager.reload());
        assertFalse(Files.exists(manager.path()));
        assertFalse(manager.current().enabled);
        assertTrue(manager.diagnostics().contains("last read failed"));
        Files.writeString(manager.path(), "{}");
        assertTrue(manager.reload());
        assertTrue(manager.current().enabled);
        assertTrue(manager.snapshot(true).canEdit());
        assertFalse(manager.diagnostics().contains("last read failed"));
    }

    @Test
    void externalChangeProtectsBothFileAndLastGoodBackup() throws IOException {
        var manager = open();
        assertTrue(manager.applyUpdate(manager.snapshot(true).revision(), "{\"enabled\":false}").success());
        var snapshot = manager.snapshot(true);
        var backup = directory.resolve("cropxp.json.bak");
        String good = Files.readString(backup);
        for (String edit : List.of("{corrupt", "{\"xp\":{\"min\":2}}")) {
            Files.writeString(manager.path(), edit);
            assertFalse(manager.applyUpdate(snapshot.revision(), snapshot.json()).success());
            assertEquals(edit, Files.readString(manager.path()));
            assertEquals(good, Files.readString(backup));
            assertFalse(manager.currentView().enabled);
        }
    }

    @Test
    void separateLocalAndServerEditorsCannotClobberChanges() throws IOException {
        var server = open();
        var local = new CropXPLocalConfig(directory, CropConfigEnvironment.NONE, ignored -> {});
        var stale = local.snapshot();
        assertTrue(server.applyUpdate(server.snapshot(true).revision(), "{\"enabled\":false}").success());
        assertFalse(local.save(stale.revision(), stale.json()).success());
        assertFalse(CropXPConfigCodec.parse(Files.readString(server.path())).enabled);
        assertFalse(CropXPConfigCodec.parse(local.snapshot().json()).enabled);
    }

    @Test
    void deletedConfigurationInvalidatesEditorsEvenAfterRecreation() throws IOException {
        var manager = open();
        var stale = manager.snapshot(true);
        Files.delete(manager.path());
        assertFalse(manager.applyUpdate(stale.revision(), stale.json()).success());
        assertFalse(Files.exists(manager.path()));
        manager.load();
        assertTrue(Files.exists(manager.path()));
        assertFalse(manager.applyUpdate(stale.revision(), stale.json()).success());
    }

    @Test
    void nonFiniteAndIncorrectlyTypedValuesFailWithoutWriting() throws IOException {
        var manager = open();
        var before = manager.snapshot(true);
        for (String value : List.of(
            "{\"chance\":1e309}", "{\"chance\":\"NaN\"}", "{\"enabled\":\"yes\"}",
            "{\"xp\":{\"min\":\"2\"}}", "{\"xp\":{\"mn\":2}}", "{\"chance\":null}",
            "{\"enabled\":false,\"enabled\":true}", "{\"crops\":{\"m:c\":{\"chance\":1e309}}}",
            "{\"crops\":{\"m:c\":{\"matureState\":{\"age\":\"1\",\"age\":\"2\"}}}}",
            "{\"crops\":{\"m:c\":{\"xpMin\":2.1}}}", "{\"xp\":{\"min\":4294967297}}",
            "{\"bad\":1}", "{\"enabled\":true} {}"
        )) {
            assertFalse(manager.applyUpdate(before.revision(), value).success(), value);
            assertEquals(before, manager.snapshot(true));
            assertEquals(before.json(), Files.readString(manager.path()));
        }
        assertFalse(Files.exists(directory.resolve("cropxp.json.bak")));
        assertThrows(RuntimeException.class, () -> CropXPConfigCodec.parseOverrides("{\"m:c\":{\"xpMn\":2}}"));
        assertTrue(manager.applyUpdate(before.revision(), "{\"crops\":{\"m:c\":{\"xpMin\":null}}}").success());
    }
}
