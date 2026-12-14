package com.maxkb4j.common.auth.constants;

/**
 * 运行版本，对应 Python 中的 settings.edition
 */
public final class Edition {

    public static final boolean IS_EE = "EE".equalsIgnoreCase(System.getenv().getOrDefault("MAXKB_EDITION", "CE"));

    private Edition() {
    }
}
