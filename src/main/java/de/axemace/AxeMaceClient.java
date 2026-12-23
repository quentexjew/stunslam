package de.axemace;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public class AxeMaceClient implements ClientModInitializer {
    // Ticks zwischen Axt- und Mace-Schlag (im Menue einstellbar, 20 Ticks = 1 Sekunde)
    int hitDelay = 1;
    boolean switchBack = true;
    // Pause, bevor die Kombo erneut ausloesen kann
    private static final int COOLDOWN = 10;

    KeyBinding toggleKey;
    private KeyBinding menuKey;
    boolean enabled = false;
    private int ticksUntilMace = 0;
    private int cooldown = 0;
    private int previousSlot = -1;
    private PlayerEntity target;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("axemace", "main"));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.axemace.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, category));
        // GLFW zaehlt nach US-Layout: die Ö-Taste liegt dort auf dem Semikolon
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.axemace.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_SEMICOLON, category));
        loadConfig();
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
    }

    private void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) {
            ticksUntilMace = 0;
            target = null;
            return;
        }

        while (toggleKey.wasPressed()) {
            enabled = !enabled;
            player.sendMessage(Text.literal("AxeMace: " + (enabled ? "AN" : "AUS")), true);
        }

        while (menuKey.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new AxeMaceScreen(this, menuKey));
        }

        // Laufende Kombo abschliessen
        if (ticksUntilMace > 0) {
            if (--ticksUntilMace == 0) finishCombo(client, player);
            return;
        }

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        if (!enabled || client.currentScreen != null || player.isUsingItem()) return;

        if (!(client.crosshairTarget instanceof EntityHitResult hit)) return;
        if (!(hit.getEntity() instanceof PlayerEntity enemy)) return;
        if (!enemy.isAlive() || !enemy.isBlocking()) return;

        int axe = findSlot(player, stack -> stack.isIn(ItemTags.AXES));
        int mace = findSlot(player, stack -> stack.isOf(Items.MACE));
        if (axe < 0 || mace < 0) return;

        previousSlot = player.getInventory().getSelectedSlot();
        target = enemy;

        player.getInventory().setSelectedSlot(axe);
        attack(client, player, enemy);
        ticksUntilMace = hitDelay;
    }

    private void finishCombo(MinecraftClient client, ClientPlayerEntity player) {
        int mace = findSlot(player, stack -> stack.isOf(Items.MACE));
        boolean stillAimed = client.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() == target;

        if (mace >= 0 && stillAimed && target.isAlive() && client.currentScreen == null) {
            player.getInventory().setSelectedSlot(mace);
            attack(client, player, target);
        }

        // Zurueck zum vorherigen Slot
        if (switchBack) player.getInventory().setSelectedSlot(previousSlot);
        target = null;
        cooldown = COOLDOWN;
    }

    private void attack(MinecraftClient client, ClientPlayerEntity player, PlayerEntity enemy) {
        // attackEntity synchronisiert vorher den gewaehlten Slot mit dem Server
        client.interactionManager.attackEntity(player, enemy);
        player.swingHand(Hand.MAIN_HAND);
    }

    private int findSlot(ClientPlayerEntity player, Predicate<ItemStack> matches) {
        for (int slot = 0; slot < 9; slot++) {
            if (matches.test(player.getInventory().getStack(slot))) return slot;
        }
        return -1;
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("axemace.txt");
    }

    private void loadConfig() {
        try {
            List<String> lines = Files.readAllLines(configFile());
            hitDelay = Math.clamp(Integer.parseInt(lines.get(0)), 1, 5);
            switchBack = Boolean.parseBoolean(lines.get(1));
        } catch (IOException | RuntimeException e) {
            // Keine oder kaputte Datei: Standardwerte behalten
        }
    }

    void saveConfig() {
        try {
            Files.write(configFile(), List.of(String.valueOf(hitDelay), String.valueOf(switchBack)));
        } catch (IOException e) {
            System.err.println("AxeMace: Einstellungen nicht gespeichert: " + e.getMessage());
        }
    }
}
