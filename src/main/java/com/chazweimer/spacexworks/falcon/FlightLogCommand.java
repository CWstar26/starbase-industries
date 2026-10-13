package com.chazweimer.spacexworks.falcon;

import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Idea 2: /spacexworks flightlog — read-only, no permission needed. Lists the last FlightLog.CHAT_ENTRIES launches. */
public final class FlightLogCommand {
    private FlightLogCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("spacexworks")
                .then(Commands.literal("flightlog").executes(ctx -> {
                    List<FlightLogBook.Entry> last = FlightLog.get(ctx.getSource().getLevel()).book().last(FlightLog.CHAT_ENTRIES);
                    if (last.isEmpty()) {
                        ctx.getSource().sendSuccess(() -> Component.translatable("message.spacexworks.flightlog_empty"), false);
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.translatable("message.spacexworks.flightlog_header", last.size()), false);
                    for (FlightLogBook.Entry entry : last) {
                        ctx.getSource().sendSuccess(() -> Component.literal(entry.line()), false);
                    }
                    return last.size();
                })));
    }
}
