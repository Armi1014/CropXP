package net.laslow.cropxp.network;

import net.laslow.cropxp.CropXPCommon;

public final class CropXPProtocol {
    public static final String VERSION = "1";
    public static final String REQUEST = CropXPCommon.MOD_ID + ":config_request";
    public static final String SNAPSHOT = CropXPCommon.MOD_ID + ":config_snapshot";
    public static final String UPDATE = CropXPCommon.MOD_ID + ":config_update";
    public static final String RESULT = CropXPCommon.MOD_ID + ":config_result";

    private CropXPProtocol() {
    }
}
