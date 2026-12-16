package com.nahidwin.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.nahidwin.NahIdWin;
import com.nahidwin.combat.Ability;
import com.nahidwin.combat.AbilityExecutor;
import com.nahidwin.config.ServerConfig;
import com.nahidwin.session.Cutscene;
import com.nahidwin.session.TotemManager;
import com.nahidwin.session.TotemSession;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NahIdWin.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NahIdWinCommand {

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("nahidwin")
                .then(test("awaken").executes(c -> run(c, TotemSession::awaken)))
                .then(test("rage").executes(c -> run(c, s -> AbilityExecutor.execute(s, Ability.WRATH))))
                .then(test("calm").executes(c -> run(c, TotemSession::calmDown)))
                .then(test("attack").executes(c -> run(c, s -> {
                    Ability[] pool = {Ability.SOUL_CRUSHER, Ability.DIVINE_JUDGMENT, Ability.RUPTURE, Ability.ETERNAL_GRASP};
                    AbilityExecutor.execute(s, pool[s.owner().getRandom().nextInt(pool.length)]);
                })))
                .then(test("cutscene").executes(c -> cutscene(c, null)))
                .then(test("esmagar").executes(c -> cutscene(c, Cutscene.Finisher.SMASH)))
                .then(test("palmas").executes(c -> cutscene(c, Cutscene.Finisher.CLAP)))
                .then(test("fatiar").executes(c -> cutscene(c, Cutscene.Finisher.SLICE)))
                .then(test("arremessar").executes(c -> cutscene(c, Cutscene.Finisher.THROW)))
                .then(test("cabeca").executes(c -> cutscene(c, Cutscene.Finisher.HEAD)))
                .then(test("railgun").executes(c -> cutscene(c, Cutscene.Finisher.RAILGUN)))
                .then(test("reset").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    TotemManager.remove(player.getUUID());
                    c.getSource().sendSuccess(() -> Component.translatable("command.nahidwin.reset"), false);
                    return 1;
                }))
                .then(Commands.literal("info").executes(NahIdWinCommand::info));
        event.getDispatcher().register(root);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> test(String name) {
        return Commands.literal(name).requires(src -> src.hasPermission(ServerConfig.COMMAND_LEVEL.get()));
    }

    /** Cria o totem se preciso: nenhum comando exige morrer antes. */
    private static int run(CommandContext<CommandSourceStack> c, Consumer<TotemSession> action) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        if (player.isSpectator() || !player.isAlive()) {
            c.getSource().sendFailure(Component.translatable("command.nahidwin.unavailable"));
            return 0;
        }
        TotemSession session = TotemManager.getOrCreate(player);
        if ((session.totem().isHidden() || session.inCutscene()) && !c.getInput().endsWith("calm")) {
            c.getSource().sendFailure(Component.translatable("command.nahidwin.busy"));
            return 0;
        }
        action.accept(session);
        String name = c.getNodes().get(c.getNodes().size() - 1).getNode().getName();
        c.getSource().sendSuccess(() -> Component.translatable("command.nahidwin." + name), false);
        return 1;
    }

    private static int cutscene(CommandContext<CommandSourceStack> c, Cutscene.Finisher finisher) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        if (player.isSpectator() || !player.isAlive()) {
            c.getSource().sendFailure(Component.translatable("command.nahidwin.unavailable"));
            return 0;
        }
        if (!TotemManager.getOrCreate(player).startCutscene(finisher)) {
            c.getSource().sendFailure(Component.translatable("command.nahidwin.no_target"));
            return 0;
        }
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        TotemSession s = TotemManager.get(player);
        if (s == null) {
            c.getSource().sendSuccess(() -> Component.translatable("command.nahidwin.info.sleeping"), false);
            return 1;
        }
        StringBuilder cooldowns = new StringBuilder();
        for (Ability a : Ability.values()) {
            cooldowns.append(String.format(Locale.ROOT, "%s=%ds ", a.key, s.cooldownLeft(a)));
        }
        c.getSource().sendSuccess(() -> Component.translatable("command.nahidwin.info.awake",
                s.totem().getMood().name(), (int) s.anger(), s.threats().size(), s.remainingSeconds(),
                cooldowns.toString().trim()), false);
        return 1;
    }

    private NahIdWinCommand() {}
}
