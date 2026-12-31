package net.laslow.cropxp.forge;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PackFormatTest {
    @Test
    void resourcePackUsesTheClientFormat() throws IOException {
        checkPack(PackType.CLIENT_RESOURCES, new PackFormat(75, 0));
    }

    @Test
    void dataPackUsesTheServerFormat() throws IOException {
        checkPack(PackType.SERVER_DATA, new PackFormat(94, 1));
    }

    private static void checkPack(PackType type, PackFormat current) throws IOException {
        // The two codecs require legacy fields up to different cutoffs (64 and 81).
        var metadata = Files.readString(Path.of("src/main/resources/pack.mcmeta"));
        var pack = JsonParser.parseString(metadata).getAsJsonObject().get("pack");
        var formats = PackFormat.packCodec(type).codec().parse(JsonOps.INSTANCE, pack).getOrThrow();
        assertTrue(formats.isValueInRange(current));
    }
}
