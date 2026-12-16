package com.nahidwin.combat;

import com.nahidwin.config.ServerConfig;
import java.util.function.Supplier;

public enum Ability {
    SOUL_CRUSHER("soul_crusher", () -> ServerConfig.CD_CRUSHER.get()),
    DIVINE_JUDGMENT("divine_judgment", () -> ServerConfig.CD_JUDGMENT.get()),
    RUPTURE("rupture", () -> ServerConfig.CD_RUPTURE.get()),
    ETERNAL_GRASP("eternal_grasp", () -> ServerConfig.CD_GRASP.get()),
    WRATH("wrath_of_the_fallen", () -> ServerConfig.CD_WRATH.get()),
    EXECUTION("execution", () -> ServerConfig.CD_EXECUTION.get());

    public final String key;
    private final Supplier<Integer> cooldownSeconds;

    Ability(String key, Supplier<Integer> cooldownSeconds) {
        this.key = key;
        this.cooldownSeconds = cooldownSeconds;
    }

    public int cooldownTicks() {
        return cooldownSeconds.get() * 20;
    }

    public String translationKey() {
        return "ability.nahidwin." + key;
    }
}
