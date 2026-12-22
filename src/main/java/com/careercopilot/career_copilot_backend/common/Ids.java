package com.careercopilot.career_copilot_backend.common;

import java.util.UUID;

/** Short prefixed ids like the frontend uses: ses_3f9a1c2b, msg_..., apr_... */
public final class Ids {

    private Ids() {
    }

    public static String next(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
