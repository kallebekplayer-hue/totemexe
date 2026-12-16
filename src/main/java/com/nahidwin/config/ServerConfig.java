package com.nahidwin.config;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

/** Regras de jogo. Arquivo: config/nahidwin-common.toml */
public final class ServerConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.DoubleValue DETECTION_RADIUS;
    public static final ForgeConfigSpec.DoubleValue DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue ABILITY_FREQUENCY;
    public static final ForgeConfigSpec.IntValue AWAKEN_TICKS;
    public static final ForgeConfigSpec.IntValue PROTECTION_AFTER_TICKS;
    public static final ForgeConfigSpec.IntValue COMPANION_SECONDS;
    public static final ForgeConfigSpec.IntValue RAGE_SECONDS;
    public static final ForgeConfigSpec.IntValue MAX_TARGETS;

    public static final ForgeConfigSpec.BooleanValue BLOCK_DESTRUCTION;
    public static final ForgeConfigSpec.BooleanValue DROP_BROKEN_BLOCKS;
    public static final ForgeConfigSpec.IntValue MAX_BLOCKS_PER_RUPTURE;

    public static final ForgeConfigSpec.BooleanValue PROTECT_PLAYERS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ALLIES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> IGNORED;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXTRA_BOSSES;
    public static final ForgeConfigSpec.DoubleValue BOSS_HEALTH_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue BOSS_MAX_PERCENT;

    public static final ForgeConfigSpec.IntValue CD_CRUSHER;
    public static final ForgeConfigSpec.IntValue CD_JUDGMENT;
    public static final ForgeConfigSpec.IntValue CD_RUPTURE;
    public static final ForgeConfigSpec.IntValue CD_GRASP;
    public static final ForgeConfigSpec.IntValue CD_WRATH;
    public static final ForgeConfigSpec.IntValue COMMAND_LEVEL;

    public static final ForgeConfigSpec.BooleanValue AUTO_CUTSCENE;
    public static final ForgeConfigSpec.BooleanValue VANISH_AFTER_CUTSCENE;
    public static final ForgeConfigSpec.IntValue CRATER_RADIUS;
    public static final ForgeConfigSpec.IntValue CD_EXECUTION;
    public static final ForgeConfigSpec.BooleanValue AUTO_RAILGUN;
    public static final ForgeConfigSpec.IntValue RAILGUN_RADIUS;
    public static final ForgeConfigSpec.BooleanValue RAILGUN_TERRAIN;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DISABLED_FINISHERS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("geral");
        DETECTION_RADIUS = b.comment("Distancia de deteccao (blocos)").defineInRange("detectionRadius", 20.0, 4.0, 64.0);
        DAMAGE_MULTIPLIER = b.comment("Intensidade dos ataques").defineInRange("damageMultiplier", 1.0, 0.0, 20.0);
        ABILITY_FREQUENCY = b.comment("Frequencia das habilidades (2.0 = dobro)").defineInRange("abilityFrequency", 1.0, 0.1, 5.0);
        AWAKEN_TICKS = b.comment("Duracao do despertar (20 ticks = 1 s)").defineInRange("awakenTicks", 70, 20, 200);
        PROTECTION_AFTER_TICKS = b.comment("Invulnerabilidade extra depois do despertar").defineInRange("protectionAfterTicks", 60, 0, 600);
        COMPANION_SECONDS = b.comment("Tempo que o totem fica ao lado do jogador").defineInRange("companionSeconds", 90, 10, 3600);
        RAGE_SECONDS = b.defineInRange("rageSeconds", 15, 3, 120);
        MAX_TARGETS = b.comment("Limite de alvos por habilidade").defineInRange("maxTargets", 24, 1, 128);
        COMMAND_LEVEL = b.comment("Nivel de permissao dos comandos de teste (0 = todos)").defineInRange("commandPermissionLevel", 2, 0, 4);
        b.pop();

        b.push("blocos");
        BLOCK_DESTRUCTION = b.comment("Rupture pode quebrar blocos da tag nahidwin:breakable").define("enabled", true);
        DROP_BROKEN_BLOCKS = b.define("dropItems", true);
        MAX_BLOCKS_PER_RUPTURE = b.defineInRange("maxBlocksPerRupture", 60, 0, 1000);
        b.pop();

        b.push("aliados");
        PROTECT_PLAYERS = b.comment("Nunca atacar outros jogadores").define("protectAllPlayers", true);
        ALLIES = b.comment("Nomes de jogadores ou ids de entidades aliadas (ex: \"Steve\", \"minecraft:wolf\")")
                .defineListAllowEmpty("allies", List.of(), o -> o instanceof String);
        IGNORED = b.comment("Ids de entidades irrelevantes")
                .defineListAllowEmpty("ignored", List.of("minecraft:silverfish", "minecraft:endermite"), o -> o instanceof String);
        b.pop();

        b.push("bosses");
        EXTRA_BOSSES = b.comment("Ids extras tratados como boss").defineListAllowEmpty("extraBosses",
                List.of("minecraft:warden", "minecraft:elder_guardian"), o -> o instanceof String);
        BOSS_HEALTH_THRESHOLD = b.comment("Vida maxima a partir da qual um mob hostil e boss").defineInRange("healthThreshold", 100.0, 40.0, 100000.0);
        BOSS_MAX_PERCENT = b.comment("Fracao maxima da vida do boss perdida a cada 5 s").defineInRange("maxPercentPerWindow", 0.12, 0.0, 0.5);
        b.pop();

        b.push("recarga_em_segundos");
        CD_CRUSHER = b.defineInRange("soulCrusher", 12, 1, 3600);
        CD_JUDGMENT = b.defineInRange("divineJudgment", 15, 1, 3600);
        CD_RUPTURE = b.defineInRange("rupture", 14, 1, 3600);
        CD_GRASP = b.defineInRange("eternalGrasp", 18, 1, 3600);
        CD_WRATH = b.defineInRange("wrathOfTheFallen", 45, 1, 3600);
        b.pop();

        b.push("cutscene");
        AUTO_CUTSCENE = b.comment("O totem usa a execucao cinematografica sozinho").define("automatic", true);
        VANISH_AFTER_CUTSCENE = b.comment("O totem vai embora depois da cena").define("vanishAfter", true);
        CRATER_RADIUS = b.comment("Raio das crateras (esmagar e arremessar). PERMANENTE. 0 desliga").defineInRange("craterRadius", 6, 0, 12);
        CD_EXECUTION = b.comment("Recarga em segundos").defineInRange("cooldown", 60, 1, 3600);
        DISABLED_FINISHERS = b.comment("Finais desligados: SMASH, CLAP, SLICE, THROW, HEAD, RAILGUN")
                .defineListAllowEmpty("disabledFinishers", List.of(), o -> o instanceof String);
        AUTO_RAILGUN = b.comment("O sorteio automatico pode escolher o RAILGUN (destrutivo). Pelo comando ele sempre funciona")
                .define("automaticRailgun", false);
        RAILGUN_RADIUS = b.comment("Raio do circulo evaporado pelo railgun, ate a bedrock (16 = uma chunk inteira). 0 = so visual")
                .defineInRange("railgunRadius", 11, 0, 32);
        RAILGUN_TERRAIN = b.comment("O railgun realmente destroi o terreno").define("railgunDestroysTerrain", true);
        b.pop();

        SPEC = b.build();
    }

    private ServerConfig() {}
}
