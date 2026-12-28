/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.config.Configuration;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;

/** /sswaystones config: reads and changes the options without restarting the server. */
final class ConfigCommand {
    private static final SimpleCommandExceptionType OPTION_NOT_FOUND = new SimpleCommandExceptionType(
            Component.translatable("command.sswaystones.config_not_found"));
    private static final SimpleCommandExceptionType INVALID_VALUE = new SimpleCommandExceptionType(
            Component.translatable("command.sswaystones.config_set_invalid_type"));

    private ConfigCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> create() {
        return literal("config").then(literal("help").executes(ConfigCommand::help))
                .then(literal("reload").executes(ConfigCommand::reload))
                .then(literal("save").executes(ConfigCommand::save))
                .then(literal("set").then(argument("key", StringArgument.word())
                        .then(argument("value", StringArgument.greedyString()).executes(ConfigCommand::set))))
                .then(literal("get").then(argument("key", StringArgument.string()).executes(ConfigCommand::get)));
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        source.sendSuccess(() -> Component.translatable("command.sswaystones.config_help_header"), false);
        for (String option : Configuration.getOptions())
            source.sendSuccess(() -> Component.translatable("command.sswaystones.config_format", formatKey(option),
                    Component.translatable(Configuration.getDescriptionKey(option))), false);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        Waystones.CONFIGURATION.load();
        context.getSource().sendSuccess(() -> Component.translatable("command.sswaystones.config_reload_success"),
                true);
        return 1;
    }

    private static int save(CommandContext<CommandSourceStack> context) {
        Waystones.CONFIGURATION.save();
        context.getSource().sendSuccess(() -> Component.translatable("command.sswaystones.config_save_success"), false);
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String option = getOption(context);
        try {
            Waystones.CONFIGURATION.set(option, StringArgument.getString(context, "value"));
        } catch (NumberFormatException exception) {
            throw INVALID_VALUE.create();
        }
        Waystones.CONFIGURATION.save();
        context.getSource().sendSuccess(() -> Component.translatable("command.sswaystones.config_set_success",
                formatKey(option), formatValue(option)), true);
        return 1;
    }

    private static int get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String option = getOption(context);
        context.getSource().sendSuccess(() -> Component.translatable("command.sswaystones.config_format",
                formatKey(option), formatValue(option)), false);
        return 1;
    }

    private static String getOption(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String option = StringArgument.getString(context, "key");
        if (!Configuration.getOptions().contains(option))
            throw OPTION_NOT_FOUND.create();
        return option;
    }

    private static Component formatKey(String option) {
        return Component.literal(option).withStyle(ChatFormatting.ITALIC, ChatFormatting.WHITE);
    }

    private static Component formatValue(String option) {
        return Component.literal(String.valueOf(Waystones.CONFIGURATION.get(option))).withStyle(ChatFormatting.YELLOW);
    }
}
