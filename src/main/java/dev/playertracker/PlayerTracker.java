package dev.playertracker;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class PlayerTracker implements ClientModInitializer {
    private static final int RED = 0xFFFF5555;
    private static final int YELLOW = 0xFFFFFF55;

    private boolean enabled = true;
    private String target = null; // null = track nearest

    @Override
    public void onInitializeClient() {
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.playertracker.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_P,
                KeyBinding.Category.create(Identifier.of("playertracker", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) {
                enabled = !enabled;
                if (client.player != null) {
                    client.player.sendMessage(
                            Text.literal("Player tracking " + (enabled ? "ON" : "OFF")), false);
                }
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                literal("track")
                        .then(literal("nearest").executes(ctx -> {
                            target = null;
                            enabled = true;
                            ctx.getSource().sendFeedback(Text.literal("Tracking the nearest player"));
                            return 1;
                        }))
                        .then(argument("player", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    String typed = builder.getRemaining().toLowerCase();
                                    for (PlayerEntity p : others(MinecraftClient.getInstance())) {
                                        String name = p.getNameForScoreboard();
                                        if (name.toLowerCase().startsWith(typed)) builder.suggest(name);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    target = StringArgumentType.getString(ctx, "player");
                                    enabled = true;
                                    ctx.getSource().sendFeedback(Text.literal("Tracking " + target));
                                    return 1;
                                }))));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> target = null);

        HudElementRegistry.addLast(Identifier.of("playertracker", "hud"),
                (context, tickCounter) -> render(context));
    }

    private static List<PlayerEntity> others(MinecraftClient client) {
        List<PlayerEntity> result = new ArrayList<>();
        if (client.world == null || client.player == null) return result;
        for (PlayerEntity p : client.world.getPlayers()) {
            if (p != client.player && !p.isSpectator()) result.add(p);
        }
        return result;
    }

    private void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!enabled || client.player == null || client.options.hudHidden) return;

        List<PlayerEntity> players = others(client);
        PlayerEntity nearest = null;
        PlayerEntity tracked = null;
        for (PlayerEntity p : players) {
            if (nearest == null || client.player.squaredDistanceTo(p) < client.player.squaredDistanceTo(nearest)) {
                nearest = p;
            }
            if (target != null && p.getNameForScoreboard().equalsIgnoreCase(target)) tracked = p;
        }
        if (target == null) tracked = nearest;

        String line;
        if (tracked == null) {
            line = target == null ? "No players found!" : target + " not found!";
        } else {
            int more = players.size() - 1;
            line = tracked.getNameForScoreboard()
                    + (tracked == nearest ? " closest! " : " tracked! ")
                    + Direction.arrow(tracked.getX() - client.player.getX(),
                            tracked.getZ() - client.player.getZ(), client.player.getYaw())
                    + " | " + more + (more == 1 ? " more player found!" : " more players found!");
        }

        int width = client.textRenderer.getWidth(line);
        int x = (context.getScaledWindowWidth() - width) / 2;
        int y = context.getScaledWindowHeight() - 72; // action-bar height
        context.fill(x - 2, y - 2, x + width + 2, y + 10, YELLOW);
        context.drawTextWithShadow(client.textRenderer, line, x, y, RED);
    }
}
