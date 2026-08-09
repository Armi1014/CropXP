package net.laslow.cropxp.config;

import java.util.List;

@FunctionalInterface
public interface CropConfigEnvironment {
    CropConfigEnvironment NONE = config -> new Inspection(List.of(), List.of());

    Inspection inspect(CropXPConfig config);

    record Inspection(List<String> errors, List<String> warnings) {
        public Inspection {
            errors = List.copyOf(errors);
            warnings = List.copyOf(warnings);
        }
    }
}
